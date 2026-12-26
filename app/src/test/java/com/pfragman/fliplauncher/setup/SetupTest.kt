package com.pfragman.fliplauncher.setup

import android.view.KeyEvent
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.ui.ModifierKey
import com.pfragman.fliplauncher.ui.ModifierKeyMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupTest {
    private val phone = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2)
    private val none = ModifierKeyMap()

    @Test
    fun select_takesTheMiddleKeyAtOnce_andAnotherKeyOnlyTheSecondTime() {
        assertEquals(KeyChoice.Take(none), SetupKeys.select(none, KeyEvent.KEYCODE_DPAD_CENTER, phone, null))
        assertEquals(KeyChoice.AskAgain, SetupKeys.select(none, KeyEvent.KEYCODE_F1, phone, null))
        assertEquals(KeyChoice.AskAgain, SetupKeys.select(none, KeyEvent.KEYCODE_F1, phone, KeyEvent.KEYCODE_F2))
        assertEquals(KeyChoice.Take(ModifierKeyMap(center = KeyEvent.KEYCODE_F1)), SetupKeys.select(none, KeyEvent.KEYCODE_F1, phone, KeyEvent.KEYCODE_F1))
    }

    @Test
    fun select_onAPhoneWithoutAMiddleKey_takesTheFirstKey() {
        val choice = SetupKeys.select(none, KeyEvent.KEYCODE_F1, setOf(KeyEvent.KEYCODE_F1), null)
        assertEquals(KeyChoice.Take(ModifierKeyMap(center = KeyEvent.KEYCODE_F1)), choice)
    }

    @Test
    fun arrowsNumbersAndBack_keepTheirJob() {
        listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_POUND, KeyEvent.KEYCODE_VOLUME_UP).forEach {
            assertEquals(KeyChoice.Taken, SetupKeys.select(none, it, phone, null))
            assertEquals(KeyChoice.Taken, SetupKeys.modifier(none, ModifierKey.LEFT, it))
        }
    }

    @Test
    fun modifier_takesTheUsualKey_orAnyOtherOne() {
        assertEquals(KeyChoice.Take(none), SetupKeys.modifier(none, ModifierKey.LEFT, KeyEvent.KEYCODE_F1))
        val mail = SetupKeys.modifier(none, ModifierKey.LEFT, KeyEvent.KEYCODE_ENVELOPE)
        assertEquals(KeyChoice.Take(ModifierKeyMap(left = KeyEvent.KEYCODE_ENVELOPE)), mail)
    }

    @Test
    fun modifier_canBeSwapped_butNotOneKeyForBoth() {
        val swapped = SetupKeys.modifier(none, ModifierKey.LEFT, KeyEvent.KEYCODE_F2) as KeyChoice.Take
        assertEquals(KeyChoice.OtherSide, SetupKeys.modifier(swapped.map, ModifierKey.RIGHT, KeyEvent.KEYCODE_F2))
        assertEquals(
            KeyChoice.Take(ModifierKeyMap(left = KeyEvent.KEYCODE_F2, right = KeyEvent.KEYCODE_F1)),
            SetupKeys.modifier(swapped.map, ModifierKey.RIGHT, KeyEvent.KEYCODE_F1)
        )
    }

    @Test
    fun modifier_selectKeySkips_alsoAChosenOne() {
        assertEquals(KeyChoice.Skip, SetupKeys.modifier(none, ModifierKey.LEFT, KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(KeyChoice.Skip, SetupKeys.modifier(ModifierKeyMap(center = KeyEvent.KEYCODE_F3), ModifierKey.RIGHT, KeyEvent.KEYCODE_F3))
    }

    @Test
    fun stages_goBothWays_andOnlyTheFirstThreeAskForAKey() {
        assertNull(SetupStage.WELCOME.previous())
        assertNull(SetupStage.CHEAT_SHEET.next())
        assertEquals(SetupStage.LOOK_AROUND, SetupStage.RIGHT_KEY.next())
        assertEquals(listOf(SetupStage.WELCOME, SetupStage.LEFT_KEY, SetupStage.RIGHT_KEY), SetupStage.entries.filter { it.asksForKey })
    }

    @Test
    fun tips_changeOnceTheirKeyWasPressed() {
        assertTrue(TourTips.isTry(LauncherPageId.APP_DRAWER, KeyEvent.KEYCODE_6, null))
        assertFalse(TourTips.isTry(LauncherPageId.APP_DRAWER, KeyEvent.KEYCODE_1, null))
        assertTrue(TourTips.isTry(LauncherPageId.SETTINGS, KeyEvent.KEYCODE_F2, ModifierKey.RIGHT))
        assertEquals(R.string.tour_apps_done, TourTips.tip(LauncherPageId.APP_DRAWER, tried = true, picksFavorite = false))
        assertEquals(R.string.tour_pick, TourTips.tip(LauncherPageId.APP_DRAWER, tried = false, picksFavorite = true))
        assertNull(TourTips.tip(LauncherPageId.SPEED_DIAL, tried = false, picksFavorite = false))
    }
}
