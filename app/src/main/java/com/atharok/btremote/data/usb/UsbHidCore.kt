package com.atharok.btremote.data.usb

import android.util.Log
import com.atharok.btremote.common.utils.KEYBOARD_REPORT_ID
import com.atharok.btremote.common.utils.MOUSE_REPORT_ID
import com.atharok.btremote.common.utils.REMOTE_INPUT_NONE
import com.atharok.btremote.common.utils.REMOTE_REPORT_ID
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * USB HID channel: presents the phone as a wired keyboard + mouse + consumer
 * device by adding composite HID functions to the existing configfs gadget
 * and writing reports to /dev/hidg*.
 *
 * Requires root (KernelSU/Magisk) because configfs and the hidg device nodes
 * are not accessible from the app sandbox.
 *
 * Three HID interfaces are created (keyboard, mouse, consumer) so the host
 * sees one composite USB device with three logical sub-devices.
 */
class UsbHidCore {

    enum class State { UNAVAILABLE, READY, ACTIVE }

    private val _state = MutableStateFlow(State.UNAVAILABLE)
    val state: StateFlow<State> = _state

    private var setupDone = false

    // Function names inside configfs
    private val fnKeyboard = "hid.0"
    private val fnMouse = "hid.1"
    private val fnRemote = "hid.2"

    // Device nodes created by configfs; discovered after binding
    private var keyboardNode: String? = null
    private var mouseNode: String? = null
    private var remoteNode: String? = null

    // ---- HID report descriptors ----

    // Boot keyboard: 8 bytes (1 modifier byte, 1 reserved, 6 keycodes)
    private val keyboardDesc = byteArrayOf(
        0x05.toByte(), 0x01.toByte(), 0x09.toByte(), 0x06.toByte(),
        0xA1.toByte(), 0x01.toByte(),
        0x05.toByte(), 0x07.toByte(), 0x19.toByte(), 0xE0.toByte(), 0x29.toByte(), 0xE7.toByte(),
        0x15.toByte(), 0x00.toByte(), 0x25.toByte(), 0x01.toByte(),
        0x75.toByte(), 0x01.toByte(), 0x95.toByte(), 0x08.toByte(), 0x81.toByte(), 0x02.toByte(),
        0x95.toByte(), 0x01.toByte(), 0x75.toByte(), 0x08.toByte(), 0x81.toByte(), 0x01.toByte(),
        0x95.toByte(), 0x06.toByte(), 0x75.toByte(), 0x08.toByte(),
        0x15.toByte(), 0x00.toByte(), 0x25.toByte(), 0x65.toByte(),
        0x05.toByte(), 0x07.toByte(), 0x19.toByte(), 0x00.toByte(), 0x29.toByte(), 0x65.toByte(),
        0x81.toByte(), 0x00.toByte(), 0xC0.toByte()
    )

    // Mouse: 3 buttons, X/Y (relative, -127..127), wheel
    private val mouseDesc = byteArrayOf(
        0x05.toByte(), 0x01.toByte(), 0x09.toByte(), 0x02.toByte(),
        0xA1.toByte(), 0x01.toByte(), 0x09.toByte(), 0x01.toByte(), 0xA1.toByte(), 0x00.toByte(),
        0x05.toByte(), 0x09.toByte(), 0x19.toByte(), 0x01.toByte(), 0x29.toByte(), 0x03.toByte(),
        0x15.toByte(), 0x00.toByte(), 0x25.toByte(), 0x01.toByte(),
        0x75.toByte(), 0x01.toByte(), 0x95.toByte(), 0x03.toByte(), 0x81.toByte(), 0x02.toByte(),
        0x75.toByte(), 0x05.toByte(), 0x95.toByte(), 0x01.toByte(), 0x81.toByte(), 0x01.toByte(),
        0x05.toByte(), 0x01.toByte(), 0x09.toByte(), 0x30.toByte(), 0x09.toByte(), 0x31.toByte(),
        0x09.toByte(), 0x38.toByte(),
        0x15.toByte(), 0x81.toByte(), 0x25.toByte(), 0x7F.toByte(),
        0x75.toByte(), 0x08.toByte(), 0x95.toByte(), 0x03.toByte(), 0x81.toByte(), 0x06.toByte(),
        0xC0.toByte(), 0xC0.toByte()
    )

    // Consumer control: single 16-bit usage array entry
    private val remoteDesc = byteArrayOf(
        0x05.toByte(), 0x0C.toByte(), 0x09.toByte(), 0x01.toByte(),
        0xA1.toByte(), 0x01.toByte(),
        0x19.toByte(), 0x00.toByte(), 0x2A.toByte(), 0xFF.toByte(), 0x03.toByte(),
        0x15.toByte(), 0x00.toByte(), 0x26.toByte(), 0xFF.toByte(), 0x03.toByte(),
        0x75.toByte(), 0x10.toByte(), 0x95.toByte(), 0x01.toByte(), 0x81.toByte(), 0x00.toByte(),
        0xC0.toByte()
    )

    /** Prepare the configfs HID gadget. Idempotent. */
    fun prepare(): Boolean {
        return try {
            val existing = listHidNodes().toSet()

            createHidFunction(fnKeyboard, keyboardDesc, 8, 1, 0)
            createHidFunction(fnMouse, mouseDesc, 4, 0, 0)
            createHidFunction(fnRemote, remoteDesc, 2, 0, 0)
            bindFunction(fnKeyboard)
            bindFunction(fnMouse)
            bindFunction(fnRemote)

            rebindUdc()

            val after = listHidNodes()
            val newNodes = after.filter { it !in existing }
            Log.d("KeyMouse", "new hid nodes: $newNodes")

            keyboardNode = newNodes.getOrNull(0)
            mouseNode = newNodes.getOrNull(1)
            remoteNode = newNodes.getOrNull(2)

            setupDone = keyboardNode != null && mouseNode != null && remoteNode != null
            _state.value = if (setupDone) State.READY else State.UNAVAILABLE
            setupDone
        } catch (e: Exception) {
            Log.e("KeyMouse", "USB HID setup failed", e)
            _state.value = State.UNAVAILABLE
            false
        }
    }

    fun activate(): Boolean {
        if (!setupDone && !prepare()) return false
        _state.value = State.ACTIVE
        return true
    }

    fun deactivate() {
        releaseAll()
        _state.value = State.READY
    }

    /** Remove the HID functions from the gadget (MTP/adb stay intact). */
    fun teardown() {
        try {
            runRoot(
                "echo \"\" > /config/usb_gadget/g1/UDC",
                "sleep 0.5",
                "rm -f /config/usb_gadget/g1/configs/b.1/$fnKeyboard",
                "rm -f /config/usb_gadget/g1/configs/b.1/$fnMouse",
                "rm -f /config/usb_gadget/g1/configs/b.1/$fnRemote",
                "rm -rf /config/usb_gadget/g1/functions/$fnKeyboard",
                "rm -rf /config/usb_gadget/g1/functions/$fnMouse",
                "rm -rf /config/usb_gadget/g1/functions/$fnRemote"
            )
            rebindUdc()
        } catch (e: Exception) {
            Log.e("KeyMouse", "USB HID teardown failed", e)
        }
        setupDone = false
        keyboardNode = null; mouseNode = null; remoteNode = null
        _state.value = State.UNAVAILABLE
    }

    // ---- Report sending ----

    fun sendReport(reportId: Int, bytes: ByteArray): Boolean {
        val node = when (reportId) {
            KEYBOARD_REPORT_ID -> keyboardNode
            MOUSE_REPORT_ID -> mouseNode
            REMOTE_REPORT_ID -> remoteNode
            else -> return false
        } ?: return false

        return try {
            writeBytes(node, bytes)
            true
        } catch (e: Exception) {
            Log.e("KeyMouse", "write failed to $node", e)
            false
        }
    }

    fun releaseAll() {
        sendReport(KEYBOARD_REPORT_ID, ByteArray(8))
        sendReport(MOUSE_REPORT_ID, ByteArray(4))
        sendReport(REMOTE_REPORT_ID, REMOTE_INPUT_NONE)
    }

    // ---- Internals ----

    private fun createHidFunction(name: String, descriptor: ByteArray, reportLength: Int, protocol: Int, subclass: Int) {
        val descB64 = android.util.Base64.encodeToString(descriptor, android.util.Base64.NO_WRAP)
        runRoot(
            "mkdir -p /config/usb_gadget/g1/functions/$name",
            "echo $protocol > /config/usb_gadget/g1/functions/$name/protocol",
            "echo $subclass > /config/usb_gadget/g1/functions/$name/subclass",
            "echo $reportLength > /config/usb_gadget/g1/functions/$name/report_length",
            // base64 is the most reliable way to move binary across su shells
            "echo $descB64 | base64 -d > /config/usb_gadget/g1/functions/$name/report_desc"
        )
    }

    private fun bindFunction(name: String) {
        runRoot("cd /config/usb_gadget/g1/configs/b.1 && ln -sf ../../../../usb_gadget/g1/functions/$name $name")
    }

    private fun rebindUdc() {
        runRoot(
            "echo \"\" > /config/usb_gadget/g1/UDC",
            "sleep 1",
            "echo a600000.dwc3 > /config/usb_gadget/g1/UDC",
            "sleep 1"
        )
    }

    private fun listHidNodes(): List<String> {
        val out = runRoot("ls /dev/hidg* 2>/dev/null || true")
        return out.split("\n").map { it.trim() }.filter { it.startsWith("/dev/hidg") }
    }

    private fun writeBytes(node: String, bytes: ByteArray) {
        val hex = bytes.joinToString("") { "%02x".format(it) }
        runRoot("printf '${hexToEscapes(hex)}' > $node")
    }

    private fun hexToEscapes(hex: String): String {
        val sb = StringBuilder()
        for (i in hex.indices step 2) {
            sb.append("\\x").append(hex, i, i + 2)
        }
        return sb.toString()
    }

    private fun runRoot(vararg commands: String): String {
        val cmd = commands.joinToString(" && ")
        val result = Shell.cmd(cmd).exec()
        return result.out.joinToString("\n")
    }
}
