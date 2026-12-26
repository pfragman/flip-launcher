package com.pfragman.fliplauncher.setup

import android.view.KeyEvent
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.keys.ModifierKey
import com.pfragman.fliplauncher.keys.ModifierKeyMap
import com.pfragman.fliplauncher.navigation.LauncherPageId
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupTest {
    private val phone = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2)
    private val none = ModifierKeyMap()

    @Test
    fun select_isTheMiddleKey_andNoOther() {
        assertEquals(KeyChoice.Take(none), SetupKeys.select(none, KeyEvent.KEYCODE_DPAD_CENTER, phone))
        assertEquals(KeyChoice.Taken, SetupKeys.select(none, KeyEvent.KEYCODE_F1, phone))
    }

    @Test
    fun select_onAPhoneWithoutAMiddleKey_takesTheFirstKey() {
        val choice = SetupKeys.select(none, KeyEvent.KEYCODE_F1, setOf(KeyEvent.KEYCODE_F1))
        assertEquals(KeyChoice.Take(ModifierKeyMap(center = KeyEvent.KEYCODE_F1)), choice)
    }

    @Test
    fun wrongPresses_areAnsweredInTurn_thenWithDotsUpTo69() {
        val first = listOf(R.string.setup_wrong_1, R.string.setup_wrong_2, R.string.setup_wrong_3, R.string.setup_wrong_4)
        assertEquals(first, (1..4).map(SetupJokes::answer))
        assertTrue((5..68).all { SetupJokes.answer(it) == R.string.setup_wrong_dots && SetupJokes.hasSeenDots(it) })
        assertEquals(R.string.setup_wrong_nice, SetupJokes.answer(69))
        assertFalse(SetupJokes.hasSeenDots(4))
    }

    @Test
    fun goodbye_followsTheClock() {
        val hours = mapOf(3 to R.string.setup_bye_night, 4 to R.string.setup_bye_morning, 6 to R.string.setup_bye_morning, 7 to R.string.setup_bye_day,
            17 to R.string.setup_bye_day, 18 to R.string.setup_bye_evening, 19 to R.string.setup_bye_evening, 20 to R.string.setup_bye_night, 0 to R.string.setup_bye_night)
        hours.forEach { (hour, text) -> assertEquals("at $hour", text, SetupJokes.goodbye(hour)) }
    }

    @Test
    fun arrowsNumbersAndBack_keepTheirJob() {
        listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_POUND, KeyEvent.KEYCODE_VOLUME_UP).forEach {
            assertEquals(KeyChoice.Taken, SetupKeys.select(none, it, phone))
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
        assertTrue(TourTips.isTry(LauncherPageId.APP_DRAWER, KeyEvent.KEYCODE_6))
        assertFalse(TourTips.isTry(LauncherPageId.APP_DRAWER, KeyEvent.KEYCODE_1))
        assertEquals(R.string.tour_apps_done, TourTips.tip(LauncherPageId.APP_DRAWER, tried = true, picksFavorite = false))
        assertEquals(R.string.tour_pick, TourTips.tip(LauncherPageId.APP_DRAWER, tried = false, picksFavorite = true))
        assertNull(TourTips.tip(LauncherPageId.SPEED_DIAL, tried = false, picksFavorite = false))
    }

    @Test
    fun lookingAround_letsNothingOpen_butAFavoriteBeChosen() {
        val center = KeyEvent.KEYCODE_DPAD_CENTER
        listOf(LauncherPageId.APP_DRAWER, LauncherPageId.QUICK_TOGGLES, LauncherPageId.SETTINGS).forEach { page ->
            assertFalse(TourTips.allows(page, center, isAction = false, picksFavorite = false))
            assertFalse(TourTips.allows(page, KeyEvent.KEYCODE_F1, isAction = true, picksFavorite = false))
            assertTrue(TourTips.allows(page, KeyEvent.KEYCODE_DPAD_DOWN, isAction = false, picksFavorite = false))
            assertTrue(TourTips.allows(page, KeyEvent.KEYCODE_BACK, isAction = false, picksFavorite = false))
        }
        assertTrue(TourTips.allows(LauncherPageId.FAVORITES, center, isAction = false, picksFavorite = false))
        assertTrue(TourTips.allows(LauncherPageId.APP_DRAWER, center, isAction = false, picksFavorite = true))
        assertTrue(TourTips.allows(LauncherPageId.QUICK_TOGGLES, KeyEvent.KEYCODE_4, isAction = false, picksFavorite = false))
        assertFalse(TourTips.allows(LauncherPageId.QUICK_TOGGLES, KeyEvent.KEYCODE_1, isAction = false, picksFavorite = false))
    }

    @Test
    fun ownAddress_isTheOneInTheNetwork_neverThePhonesOwnLoop() {
        fun addresses(vararg texts: String) = texts.map(InetAddress::getByName)
        assertEquals("10.40.1.2", OwnAddress.choose(addresses("127.0.0.1", "fe80::1", "2001:db8::5", "10.40.1.2")))
        assertEquals("2001:db8:0:0:0:0:0:5", OwnAddress.choose(addresses("127.0.0.1", "192.0.0.4", "2001:db8::5")))
        assertNull(OwnAddress.choose(addresses("127.0.0.1", "::1", "fe80::1")))
    }
}
