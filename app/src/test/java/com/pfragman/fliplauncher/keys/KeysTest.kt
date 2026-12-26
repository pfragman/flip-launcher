package com.pfragman.fliplauncher.keys

import android.view.KeyEvent
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.ui.ModifierKey
import com.pfragman.fliplauncher.ui.ModifierKeyMap
import com.pfragman.fliplauncher.ui.ModifierKeyRoles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeysTest {
    private val hold5 = KeySlot(KeyEvent.KEYCODE_5, KeyPress.HOLD)
    private val tap5 = KeySlot(KeyEvent.KEYCODE_5, KeyPress.TAP)
    private val tapUp = KeySlot(KeyEvent.KEYCODE_DPAD_UP, KeyPress.TAP)

    @Test
    fun actions_surviveStoring() {
        listOf(
            KeyAction.Nothing,
            KeyAction.App("com.example/com.example.Main"),
            KeyAction.Page(LauncherPageId.FAVORITES),
            KeyAction.Call("Ana | work", "+41 79 123 45 67")
        ).forEach { assertEquals(it, KeyAction.decode(KeyAction.encode(it))) }
    }

    @Test
    fun unknownStoredText_meansBuiltIn() {
        listOf(null, "", "page:GONE", "app:nothing", "call:|Ana", "later:thing").forEach { assertNull(KeyAction.decode(it)) }
    }

    @Test
    fun digitsDial_untilChanged_andHoldingLeavesTheTapAlone() {
        val held = KeyMappings().with(hold5, KeyAction.App("a/b"))
        assertEquals(KeyAction.Dial("5"), held.actionFor(tap5))
        assertEquals(KeyAction.App("a/b"), held.actionFor(hold5))
        assertTrue(held.waitsForHold(KeyEvent.KEYCODE_5))
        assertFalse(KeyMappings().waitsForHold(KeyEvent.KEYCODE_5))
        assertFalse(KeyMappings().with(hold5, KeyAction.Nothing).waitsForHold(KeyEvent.KEYCODE_5))
        assertEquals(KeyMappings(), held.with(hold5, null))
    }

    @Test
    fun builtInDigit_coversTheKeypadOnly() {
        assertEquals("0", KeyMappings.builtInDigit(KeyEvent.KEYCODE_0))
        assertEquals("9", KeyMappings.builtInDigit(KeyEvent.KEYCODE_9))
        assertEquals("*", KeyMappings.builtInDigit(KeyEvent.KEYCODE_STAR))
        assertEquals("#", KeyMappings.builtInDigit(KeyEvent.KEYCODE_POUND))
        assertNull(KeyMappings.builtInDigit(KeyEvent.KEYCODE_CALL))
        assertNull(KeyMappings.builtInDigit(KeyEvent.KEYCODE_A))
    }

    @Test
    fun settings_mustStayReachable() {
        val keys = listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_5)
        val lost = KeyMappings().with(tapUp, KeyAction.Nothing)
        assertTrue(KeyMappings().canReachSettings(keys))
        assertFalse(lost.canReachSettings(keys))
        assertTrue(lost.with(hold5, KeyAction.Page(LauncherPageId.SETTINGS)).canReachSettings(keys))
        assertFalse(lost.with(hold5, KeyAction.Page(LauncherPageId.SETTINGS)).canReachSettings(listOf(KeyEvent.KEYCODE_DPAD_UP)))
    }

    @Test
    fun catalog_listsPhoneKeys_notAClaimedKeyboard() {
        val claimed = (1..KeyEvent.KEYCODE_F12).toSet() - KeyEvent.KEYCODE_CAMERA
        val listed = KeyCatalog.listed(claimed, pressed = setOf(KeyEvent.KEYCODE_Q))
        assertTrue(KeyEvent.KEYCODE_5 in listed && KeyEvent.KEYCODE_F4 in listed)
        assertFalse(KeyEvent.KEYCODE_A in listed)
        assertFalse(KeyEvent.KEYCODE_BACK in listed)
        assertFalse(KeyEvent.KEYCODE_CAMERA in listed)
        assertEquals(KeyEvent.KEYCODE_Q, listed.last())
        assertEquals(listed.size, listed.toSet().size)
    }

    @Test
    fun tracker_tapsAtOnceWithoutAHoldAction() {
        val tracker = KeyPressTracker()
        assertEquals(KeyPress.TAP, tracker.onDown(8, 0, waitsForHold = false))
        assertTrue(tracker.owns(8))
        assertNull(tracker.onDown(8, 1, waitsForHold = false))
        assertNull(tracker.onUp(8))
        assertFalse(tracker.owns(8))
    }

    @Test
    fun tracker_typingKeyTapsOnRelease_howeverLongItIsDown() {
        val tracker = KeyPressTracker()
        assertNull(tracker.onDown(8, 0, waitsForHold = false, tapsOnRelease = true))
        assertNull(tracker.onDown(8, 1, waitsForHold = false))
        assertTrue(tracker.owns(8))
        assertEquals(KeyPress.TAP, tracker.onUp(8))

        assertNull(tracker.onDown(8, 0, waitsForHold = true, tapsOnRelease = true))
        assertEquals(KeyPress.HOLD, tracker.onDown(8, 1, waitsForHold = false))
        assertNull(tracker.onUp(8))
    }

    @Test
    fun tracker_withAHoldAction_tapsOnRelease_orHoldsOnce() {
        val tracker = KeyPressTracker()
        assertNull(tracker.onDown(8, 0, waitsForHold = true))
        assertEquals(KeyPress.TAP, tracker.onUp(8))

        assertNull(tracker.onDown(8, 0, waitsForHold = true))
        assertEquals(KeyPress.HOLD, tracker.onDown(8, 1, waitsForHold = true))
        assertNull(tracker.onDown(8, 2, waitsForHold = true))
        assertNull(tracker.onUp(8))

        assertNull(tracker.onDown(8, 0, waitsForHold = true))
        tracker.reset()
        assertNull(tracker.onUp(8))
    }

    @Test
    fun modifierKeyRoles_refuseKeysWithAJob_andKeepOneKeyPerSide() {
        val map = ModifierKeyMap()
        assertEquals(map, ModifierKeyRoles.withModifierKey(map, ModifierKey.LEFT, KeyEvent.KEYCODE_F1))
        assertNull(ModifierKeyRoles.withModifierKey(map, ModifierKey.LEFT, KeyEvent.KEYCODE_5))
        assertNull(ModifierKeyRoles.withModifierKey(map, ModifierKey.LEFT, KeyEvent.KEYCODE_DPAD_UP))
        assertNull(ModifierKeyRoles.withModifierKey(map, ModifierKey.LEFT, KeyEvent.KEYCODE_VOLUME_UP))
        val left = ModifierKeyRoles.withModifierKey(map, ModifierKey.LEFT, KeyEvent.KEYCODE_F3)!!
        assertEquals(KeyEvent.KEYCODE_F3, left.left)
        assertNull(ModifierKeyRoles.withModifierKey(left, ModifierKey.RIGHT, KeyEvent.KEYCODE_F3))
        assertEquals(ModifierKeyMap(), ModifierKeyRoles.without(left, KeyEvent.KEYCODE_F3))
        assertEquals(KeyEvent.KEYCODE_F4, ModifierKeyRoles.withCenter(map, KeyEvent.KEYCODE_F4)?.center)
        assertNull(ModifierKeyRoles.withCenter(map, KeyEvent.KEYCODE_STAR))
        assertEquals(map, ModifierKeyRoles.withCenter(map, KeyEvent.KEYCODE_DPAD_CENTER))
    }

    @Test
    fun keySettingsScreens_areFoundByName() {
        assertTrue(KeyScreenNames.looksLikeKeySettings("jp.kyocera.customizekey.CustomizeKeyActivity"))
        assertTrue(KeyScreenNames.looksLikeKeySettings("com.vendor.settings.ProgrammableKeySettings"))
        assertTrue(KeyScreenNames.looksLikeKeySettings("com.vendor.Side_key"))
        assertFalse(KeyScreenNames.looksLikeKeySettings("jp.kyocera.customizekey.afp.CustomizeKeyPickerActivity"))
        assertFalse(KeyScreenNames.looksLikeKeySettings("com.android.settings.KeyboardSettings"))
        assertFalse(KeyScreenNames.looksLikeKeySettings("com.vendor.MultiKeyboardActivity"))
    }
}
