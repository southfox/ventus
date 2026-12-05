package org.forescoop.ventus.ui.common

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VentusShortcutTest {
    private fun match(keyCode: Int, command: Boolean = true, shift: Boolean = false, alt: Boolean = false) =
        VentusShortcut.match(keyCode, command, shift, alt)

    @Test
    fun commandShortcuts() {
        assertEquals(VentusShortcut.REFRESH, match(KeyEvent.KEYCODE_R))
        assertEquals(VentusShortcut.SEARCH, match(KeyEvent.KEYCODE_F))
        assertEquals(VentusShortcut.GRID, match(KeyEvent.KEYCODE_2))
        assertEquals(VentusShortcut.SETTINGS, match(KeyEvent.KEYCODE_COMMA))
        assertEquals(VentusShortcut.NEXT_HOUR, match(KeyEvent.KEYCODE_DPAD_RIGHT))
    }

    @Test
    fun refreshWithF5WithoutModifier() {
        assertEquals(VentusShortcut.REFRESH, match(KeyEvent.KEYCODE_F5, command = false))
    }

    @Test
    fun tvRemoteKeysWithoutModifier() {
        assertEquals(VentusShortcut.NEXT_HOUR, match(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, command = false))
        assertEquals(VentusShortcut.PREVIOUS_HOUR, match(KeyEvent.KEYCODE_MEDIA_REWIND, command = false))
        assertEquals(VentusShortcut.NEXT_HOUR, match(KeyEvent.KEYCODE_CHANNEL_UP, command = false))
        assertEquals(VentusShortcut.PREVIOUS_HOUR, match(KeyEvent.KEYCODE_CHANNEL_DOWN, command = false))
        assertEquals(VentusShortcut.SEARCH, match(KeyEvent.KEYCODE_SEARCH, command = false))
        assertNull(match(KeyEvent.KEYCODE_DPAD_CENTER, command = false))
    }

    @Test
    fun plainKeysAndOtherModifiersAreIgnored() {
        assertNull(match(KeyEvent.KEYCODE_R, command = false))
        assertNull(match(KeyEvent.KEYCODE_DPAD_RIGHT, command = false))
        assertNull(match(KeyEvent.KEYCODE_R, shift = true))
        assertNull(match(KeyEvent.KEYCODE_R, alt = true))
        assertNull(match(KeyEvent.KEYCODE_Z))
    }

    @Test
    fun shortcutsAreUnique() {
        val keys = VentusShortcut.entries.map { it.keyCode }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun availabilityByScreen() {
        assertTrue(VentusShortcut.isAvailable(VentusShortcut.NEXT_HOUR, "grid"))
        assertFalse(VentusShortcut.isAvailable(VentusShortcut.NEXT_HOUR, "settings"))
        assertFalse(VentusShortcut.isAvailable(VentusShortcut.NEXT_HOUR, "search"))
        assertFalse(VentusShortcut.isAvailable(VentusShortcut.SEARCH, "search"))
        assertTrue(VentusShortcut.isAvailable(VentusShortcut.DASHBOARD, "search"))
        assertTrue(VentusShortcut.isAvailable(VentusShortcut.SETTINGS, "favorites"))
        assertFalse(VentusShortcut.isAvailable(VentusShortcut.TOGGLE_FAVORITE, "favorites"))
    }
}
