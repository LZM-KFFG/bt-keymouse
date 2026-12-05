package com.atharok.btremote.domain.entities.remoteInput.keyboard.advancedKeyboard

import android.content.Context
import androidx.compose.ui.text.style.TextAlign
import com.atharok.btremote.R
import com.atharok.btremote.domain.entities.remoteInput.RemoteButtonProperties
import com.atharok.btremote.domain.entities.remoteInput.keyboard.KeyboardKey

/**
 * Compact 6-row keyboard layout, styled after handheld mini keyboards:
 *
 *   Esc  F1 ... F8  Backspace
 *   `  1 ... 0  -  =
 *   Tab  Q ... P  [  ]
 *   Caps A ... L  ;  '  \  Enter
 *   Shift Z ... M  ,  .  /  Up
 *   Ctrl  Meta  Alt  Space  AltGr  Left  Down  Right  Ctrl
 */
abstract class AdvancedKeyboardLayout(protected val context: Context) {

    abstract val line1: Array<AdvancedKeyboardKey>
    abstract val line2: Array<AdvancedKeyboardKey>
    abstract val line3: Array<AdvancedKeyboardKey>
    abstract val line4: Array<AdvancedKeyboardKey>

    val layout by lazy {

        val functionRow: Array<AdvancedKeyboardKey> = arrayOf(
            CharacterAdvancedKeyboardKey(
                byte = KeyboardKey.KEY_ESCAPE.byte,
                weight = 1.25f,
                text = context.getString(R.string.escape)
            ),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F1.byte, weight = 1f, text = "F1"),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F2.byte, weight = 1f, text = "F2"),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F3.byte, weight = 1f, text = "F3"),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F4.byte, weight = 1f, text = "F4"),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F5.byte, weight = 1f, text = "F5"),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F6.byte, weight = 1f, text = "F6"),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F7.byte, weight = 1f, text = "F7"),
            CharacterAdvancedKeyboardKey(byte = KeyboardKey.KEY_F8.byte, weight = 1f, text = "F8"),
            IconAdvancedKeyboardKey(
                properties = RemoteButtonProperties.KeyboardBackspaceButton,
                weight = 1.5f
            )
        )

        val bottomRow: Array<AdvancedKeyboardKey> = arrayOf(
            TextAdvancedKeyboardKey(
                byte = KeyboardKey.KEY_CTRL_LEFT.byte,
                weight = 1.25f,
                text = context.getString(R.string.ctrl),
                textAlign = TextAlign.Start
            ),
            TextAdvancedKeyboardKey(
                byte = KeyboardKey.KEY_META_LEFT.byte,
                weight = 1f,
                text = context.getString(R.string.meta)
            ),
            TextAdvancedKeyboardKey(
                byte = KeyboardKey.KEY_ALT.byte,
                weight = 1f,
                text = context.getString(R.string.alt)
            ),
            IconAdvancedKeyboardKey(
                properties = RemoteButtonProperties.KeyboardSpaceBarButton,
                weight = 2.5f
            ),
            TextAdvancedKeyboardKey(
                byte = KeyboardKey.KEY_ALT_GR.byte,
                weight = 1f,
                text = context.getString(R.string.alt_gr)
            ),
            IconAdvancedKeyboardKey(
                properties = RemoteButtonProperties.KeyboardLeftButton,
                weight = 1f
            ),
            IconAdvancedKeyboardKey(
                properties = RemoteButtonProperties.KeyboardDownButton,
                weight = 1f
            ),
            IconAdvancedKeyboardKey(
                properties = RemoteButtonProperties.KeyboardRightButton,
                weight = 1f
            ),
            TextAdvancedKeyboardKey(
                byte = KeyboardKey.KEY_CTRL_RIGHT.byte,
                weight = 1.25f,
                text = context.getString(R.string.ctrl),
                textAlign = TextAlign.End
            )
        )

        arrayOf<Array<AdvancedKeyboardKey>>(

            // Esc, F1 to F8, Backspace
            functionRow,

            // Number row (per language)
            line1,

            // Tab + top letter row (per language)
            arrayOf<AdvancedKeyboardKey>(
                IconAdvancedKeyboardKey(
                    properties = RemoteButtonProperties.KeyboardTabButton,
                    weight = 1.5f
                )
            ) + line2,

            // Caps Lock + home letter row (per language) + Enter
            arrayOf<AdvancedKeyboardKey>(
                CharacterAdvancedKeyboardKey(
                    byte = KeyboardKey.KEY_CAPS_LOCK.byte,
                    weight = 1.5f,
                    text = "Caps"
                )
            ) + line3 + arrayOf<AdvancedKeyboardKey>(
                IconAdvancedKeyboardKey(
                    properties = RemoteButtonProperties.KeyboardEnterButton,
                    weight = 1.5f
                )
            ),

            // Shift + bottom letter row (per language) + Arrow Up
            arrayOf<AdvancedKeyboardKey>(
                TextAdvancedKeyboardKey(
                    byte = KeyboardKey.KEY_SHIFT_LEFT.byte,
                    weight = 1.5f,
                    text = context.getString(R.string.shift),
                    textAlign = TextAlign.Start
                )
            ) + line4 + arrayOf<AdvancedKeyboardKey>(
                IconAdvancedKeyboardKey(
                    properties = RemoteButtonProperties.KeyboardUpButton,
                    weight = 1f
                )
            ),

            // Ctrl, Meta, Alt, Space bar, Alt Gr, Arrow Left/Down/Right, Ctrl
            bottomRow
        )
    }
}
