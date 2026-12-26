package com.pfragman.fliplauncher

import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.ViewInteraction
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationSnapshot
import com.pfragman.fliplauncher.notifications.NotificationState
import com.pfragman.fliplauncher.timer.LauncherTimer
import com.pfragman.fliplauncher.timer.TimerRingService
import com.pfragman.fliplauncher.timer.TimerState
import com.pfragman.fliplauncher.timer.TimerStore
import com.pfragman.fliplauncher.ui.QuickTileView
import com.pfragman.fliplauncher.ui.SettingsItemView
import com.pfragman.fliplauncher.ui.ModifierKeyBar
import com.pfragman.fliplauncher.ui.TimerMinutes
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickTogglesUiTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val tiles = listOf(R.id.tile_wifi, R.id.tile_bluetooth, R.id.tile_hotspot, R.id.tile_sound, R.id.tile_dnd, R.id.tile_timer)

    @Before
    fun setUp() {
        activityRule.scenario.onActivity { activity ->
            LauncherUiTestHelper.resetNotificationState(activity.applicationContext)
            SettingsRepository(activity).setTimerMinutes(5)
        }
    }

    @Test
    fun quickToggles_showsTheTiles_withWifiFocused() {
        openQuickToggles()

        tiles.forEach { onView(withId(it)).check(matches(isDisplayed())) }
        onView(withId(R.id.tile_wifi)).check(matches(hasFocus()))
    }

    @Test
    fun quickToggles_dpadWalksTheTileGrid_andRightEdgeReturnsHome() {
        openQuickToggles()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        onView(withId(R.id.tile_bluetooth)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        onView(withId(R.id.tile_hotspot)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        onView(withId(R.id.tile_timer)).check(matches(hasFocus()))

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertMainPageVisible()
    }

    @Test
    fun numberKeys_pressTheTilesInOrder_fromTheTilesAndFromANotification() {
        openQuickToggles()
        val pressed = mutableListOf<Int>()
        activityRule.scenario.onActivity { activity ->
            // Records the press instead of switching the phone's Wi-Fi, sound and so on.
            tiles.forEach { id -> activity.findViewById<QuickTileView>(id).bind({ pressed += id }, {}) }
        }
        (KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_7).forEach(LauncherUiTestHelper::pressDpad)
        assertEquals(tiles, pressed)
        LauncherUiAssertions.assertQuickTogglesPageVisible()

        sendNotificationState(NotificationState(activeCall = null, latestNotification = messageSnapshot("Bob", "Hello")))
        LauncherUiTestHelper.pressDpadUntil(activityRule.scenario, KeyEvent.KEYCODE_DPAD_DOWN, maxPresses = 5) {
            it.currentFocus?.tag is NotificationSnapshot
        }
        pressed.clear()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_5)
        assertEquals(listOf(R.id.tile_dnd), pressed)
        activityRule.scenario.onActivity { assertTrue(it.currentFocus?.tag is NotificationSnapshot) }
    }

    @Test
    fun rightModifierKey_isEmpty() {
        openQuickToggles()
        activityRule.scenario.onActivity { activity ->
            assertEquals("", activity.findViewById<ModifierKeyBar>(R.id.modifier_key_bar).rightText().toString())
        }
    }

    @Test
    fun timerKey_opensTheTimerPicker() {
        openQuickToggles()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_6)
        timerList().check(matches(isDisplayed()))
    }

    @Test
    fun timerList_offersSixLengthsFromTwoMinutes_opensOnTheLastOne_andOtherAsksForANumber() {
        assertEquals(listOf(2, 5, 10, 15, 30, 60), TimerMinutes.PRESETS)
        SettingsRepository(context).setTimerMinutes(10)
        try {
            openQuickToggles()
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_6)
            onView(allOf(isAssignableFrom(SettingsItemView::class.java), hasFocus())).inRoot(isDialog())
                .check(matches(hasDescendant(withText(minutes(10)))))
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_7)
            timerValue().check(matches(withText(minutes(10))))
            pressBack()
            timerList().check(matches(isDisplayed()))
        } finally {
            SettingsRepository(context).setTimerMinutes(TimerMinutes.DEFAULT)
        }
    }

    @Test
    fun soundTile_centerMovesFromRingToVibrate() {
        val audio = context.getSystemService(AudioManager::class.java)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        openQuickToggles()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        onView(withId(R.id.tile_sound)).check(matches(withContentDescription(soundDescription(R.string.ringer_mode_normal))))

        // A press, not a hold: Android's own center handling clicks on release.
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.tile_sound)).check(matches(withContentDescription(soundDescription(R.string.ringer_mode_vibrate))))
        }
        assertEquals(AudioManager.RINGER_MODE_VIBRATE, audio.ringerMode)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
    }

    @Test
    fun notifications_areListedUnderTheTiles_withClearAllFirst() {
        openQuickToggles()
        sendNotificationState(NotificationState(activeCall = null, latestNotification = messageSnapshot("Bob", "Hello")))
        LauncherUiTestHelper.waitForCheck {
            onView(withText("Bob: Hello")).check(matches(isDisplayed()))
        }

        LauncherUiTestHelper.pressDpadUntil(activityRule.scenario, KeyEvent.KEYCODE_DPAD_DOWN, maxPresses = 3) {
            it.currentFocus?.parent == it.findViewById<View>(R.id.notification_list)
        }
        onView(withId(R.id.notification_clear_all)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        activityRule.scenario.onActivity { activity ->
            val focused = activity.currentFocus
            assertTrue("focus went to $focused", focused?.tag is NotificationSnapshot)
        }
    }

    @Test
    fun accessOffer_isACardThatClearRemovesForGood() {
        assumeFalse(NotificationAccess.isEnabled(context))
        SettingsRepository(context).setAccessOfferCleared(false)
        openQuickToggles()
        LauncherUiTestHelper.pressDpadUntil(activityRule.scenario, KeyEvent.KEYCODE_DPAD_DOWN, maxPresses = 4) {
            it.currentFocus?.id == R.id.notification_access_offer
        }
        onView(withId(R.id.modifier_key_left)).check(matches(withText(R.string.modifier_key_clear)))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        onView(withId(R.id.notification_access_offer)).check(doesNotExist())
        assertTrue(SettingsRepository(context).isAccessOfferCleared())
        SettingsRepository(context).setAccessOfferCleared(false)
    }

    @Test
    fun notifications_whenTheFocusedRowGoesAway_focusReturnsToTheTiles() {
        openQuickToggles()
        sendNotificationState(NotificationState(activeCall = null, latestNotification = messageSnapshot("Bob", "Hello")))
        LauncherUiTestHelper.waitForCheck {
            onView(withText("Bob: Hello")).check(matches(isDisplayed()))
        }
        LauncherUiTestHelper.pressDpadUntil(activityRule.scenario, KeyEvent.KEYCODE_DPAD_DOWN, maxPresses = 4) {
            it.currentFocus?.id == R.id.notification_clear_all
        }

        sendNotificationState(NotificationState(activeCall = null, latestNotification = null))
        // Without notification access the list keeps one row, the offer to allow it, which may take the focus.
        LauncherUiTestHelper.waitForCheck {
            activityRule.scenario.onActivity { activity ->
                val focused = activity.currentFocus
                val stillOnPage = focused?.id == R.id.tile_sound ||
                    (focused?.parent == activity.findViewById<View>(R.id.notification_list) && focused.id != R.id.notification_clear_all)
                assertTrue("focus went to $focused", stillOnPage)
            }
        }
    }

    @Test
    fun timerPicker_takesDpadAndNumberKeys_andBackClosesWithoutStarting() {
        openTimerPicker()
        timerValue().check(matches(withText(minutes(5))))
        activityRule.scenario.onActivity { activity ->
            val bar = activity.findViewById<ModifierKeyBar>(R.id.modifier_key_bar)
            assertEquals(activity.getString(R.string.modifier_key_close), bar.leftText().toString())
            assertEquals(activity.getString(R.string.modifier_key_start), bar.rightText().toString())
        }

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        timerValue().check(matches(withText(minutes(6))))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        timerValue().check(matches(withText(minutes(10))))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_2)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_5)
        timerValue().check(matches(withText(minutes(25))))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        timerValue().check(matches(withText(minutes(24))))

        pressBack()
        timerList().check(matches(isDisplayed()))
        pressBack()
        LauncherUiAssertions.assertQuickTogglesPageVisible()
        assertEquals(5, SettingsRepository(context).getTimerMinutes())
    }

    @Test
    fun timerPicker_leftModifierKeyCloses() {
        openTimerPicker()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        timerList().check(matches(isDisplayed()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        LauncherUiAssertions.assertQuickTogglesPageVisible()
    }

    @Test
    fun startedTimer_showsUnderTheControls_andPausesResumesAndCancels() {
        openQuickToggles()
        try {
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_6)
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_1)
            LauncherUiTestHelper.waitForCheck { onView(withId(R.id.timer_card)).check(matches(isDisplayed())) }
            assertEquals(2, LauncherTimer.state(context)?.minutes)

            LauncherUiTestHelper.pressDpadUntil(activityRule.scenario, KeyEvent.KEYCODE_DPAD_DOWN, maxPresses = 3) {
                it.currentFocus?.id == R.id.timer_card_pause
            }
            onView(withId(R.id.timer_card_pause)).check(matches(hasFocus()))
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(TimerState.Phase.PAUSED, LauncherTimer.state(context)?.phase)
            onView(withId(R.id.timer_card_pause)).check(matches(withText(R.string.timer_resume)))
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(TimerState.Phase.RUNNING, LauncherTimer.state(context)?.phase)

            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
            assertNull(LauncherTimer.state(context))
            onView(withId(R.id.timer_card)).check(matches(withEffectiveVisibility(Visibility.GONE)))
            onView(withId(R.id.tile_timer)).check(matches(hasFocus()))
        } finally {
            activityRule.scenario.onActivity { LauncherTimer.cancel(it) }
            SettingsRepository(context).setTimerMinutes(TimerMinutes.DEFAULT)
        }
    }

    @Test
    fun timerAtItsEnd_ringsWithAWindow_thatAnyKeyStops() {
        activityRule.scenario.onActivity {
            TimerStore(it).save(TimerState(TimerState.Phase.RUNNING, 2, endsAtMs = SystemClock.elapsedRealtime() + 1000))
            LauncherTimer.restore(it)
        }
        try {
            LauncherUiTestHelper.waitForCheck(timeoutMs = 15000L) { onView(withId(R.id.timer_alert_stop)).check(matches(isDisplayed())) }
            assertTrue(TimerRingService.isRunning)
            SystemClock.sleep(1000)
            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_5)
            LauncherUiTestHelper.waitForCheck { assertFalse(TimerRingService.isRunning) }
            assertNull(LauncherTimer.state(context))
            LauncherUiAssertions.assertMainPageVisible()
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { LauncherTimer.cancel(context) }
        }
    }

    private fun openQuickToggles() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT)
        LauncherUiAssertions.assertQuickTogglesPageVisible()
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.tile_wifi)).check(matches(hasFocus()))
        }
    }

    /** The timer is the last tile of the second row: right, right, down from Wi-Fi. */
    private fun openTimerPicker() {
        openQuickToggles()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        onView(withId(R.id.tile_timer)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_7) // Other…
        timerValue().check(matches(isDisplayed()))
    }

    private fun sendNotificationState(state: NotificationState) {
        activityRule.scenario.onActivity { NotificationBridge.sendStateUpdate(state) }
    }

    private fun messageSnapshot(title: String, body: String) = NotificationSnapshot(
        packageName = "com.whatsapp",
        title = title,
        body = body,
        category = null,
        isOngoing = false,
        postTime = 2L,
        isCall = false,
        actions = emptyList(),
        notificationKey = "com.whatsapp:2:"
    )

    private fun timerList(): ViewInteraction = onView(withText(R.string.timer_other)).inRoot(isDialog())

    private fun timerValue(): ViewInteraction = onView(withId(R.id.timer_value)).inRoot(isDialog())

    private fun soundDescription(mode: Int): String =
        context.getString(R.string.quick_tile_description, context.getString(R.string.quick_tile_sound), context.getString(mode))

    private fun minutes(value: Int): String = context.getString(R.string.timer_minutes, value)
}
