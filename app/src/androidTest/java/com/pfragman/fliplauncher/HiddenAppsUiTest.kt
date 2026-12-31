package com.pfragman.fliplauncher

import android.view.KeyEvent
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.HiddenAppsStore
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.ui.AppDrawerAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HiddenAppsUiTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = HiddenAppsStore(context)
    private lateinit var first: LaunchableApp
    private lateinit var second: LaunchableApp

    @Before
    fun setUp() {
        store.clear()
        val apps = AppRepository().getLaunchableApps(context)
        first = apps[0]
        second = apps[1]
    }

    @After
    fun tearDown() = store.clear()

    @Test
    fun hide_takesTheAppOutOfTheList_andItsNeighbourGetsTheFocus() {
        openAppList()
        LauncherUiTestHelper.waitForCheck { assertEquals(first, focusedApp()) }

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F2)
        onView(withText(R.string.app_menu_hide)).inRoot(isDialog()).check(matches(isDisplayed()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // Change icon -> App info
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // App info -> Hide
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)

        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.waitForCheck {
            assertFalse(first in shownApps())
            assertEquals(second, focusedApp())
        }
        assertEquals(setOf(first.componentKey), store.keys())
    }

    @Test
    fun hiddenApp_staysOutOfTheListOnTheNextVisit() {
        store.hide(first.componentKey)
        openAppList()
        LauncherUiTestHelper.waitForCheck { assertEquals(second, focusedApp()) }
        assertFalse(first in shownApps())
    }

    @Test
    fun viewOptions_listTheHiddenApps_andCenterBringsOneBack() {
        store.hide(first.componentKey)
        openAppList()

        openHiddenApps()
        onView(withText(first.label)).inRoot(isDialog()).check(matches(isDisplayed()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)

        // Nothing is left to show, so the window closes by itself and View options are in front again.
        onView(withText(R.string.page_setting_show_icons)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(R.string.hidden_apps_none)).inRoot(isDialog()).check(matches(isDisplayed()))
        pressBack()
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.waitForCheck { assertTrue(first in shownApps()) }
        assertTrue(store.keys().isEmpty())
    }

    @Test
    fun back_inHiddenApps_goesOneStepBack_andChangesNothing() {
        store.hide(first.componentKey)
        openAppList()

        openHiddenApps()
        pressBack()
        onView(withText(R.string.page_settings_app_list)).inRoot(isDialog()).check(matches(isDisplayed()))
        pressBack()
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.waitForCheck { assertEquals(second, focusedApp()) }
        assertFalse(first in shownApps())
    }

    private fun openAppList() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()
    }

    /** Left modifier key, then the row below Show icons. */
    private fun openHiddenApps() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        onView(withText(R.string.hidden_apps_title)).inRoot(isDialog()).check(matches(isDisplayed()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        onView(withText(R.string.hidden_apps_message)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    private fun shownApps(): List<LaunchableApp> {
        var apps = emptyList<LaunchableApp>()
        activityRule.scenario.onActivity { apps = (appList(it).adapter as AppDrawerAdapter).currentList }
        return apps
    }

    private fun focusedApp(): LaunchableApp? {
        var app: LaunchableApp? = null
        activityRule.scenario.onActivity { activity ->
            val list = appList(activity)
            val position = activity.currentFocus?.let(list::getChildAdapterPosition) ?: RecyclerView.NO_POSITION
            app = (list.adapter as AppDrawerAdapter).currentList.getOrNull(position)
        }
        return app
    }

    private fun appList(activity: MainActivity): RecyclerView = activity.findViewById(R.id.app_list)
}
