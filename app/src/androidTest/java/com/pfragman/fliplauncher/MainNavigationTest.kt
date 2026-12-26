package com.pfragman.fliplauncher

import android.content.Intent
import android.view.KeyEvent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.hamcrest.Matchers.not
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Before
    fun setUp() {
        activityRule.scenario.onActivity { activity ->
            LauncherUiTestHelper.resetNotificationState(activity.applicationContext)
            LauncherUiTestHelper.resetWallpaper(activity.applicationContext)
        }
    }

    @Test
    fun directionalNavigation_fromMain_opensExpectedPages() {
        LauncherUiAssertions.assertMainPageVisible()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT)
        LauncherUiAssertions.assertMainPageVisible()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT)
        LauncherUiAssertions.assertQuickTogglesPageVisible()
        // RIGHT walks along the buttons first (see QuickTogglesUiTest); Back is the way home from any of them.
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_BACK)
        LauncherUiAssertions.assertMainPageVisible()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER) // empty home screen -> favorites grid
        LauncherUiAssertions.assertFavoritesPageVisible()
        // UP at the top row wraps to the bottom row now; Back is the way home.
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_BACK)
        LauncherUiAssertions.assertMainPageVisible()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        LauncherUiAssertions.assertSettingsPageVisible()
        // UP at the first row wraps to the last one and DOWN there wraps back; Back is the way home.
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        onView(withId(R.id.menu_setup)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        onView(withId(R.id.menu_clock)).check(matches(hasFocus()))
        pressBack()
        LauncherUiAssertions.assertMainPageVisible()
    }

    @Test
    fun settings_centerOpensSection_backReturnsToMenuThenHome() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        LauncherUiAssertions.assertSettingsPageVisible()
        onView(withId(R.id.menu_clock)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withId(R.id.setting_clock_enabled)).check(matches(hasFocus()))
        onView(withId(R.id.settings_menu)).check(matches(not(isDisplayed())))

        // DOWN past the last row of a section stays in the section instead of jumping home.
        repeat(10) { LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) }
        LauncherUiAssertions.assertSettingsPageVisible()
        onView(withId(R.id.section_clock)).check(matches(isDisplayed()))

        pressBack()
        onView(withId(R.id.menu_clock)).check(matches(hasFocus()))
        pressBack()
        LauncherUiAssertions.assertMainPageVisible()
    }

    @Test
    fun firstArrowKeyAfterTappingHome_opensAppDrawer() {
        // Clicking the emulator screen is a touch; the next arrow key must still switch pages.
        onView(withId(R.id.main_page_root)).perform(click())
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()
    }

    @Test
    fun settings_chooseFolder_explainsTwoStepsBeforeAndroidPicker() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        onView(withId(R.id.menu_wallpaper)).check(matches(hasFocus()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        onView(withId(R.id.setting_wallpaper_folder)).check(matches(hasFocus()))

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withId(R.id.storage_intro_continue)).inRoot(isDialog()).check(matches(hasFocus()))
        pressBack()
        onView(withId(R.id.setting_wallpaper_folder)).check(matches(isDisplayed()))
    }

    @Test
    fun back_onMainPage_keepsLauncherResumed() {
        LauncherUiAssertions.assertMainPageVisible()
        pressBack()
        LauncherUiAssertions.assertMainPageVisible()
    }

    /** Android sends the Home key as a new intent to the home screen that is already open. */
    @Test
    fun homeKey_leavesTheOpenPageAndItsPopup() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1) // View options
        activityRule.scenario.onActivity { it.startActivity(Intent(it, MainActivity::class.java).addCategory(Intent.CATEGORY_HOME)) }
        LauncherUiTestHelper.waitForCheck { LauncherUiAssertions.assertMainPageVisible() }
    }

    @Test
    fun back_onSubPage_returnsToMain() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_UP)
        LauncherUiAssertions.assertSettingsPageVisible()
        pressBack()
        LauncherUiAssertions.assertMainPageVisible()
    }

    @Test
    fun appDrawer_leftFromRail_staysInDrawerBeforeReturningMain() {
        LauncherUiAssertions.assertMainPageVisible()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT) // list -> alphabet rail
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT) // rail -> list
        LauncherUiAssertions.assertAppDrawerPageVisible()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT) // list edge -> main fallback
        LauncherUiAssertions.assertMainPageVisible()
    }
}
