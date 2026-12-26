package com.pfragman.fliplauncher

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pfragman.fliplauncher.ui.AlphabetRailAdapter
import com.pfragman.fliplauncher.ui.AlphabetSections
import com.pfragman.fliplauncher.ui.AppDrawerAdapter
import com.pfragman.fliplauncher.ui.AppSection
import com.pfragman.fliplauncher.ui.KeypadJump
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDrawerListTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Before
    fun setUp() {
        activityRule.scenario.onActivity { activity ->
            LauncherUiTestHelper.resetNotificationState(activity.applicationContext)
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()
    }

    @Test
    fun railNavigation_staysOnPage_andLeftComesBackToList() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT) // list -> rail
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // next letter, filters
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        LauncherUiAssertions.assertAppDrawerPageVisible()

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT) // rail -> list
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT) // list -> home
        LauncherUiAssertions.assertMainPageVisible()
    }

    @Test
    fun rail_listsOnlyLettersThatHaveApps() {
        activityRule.scenario.onActivity { activity ->
            val labels = appAdapter(activity).currentList.map { it.label }
            val rail = railAdapter(activity).currentList
            val railLetters = rail.filterIsInstance<AppSection.Letter>().map { it.value }.toSet()
            assertEquals(labels.mapNotNull(AlphabetSections::letterOf).toSet(), railLetters)
            assertEquals(AppSection.All, rail.first())
        }
    }

    @Test
    fun pointerHoverOnLetter_filtersList() {
        var letter = 'A'
        activityRule.scenario.onActivity { activity ->
            letter = appAdapter(activity).currentList.mapNotNull { AlphabetSections.letterOf(it.label) }.first()
        }
        onView(allOf(withId(R.id.alphabet_entry), withText(letter.toString()))).perform(hoverEnter())

        LauncherUiTestHelper.waitForCheck {
            activityRule.scenario.onActivity { activity ->
                val shown = appAdapter(activity).currentList
                assertTrue(shown.isNotEmpty())
                assertTrue(shown.all { AlphabetSections.letterOf(it.label) == letter })
            }
        }
    }

    @Test
    fun numberKey_jumpsToNextAppWithThoseLetters() {
        var labels = emptyList<String>()
        activityRule.scenario.onActivity { labels = appAdapter(it).currentList.map { app -> app.label } }
        val target = labels.indices.drop(1).firstOrNull { keyFor(labels[it]) != null } ?: return
        val key = keyFor(labels[target])!!
        val expected = KeypadJump.nextMatch(labels, 0, KeypadJump.lettersForKey(key)!!)

        LauncherUiTestHelper.pressDpad(key)
        LauncherUiTestHelper.waitForCheck { assertEquals(expected, focusedAppPosition()) }
    }

    @Test
    fun reopeningTheList_reusesItsRows_andTheyStillWork() {
        val firstVisit = shownRows()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT)
        LauncherUiAssertions.assertMainPageVisible()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()

        LauncherUiTestHelper.waitForCheck { assertEquals(0, focusedAppPosition()) }
        val secondVisit = shownRows()
        assertEquals(firstVisit.map { it.second }, secondVisit.map { it.second })
        assertEquals(firstVisit.map { it.first }.toSet(), secondVisit.map { it.first }.toSet())

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT) // list -> rail
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT) // rail -> list
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.waitForCheck { assertEquals(0, focusedAppPosition()) }
    }

    /** Each row view on screen, top to bottom, with the app name it shows. */
    @Test
    fun rightModifierKey_offersTheAppsInfoAndIcon() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F2)
        onView(withText(R.string.app_menu_icon)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(R.string.app_menu_info)).inRoot(isDialog()).check(matches(isDisplayed()))
        pressBack()
        LauncherUiAssertions.assertAppDrawerPageVisible()
    }

    private fun shownRows(): List<Pair<View, String>> {
        var rows = emptyList<Pair<View, String>>()
        activityRule.scenario.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.app_list)
            rows = (0 until list.childCount).map(list::getChildAt)
                .map { it to it.findViewById<TextView>(R.id.app_name).text.toString() }
        }
        assertTrue(rows.isNotEmpty())
        return rows
    }

    private fun keyFor(label: String): Int? {
        return (KeyEvent.KEYCODE_2..KeyEvent.KEYCODE_9).firstOrNull { key ->
            label.firstOrNull()?.uppercaseChar()?.let { it in KeypadJump.lettersForKey(key)!! } == true
        }
    }

    private fun focusedAppPosition(): Int {
        var position = RecyclerView.NO_POSITION
        activityRule.scenario.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.app_list)
            activity.currentFocus?.let { position = list.getChildAdapterPosition(it) }
        }
        return position
    }

    private fun appAdapter(activity: MainActivity): AppDrawerAdapter {
        return activity.findViewById<RecyclerView>(R.id.app_list).adapter as AppDrawerAdapter
    }

    private fun railAdapter(activity: MainActivity): AlphabetRailAdapter {
        return activity.findViewById<RecyclerView>(R.id.alphabet_rail).adapter as AlphabetRailAdapter
    }

    /** What the phone's cursor mode or a mouse sends when the pointer moves onto a view. */
    private fun hoverEnter(): ViewAction = object : ViewAction {
        override fun getConstraints(): Matcher<View> = isDisplayed()

        override fun getDescription(): String = "pointer hover enter"

        override fun perform(uiController: UiController, view: View) {
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(now, now, MotionEvent.ACTION_HOVER_ENTER, view.width / 2f, view.height / 2f, 0)
            event.source = InputDevice.SOURCE_MOUSE
            view.dispatchGenericMotionEvent(event)
            event.recycle()
            uiController.loopMainThreadForAtLeast(300)
        }
    }
}
