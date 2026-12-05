package com.atharok.btremote.domain.entities.remoteInput

import com.atharok.btremote.common.utils.KEYBOARD_REPORT_ID
import com.atharok.btremote.common.utils.REMOTE_INPUT_NONE
import com.atharok.btremote.common.utils.REMOTE_REPORT_ID

/**
 * Gesture scheme: which shortcut table multi-finger gestures translate into,
 * depending on the kind of device being controlled.
 */
enum class GestureScheme {
    /** Windows-optimised: Alt+Tab, Win+Tab, Win+D, virtual desktops, Win+N. */
    WINDOWS,

    /** Android-optimised: Home, Recents, Back, notification shade, lock, screenshot. */
    ANDROID
}

/**
 * Directional multi-finger swipe / tap gesture performed on the touchpad.
 */
enum class TouchpadGesture {
    THREE_FINGER_SWIPE_LEFT,
    THREE_FINGER_SWIPE_RIGHT,
    THREE_FINGER_SWIPE_UP,
    THREE_FINGER_SWIPE_DOWN,
    THREE_FINGER_TAP,
    FOUR_FINGER_SWIPE_LEFT,
    FOUR_FINGER_SWIPE_RIGHT,
    FOUR_FINGER_SWIPE_UP,
    FOUR_FINGER_SWIPE_DOWN,
    FOUR_FINGER_TAP
}

/**
 * One HID report pair for a gesture. Android actions mostly travel on the
 * consumer-page report (REMOTE_REPORT_ID, 16-bit usage array), Windows
 * shortcuts on the keyboard report ([modifier bitmask, keycode]).
 *
 * Verified chains (HID usage -> Linux keycode -> Android Generic.kl):
 *  - consumer 0x223 AC Home         -> KEY_HOMEPAGE(172)  -> HOME
 *  - consumer 0x224 AC Back         -> KEY_BACK(158)      -> BACK
 *  - consumer 0x2A2 Desktop Show All -> KEY_ALL_APPL.(204) -> NOTIFICATION
 *  - consumer 0x0CF Voice Command   -> KEY_VOICECOMMAND   -> VOICE_ASSIST
 *  - consumer 0x032 Sleep            -> KEY_SLEEP(142)     -> SLEEP (lock screen)
 *  - keyboard  0x46 PrintScreen      -> KEY_SYSRQ(99)      -> SYSRQ (screenshot)
 *  - keyboard  Meta+Tab             -> PhoneWindowManager chord -> Recents
 */
data class GestureReport(
    val reportId: Int,
    val press: ByteArray,
    val release: ByteArray = byteArrayOf(0x00, 0x00)
) {
    companion object {
        fun keyboard(press: ByteArray) = GestureReport(
            reportId = KEYBOARD_REPORT_ID,
            press = press
        )

        fun consumer(usage: Int) = GestureReport(
            reportId = REMOTE_REPORT_ID,
            press = byteArrayOf((usage and 0xFF).toByte(), (usage shr 8).toByte()),
            release = REMOTE_INPUT_NONE
        )
    }
}

object GestureMappings {

    // HID keyboard modifier bits
    private const val MOD_CTRL: Byte = 0x01
    private const val MOD_ALT: Byte = 0x04
    private const val MOD_META: Byte = 0x08

    // HID keyboard key codes
    private const val KEY_TAB: Byte = 0x2B
    private const val KEY_D: Byte = 0x07
    private const val KEY_N: Byte = 0x11
    private const val KEY_LEFT: Byte = 0x50
    private const val KEY_RIGHT: Byte = 0x4F
    private const val KEY_PRINT_SCREEN: Byte = 0x46
    private const val KEY_SEARCH: Byte = 0x65 // Linux 217 -> Android SEARCH

    // HID consumer-page usages
    private const val USAGE_AC_HOME = 0x223
    private const val USAGE_AC_BACK = 0x224
    private const val USAGE_ALL_APPLICATIONS = 0x2A2
    private const val USAGE_VOICE_COMMAND = 0x0CF
    private const val USAGE_SLEEP = 0x032

    fun reportFor(gesture: TouchpadGesture, scheme: GestureScheme): GestureReport? = when (scheme) {
        GestureScheme.WINDOWS -> windowsReport(gesture)
        GestureScheme.ANDROID -> androidReport(gesture)
    }

    private fun windowsReport(gesture: TouchpadGesture): GestureReport? = when (gesture) {
        // App switching: Alt+Tab / Shift+Alt+Tab
        TouchpadGesture.THREE_FINGER_SWIPE_LEFT,
        TouchpadGesture.THREE_FINGER_SWIPE_RIGHT ->
            GestureReport.keyboard(press = byteArrayOf(MOD_ALT, KEY_TAB))

        // Task view / show desktop
        TouchpadGesture.THREE_FINGER_SWIPE_UP ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_TAB))
        TouchpadGesture.THREE_FINGER_SWIPE_DOWN ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_D))

        // Keep middle click on three-finger tap (more useful than Win+S search)
        TouchpadGesture.THREE_FINGER_TAP -> null

        // Virtual desktop switching
        TouchpadGesture.FOUR_FINGER_SWIPE_LEFT ->
            GestureReport.keyboard(press = byteArrayOf(((MOD_CTRL.toInt() or MOD_META.toInt()).toByte()), KEY_LEFT))
        TouchpadGesture.FOUR_FINGER_SWIPE_RIGHT ->
            GestureReport.keyboard(press = byteArrayOf(((MOD_CTRL.toInt() or MOD_META.toInt()).toByte()), KEY_RIGHT))
        TouchpadGesture.FOUR_FINGER_SWIPE_UP ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_TAB))
        TouchpadGesture.FOUR_FINGER_SWIPE_DOWN ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_D))

        // Notification center
        TouchpadGesture.FOUR_FINGER_TAP ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_N))
    }

    private fun androidReport(gesture: TouchpadGesture): GestureReport? = when (gesture) {
        // Recents (Meta+Tab chord is intercepted by Android's PhoneWindowManager)
        TouchpadGesture.THREE_FINGER_SWIPE_LEFT,
        TouchpadGesture.THREE_FINGER_SWIPE_RIGHT ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_TAB))

        // Home / notification shade
        TouchpadGesture.THREE_FINGER_SWIPE_UP ->
            GestureReport.consumer(USAGE_AC_HOME)
        // AOSP's Generic.kl has no HID usage mapped to NOTIFICATION
        // (0x2A2/0x1A2 are ALL_APPS, i.e. the app drawer), so no HID key can
        // open the shade on stock Android. The system chord Meta+N is handled
        // by WindowManagerService instead.
        TouchpadGesture.THREE_FINGER_SWIPE_DOWN ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_N))

        // Back
        TouchpadGesture.THREE_FINGER_TAP ->
            GestureReport.consumer(USAGE_AC_BACK)

        // Lock screen / screenshot (voice assistant removed by request)
        TouchpadGesture.FOUR_FINGER_TAP -> null
        TouchpadGesture.FOUR_FINGER_SWIPE_UP ->
            GestureReport.consumer(USAGE_SLEEP)
        TouchpadGesture.FOUR_FINGER_SWIPE_DOWN ->
            GestureReport.keyboard(press = byteArrayOf(0x00, KEY_PRINT_SCREEN))

        TouchpadGesture.FOUR_FINGER_SWIPE_LEFT,
        TouchpadGesture.FOUR_FINGER_SWIPE_RIGHT ->
            GestureReport.keyboard(press = byteArrayOf(MOD_META, KEY_TAB))
    }
}
