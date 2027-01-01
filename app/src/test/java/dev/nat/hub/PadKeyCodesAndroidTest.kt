package dev.nat.hub

import android.view.KeyEvent
import dev.nat.hub.core.PadKeyCodes
import org.junit.Assert.assertEquals
import org.junit.Test

/** Menjaga angka di PadKeyCodes (logika murni) tetap sama dengan konstanta Android. */
class PadKeyCodesAndroidTest {
    @Test fun angkaSamaDenganKonstantaAndroid() {
        assertEquals(KeyEvent.KEYCODE_DPAD_UP, PadKeyCodes.DPAD_UP)
        assertEquals(KeyEvent.KEYCODE_DPAD_DOWN, PadKeyCodes.DPAD_DOWN)
        assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, PadKeyCodes.DPAD_LEFT)
        assertEquals(KeyEvent.KEYCODE_DPAD_RIGHT, PadKeyCodes.DPAD_RIGHT)
        assertEquals(KeyEvent.KEYCODE_BUTTON_A, PadKeyCodes.BUTTON_A)
        assertEquals(KeyEvent.KEYCODE_BUTTON_B, PadKeyCodes.BUTTON_B)
        assertEquals(KeyEvent.KEYCODE_BUTTON_X, PadKeyCodes.BUTTON_X)
        assertEquals(KeyEvent.KEYCODE_BUTTON_Y, PadKeyCodes.BUTTON_Y)
        assertEquals(KeyEvent.KEYCODE_BUTTON_L1, PadKeyCodes.BUTTON_L1)
        assertEquals(KeyEvent.KEYCODE_BUTTON_R1, PadKeyCodes.BUTTON_R1)
        assertEquals(KeyEvent.KEYCODE_BUTTON_START, PadKeyCodes.BUTTON_START)
        assertEquals(KeyEvent.KEYCODE_BUTTON_SELECT, PadKeyCodes.BUTTON_SELECT)
    }
}
