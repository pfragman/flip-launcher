package com.pfragman.fliplauncher

import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyPress
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.ui.SettingsItemView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeyMappingTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val store = KeyMappingStore(instrumentation.targetContext)
    private val tap5 = KeySlot(KeyEvent.KEYCODE_5, KeyPress.TAP)
    private val hold5 = KeySlot(KeyEvent.KEYCODE_5, KeyPress.HOLD)
    private val tapUp = KeySlot(KeyEvent.KEYCODE_DPAD_UP, KeyPress.TAP)

    @Before
    fun setUp() {
        store.clear()
        activityRule.scenario.onActivity { LauncherUiTestHelper.resetNotificationState(it.applicationContext) }
    }

    @After
    fun tearDown() = store.clear()

    @Test
    fun tapAndHold_openTheirOwnPages() {
        store.set(tap5, KeyAction.Page(LauncherPageId.FAVORITES))
        store.set(hold5, KeyAction.Page(LauncherPageId.APP_DRAWER))

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_5)
        LauncherUiAssertions.assertFavoritesPageVisible()
        pressBack()
        LauncherUiAssertions.assertMainPageVisible()

        hold(KeyEvent.KEYCODE_5)
        LauncherUiAssertions.assertAppDrawerPageVisible()
        pressBack()
    }

    @Test
    fun remappedArrow_replacesItsPage() {
        store.set(KeySlot(KeyEvent.KEYCODE_DPAD_RIGHT, KeyPress.TAP), KeyAction.Page(LauncherPageId.FAVORITES))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertFavoritesPageVisible()
        pressBack()
    }

    @Test
    fun pressAButton_opensThatKeysWindow_andSetsIt() {
        openKeys()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_5)
        onView(withText(R.string.key_tap)).inRoot(isDialog()).check(matches(isDisplayed()))

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // Hold
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        repeat(2) { LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) } // Nothing, App, Launcher page
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER) // the first page: Settings
        assertEquals(KeyAction.Page(LauncherPageId.SETTINGS), store.load().actionFor(hold5))
        assertEquals(KeyAction.Dial("5"), store.load().actionFor(tap5))
        pressBack()
        assertEquals("Dial · Launcher settings", focusedValue())
    }

    @Test
    fun appForAKey_isPickedFromTheAppList_andReturnsToItsLine() {
        openKeys()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_5)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // Hold
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // App
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiAssertions.assertAppDrawerPageVisible()
        onView(withId(R.id.soft_key_left)).check(matches(withText(R.string.soft_key_cancel)))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)

        LauncherUiAssertions.assertSettingsPageVisible()
        assertTrue(store.load().actionFor(hold5) is KeyAction.App)
        LauncherUiTestHelper.waitForCheck { assertEquals("5", focusedTitle()) }
    }

    @Test
    fun theOnlySettingsKey_cannotBeTakenAway() {
        openKeys()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER) // Tap
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // Nothing
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withText(R.string.key_settings_unreachable)).inRoot(isDialog()).check(matches(isDisplayed()))
        assertEquals(KeyAction.Page(LauncherPageId.SETTINGS), store.load().actionFor(tapUp))
        pressBack()
        pressBack()
    }

    @Test
    fun keyThePhoneAnswers_isRememberedAsThePhones() {
        openKeys()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F11)
        assertFalse(store.isPhoneKey(KeyEvent.KEYCODE_F11))

        // The phone's own answer to the key: another app's screen, not asked for by the launcher.
        instrumentation.targetContext.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        LauncherUiTestHelper.waitForCheck { assertTrue(store.isPhoneKey(KeyEvent.KEYCODE_F11)) }
        instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        LauncherUiTestHelper.waitForCheck(timeoutMs = 8000L) {
            onView(withText(R.string.key_phone_settings)).inRoot(isDialog()).check(matches(isDisplayed()))
        }
        pressBack()
    }

    private fun openKeys() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        repeat(3) { LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) }
        onView(withId(R.id.menu_keys)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withId(R.id.setting_key_find)).check(matches(hasFocus()))
    }

    private fun hold(keyCode: Int) {
        val down = SystemClock.uptimeMillis()
        fun send(action: Int, repeat: Int) = instrumentation.sendKeySync(
            KeyEvent(down, SystemClock.uptimeMillis(), action, keyCode, repeat, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD)
        )
        send(KeyEvent.ACTION_DOWN, 0)
        send(KeyEvent.ACTION_DOWN, 1)
        send(KeyEvent.ACTION_DOWN, 2)
        send(KeyEvent.ACTION_UP, 0)
        instrumentation.waitForIdleSync()
    }

    private fun focusedRow(): SettingsItemView? {
        var row: SettingsItemView? = null
        activityRule.scenario.onActivity { row = it.currentFocus as? SettingsItemView }
        return row
    }

    private fun focusedTitle(): String = focusedRow()?.title.toString()

    private fun focusedValue(): String =
        focusedRow()?.findViewById<android.widget.TextView>(R.id.settings_item_value)?.text.toString()
}
