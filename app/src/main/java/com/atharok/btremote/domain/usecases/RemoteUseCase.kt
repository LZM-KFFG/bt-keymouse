package com.atharok.btremote.domain.usecases

import com.atharok.btremote.data.usb.UsbHidCore
import com.atharok.btremote.domain.entities.remoteInput.keyboard.virtualKeyboard.VirtualKeyboardLayout
import com.atharok.btremote.domain.entities.remoteInput.GestureScheme
import com.atharok.btremote.domain.entities.settings.RemoteSettings
import com.atharok.btremote.domain.repositories.BluetoothRepository
import com.atharok.btremote.domain.repositories.DataStoreRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class RemoteUseCase(
    private val bluetoothRepository: BluetoothRepository,
    private val dataStoreRepository: DataStoreRepository
) {

    private val usbHidCore: UsbHidCore = UsbHidCore()

    fun isUsbActive(): Boolean = usbHidCore.state.value == UsbHidCore.State.ACTIVE

    fun prepareUsbChannel(): Boolean = usbHidCore.prepare()

    fun teardownUsbChannel() = usbHidCore.teardown()

    fun useUsbChannel() = usbHidCore.activate()

    fun useBluetoothChannel() = usbHidCore.deactivate()

    // ---- Settings ----

    val remoteSettingsFlow: Flow<RemoteSettings> get() = dataStoreRepository.remoteSettingsFlow

    suspend fun saveGestureScheme(gestureScheme: GestureScheme) {
        dataStoreRepository.saveGestureScheme(gestureScheme)
    }

    suspend fun saveTouchpadWeight(touchpadWeight: Float) {
        dataStoreRepository.saveTouchpadWeight(touchpadWeight)
    }

    suspend fun saveTouchpadEnabled(touchpadEnabled: Boolean) {
        dataStoreRepository.saveTouchpadEnabled(touchpadEnabled)
    }

    // ---- Connection ----

    fun disconnectDevice(): Boolean {
        return bluetoothRepository.disconnectDevice()
    }

    // ---- Send ----

    private var useUsb: Boolean = false

    suspend fun updateInputChannel() {
        useUsb = dataStoreRepository.remoteSettingsFlow.first().useUsb
    }

    suspend fun saveUseUsb(useUsb: Boolean) {
        this.useUsb = useUsb
        dataStoreRepository.saveUseUsb(useUsb)
    }

    fun sendReport(id: Int, bytes: ByteArray): Boolean {
        return if (useUsb) {
            usbHidCore.sendReport(id, bytes)
        } else {
            bluetoothRepository.sendReport(id, bytes)
        }
    }

    suspend fun sendTextReport(
        text: String,
        virtualKeyboardLayout: VirtualKeyboardLayout,
        shouldSendEnter: Boolean
    ): Boolean {
        return bluetoothRepository.sendTextReport(text, virtualKeyboardLayout, shouldSendEnter)
    }
}