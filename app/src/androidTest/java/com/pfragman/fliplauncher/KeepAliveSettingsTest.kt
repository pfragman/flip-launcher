package com.pfragman.fliplauncher

import android.view.KeyEvent
import android.widget.TextView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.action.ViewActions.pressKey
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.keepalive.BackgroundEntry
import com.pfragman.fliplauncher.keepalive.KeepAlivePolicy
import com.pfragman.fliplauncher.keepalive.KeepAliveStore
import com.pfragman.fliplauncher.ui.SettingsItemView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeepAliveSettingsTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = KeepAliveStore(context)

    @Before
    fun setUp() = store.clear()

    @After
    fun tearDown() = store.clear()

    @Test
    fun leftAndRight_changeTheGap() {
        openKeepAlive()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(5, store.gapMinutes())
        repeat(2) { LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT) }
        assertEquals(60, store.gapMinutes())
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(KeepAlivePolicy.RIGHT_AWAY, store.gapMinutes())
    }

    @Test
    fun chosenApp_isListedWithItsLastRestart_andCanBeTakenOff() {
        store.add(REMOVED_APP)
        openKeepAlive()
        // The first line goes up to the last one, which is the chosen app.
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        activityRule.scenario.onActivity {
            val row = it.currentFocus as SettingsItemView
            assertEquals(REMOVED_APP, row.title.toString())
            assertEquals(context.getString(R.string.keep_alive_never_restarted), row.findViewById<TextView>(R.id.settings_item_value).text.toString())
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withText(R.string.keep_alive_remove)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(isRoot()).inRoot(isDialog()).perform(pressKey(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(emptySet<String>(), store.packages())
        onView(withId(R.id.setting_keep_alive_add)).check(matches(hasFocus()))
    }

    @Test
    fun addAnApp_opensThePicker() {
        openKeepAlive()
        LauncherUiTestHelper.pressDpadUntil(activityRule.scenario, KeyEvent.KEYCODE_DPAD_DOWN, maxPresses = 3) {
            it.currentFocus?.id == R.id.setting_keep_alive_add
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withId(R.id.retro_title)).inRoot(isDialog()).check(matches(withText(R.string.keep_alive_add_title)))
    }

    @Test
    fun appWithoutAnOpenService_hasNoWayIn() {
        assertNull(BackgroundEntry.find(context, context.packageName))
    }

    private fun openKeepAlive() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        LauncherUiTestHelper.pressDpadUntil(activityRule.scenario, KeyEvent.KEYCODE_DPAD_DOWN, maxPresses = 6) {
            it.currentFocus?.id == R.id.menu_keep_alive
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withId(R.id.setting_keep_alive_gap)).check(matches(hasFocus()))
    }

    private companion object {
        const val REMOVED_APP = "com.example.removed"
    }
}
