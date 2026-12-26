package com.pfragman.fliplauncher

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.RootMatchers.withDecorView
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.KeyAction
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.KeyPress
import com.pfragman.fliplauncher.keys.KeySlot
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.ui.SettingsItemView
import com.pfragman.fliplauncher.ui.ModifierKeyMap
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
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
        SettingsRepository(instrumentation.targetContext).setModifierKeyMap(ModifierKeyMap())
        activityRule.scenario.onActivity { LauncherUiTestHelper.resetNotificationState(it.applicationContext) }
    }

    @After
    fun tearDown() {
        store.clear()
        SettingsRepository(instrumentation.targetContext).setModifierKeyMap(ModifierKeyMap())
    }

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

    /** The dialer must not get the release: one that types on release would add the digit again. */
    @Test
    fun digit_opensTheDialerOnlyOnceTheKeyIsUp() {
        val dial = IntentFilter(Intent.ACTION_DIAL).apply { addDataScheme("tel") }
        val monitor = instrumentation.addMonitor(dial, Instrumentation.ActivityResult(Activity.RESULT_OK, null), true)
        try {
            instrumentation.sendKeySync(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_5))
            instrumentation.waitForIdleSync()
            assertEquals(0, monitor.hits)
            instrumentation.sendKeySync(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_5))
            instrumentation.waitForIdleSync()
            assertEquals(1, monitor.hits)
        } finally {
            instrumentation.removeMonitor(monitor)
        }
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
        onView(withId(R.id.modifier_key_left)).check(matches(withText(R.string.modifier_key_cancel)))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)

        LauncherUiTestHelper.waitForCheck { dialogShows("5") }
        assertTrue(store.load().actionFor(hold5) is KeyAction.App)
        pressBack()
        LauncherUiAssertions.assertSettingsPageVisible()
        LauncherUiTestHelper.waitForCheck { assertEquals("5", focusedTitle()) }
    }

    @Test
    fun back_goesOneStepAtATime_alsoFromTheAppList() {
        openKeys()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_5)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // Hold
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // App
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiAssertions.assertAppDrawerPageVisible()

        pressBack()
        LauncherUiTestHelper.waitForCheck { dialogShows("Hold 5") }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // from App, where it was left, to Launcher page
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        dialogShows(text(R.string.key_choose_page))
        pressBack()
        dialogShows("Hold 5")
        pressBack()
        dialogShows("5")
        pressBack()
        LauncherUiAssertions.assertSettingsPageVisible()
        assertEquals("5", focusedTitle())
        assertEquals(null, store.load().actionFor(hold5))
    }

    @Test
    fun leftKey_renamesAButton_fromTheListAndByTyping() {
        store.setPhoneKey(KeyEvent.KEYCODE_F4, false)
        openKeys()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F4)
        pressBack()
        assertEquals("Button F4", focusedTitle())
        onView(withId(R.id.modifier_key_left)).check(matches(withText(R.string.modifier_key_rename)))

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        repeat(2) { LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) } // Type, Default, Mail
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("Mail", focusedTitle())

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER) // Type a name
        onView(withId(R.id.text_entry_field)).inRoot(isDialog()).perform(replaceText("Torch"))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.waitForCheck { assertEquals("Torch", focusedTitle()) }
    }

    @Test
    fun setup_checksTheButtonsOneByOne() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP) // wraps to Setup, the last line
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        repeat(2) { LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) }
        onView(withId(R.id.setting_setup_buttons)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)

        promptShows(R.string.check_select)
        pressRaw(KeyEvent.KEYCODE_DPAD_CENTER)
        promptShows(R.string.check_left)
        pressRaw(KeyEvent.KEYCODE_5) // refused: digits dial
        promptShows(R.string.check_refused)
        pressRaw(KeyEvent.KEYCODE_F3)
        promptShows(R.string.check_right)
        pressRaw(KeyEvent.KEYCODE_F2)
        activityRule.scenario.onActivity { assertEquals(KeyEvent.KEYCODE_F3, SettingsRepository(it).getModifierKeyMap().left) }

        pressRaw(KeyEvent.KEYCODE_F4)
        LauncherUiTestHelper.waitForCheck { dialogShows("Rename Button F4") }
        pressBack() // keeps the name; the next question comes
        assertTrue(store.isSeen(KeyEvent.KEYCODE_F4))
        pressRaw(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.waitForCheck { dialogShows(text(R.string.check_done)) }
        pressBack()
        assertTrue(store.isCheckDone())
        LauncherUiTestHelper.waitForCheck { assertEquals(text(R.string.settings_setup_done), focusedValue()) }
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

    private fun dialogShows(text: String) {
        onView(withText(text)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    /** The prompt takes no focus, so Espresso can only find it as the window that is not the launcher's. */
    private fun promptShows(textRes: Int) {
        LauncherUiTestHelper.waitForCheck {
            onView(withText(containsString(text(textRes).substringBefore("\n"))))
                .inRoot(withDecorView(not(launcherWindow()))).check(matches(isDisplayed()))
        }
    }

    private fun launcherWindow(): android.view.View {
        var decor: android.view.View? = null
        activityRule.scenario.onActivity { decor = it.window.decorView }
        return decor!!
    }

    private fun pressRaw(keyCode: Int) {
        instrumentation.sendKeyDownUpSync(keyCode)
        instrumentation.waitForIdleSync()
    }

    private fun text(res: Int): String = instrumentation.targetContext.getString(res)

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
