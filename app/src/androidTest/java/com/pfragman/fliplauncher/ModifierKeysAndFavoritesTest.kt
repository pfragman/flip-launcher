package com.pfragman.fliplauncher

import android.view.KeyEvent
import android.widget.GridLayout
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pfragman.fliplauncher.data.FavoritesOptions
import com.pfragman.fliplauncher.data.FavoritesRepository
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.ModifierKeyMap
import com.pfragman.fliplauncher.ui.AppDrawerAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModifierKeysAndFavoritesTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Before
    fun setUp() {
        activityRule.scenario.onActivity { activity ->
            LauncherUiTestHelper.resetNotificationState(activity.applicationContext)
            SettingsRepository(activity).setFavoritesOptions(FavoritesOptions())
            SettingsRepository(activity).setModifierKeyMap(ModifierKeyMap())
            clearFavorites(activity)
        }
    }

    @After
    fun tearDown() {
        activityRule.scenario.onActivity {
            clearFavorites(it)
            SettingsRepository(it).setModifierKeyMap(ModifierKeyMap())
            SettingsRepository(it).setFavoritesOptions(FavoritesOptions())
        }
    }

    @Test
    fun modifierKeyBar_hiddenOnHome_andLeftModifierKeyOpensPageSettings() {
        onView(withId(R.id.modifier_key_bar)).check(matches(withEffectiveVisibility(Visibility.GONE)))

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        onView(withId(R.id.modifier_key_bar)).check(matches(isDisplayed()))
        onView(withId(R.id.modifier_key_left)).check(matches(withText(R.string.modifier_key_view)))

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        onView(withText(R.string.page_settings_app_list)).inRoot(isDialog()).check(matches(isDisplayed()))
        activityRule.scenario.onActivity { activity ->
            val bar = activity.findViewById<com.pfragman.fliplauncher.ui.ModifierKeyBar>(R.id.modifier_key_bar)
            assertEquals(activity.getString(R.string.modifier_key_close), bar.leftText().toString())
        }
        pressBack()
        LauncherUiAssertions.assertAppDrawerPageVisible()
    }

    @Test
    fun favoritesPageSettings_changeTheGridSize() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(12, gridChildCount())
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        onView(withText(R.string.page_settings_favorites)).inRoot(isDialog()).check(matches(isDisplayed()))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER) // columns 3 -> 4
        LauncherUiTestHelper.waitForCheck { assertEquals(16, gridChildCount()) }
        pressBack()
        LauncherUiAssertions.assertFavoritesPageVisible()
    }

    @Test
    fun remappedLeftModifierKey_replacesTheDefault() {
        activityRule.scenario.onActivity { SettingsRepository(it).setModifierKeyMap(ModifierKeyMap(left = KeyEvent.KEYCODE_F5)) }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1)
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F5)
        onView(withText(R.string.page_settings_app_list)).inRoot(isDialog()).check(matches(isDisplayed()))
        pressBack()
    }

    @Test
    fun favorites_isA3x4GridTheDpadCanWalk() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiAssertions.assertFavoritesPageVisible()
        assertEquals(12, gridChildCount())
        LauncherUiTestHelper.waitForCheck { assertEquals(0, focusedCell()) }

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(1, focusedCell())
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(4, focusedCell())
        onView(withId(R.id.modifier_key_right)).check(matches(withText(R.string.modifier_key_edit)))
    }

    @Test
    fun emptyCell_rightModifierKeyPicksAnAppIntoThatCell() {
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.waitForCheck { assertEquals(0, focusedCell()) }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(3, focusedCell())

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiAssertions.assertAppDrawerPageVisible()
        onView(withId(R.id.modifier_key_left)).check(matches(withText(R.string.modifier_key_cancel)))

        var firstApp = ""
        activityRule.scenario.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.app_list)
            firstApp = (list.adapter as AppDrawerAdapter).currentList.first().componentKey
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)

        LauncherUiAssertions.assertFavoritesPageVisible()
        activityRule.scenario.onActivity { activity ->
            assertEquals(firstApp, FavoritesRepository(activity).getSlots().getOrNull(3))
        }
        LauncherUiTestHelper.waitForCheck { assertEquals(3, focusedCell()) }
        onView(withId(R.id.modifier_key_right)).check(matches(withText(R.string.modifier_key_edit)))
    }

    @Test
    fun editMode_leftMovesAnAppAndSwapsItWithTheTargetCell() {
        var first = ""
        var second = ""
        activityRule.scenario.onActivity {
            val apps = com.pfragman.fliplauncher.data.AppRepository().getLaunchableApps(it)
            first = apps[0].componentKey
            second = apps[1].componentKey
            FavoritesRepository(it).setSlot(0, first)
            FavoritesRepository(it).setSlot(1, second)
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.waitForCheck { assertEquals(0, focusedCell()) }

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F2) // Edit
        onView(withId(R.id.modifier_key_right)).check(matches(withText(R.string.modifier_key_done)))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1) // Move
        onView(withId(R.id.modifier_key_left)).check(matches(withText(R.string.modifier_key_place)))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1) // Place on cell 1

        activityRule.scenario.onActivity {
            assertEquals(listOf(second, first), FavoritesRepository(it).getSlots())
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F2) // Done
        onView(withId(R.id.modifier_key_right)).check(matches(withText(R.string.modifier_key_edit)))
    }

    @Test
    fun smallerGrid_removesFavoritesThatNoLongerFit_whenTheViewPopupCloses() {
        activityRule.scenario.onActivity {
            FavoritesRepository(it).setSlot(0, "com.example.keep")
            FavoritesRepository(it).setSlot(11, "com.example.cut")
        }
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_F1) // View
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_DOWN) // Rows
        repeat(3) { LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER) } // 4 -> 5 -> 6 -> 2
        activityRule.scenario.onActivity {
            assertEquals(12, FavoritesRepository(it).getSlots().size) // nothing removed while cycling
        }
        pressBack()

        activityRule.scenario.onActivity {
            assertEquals(listOf("com.example.keep"), FavoritesRepository(it).getSlots())
        }
    }

    private fun clearFavorites(activity: MainActivity) {
        val repository = FavoritesRepository(activity)
        repository.getSlots().indices.forEach { repository.setSlot(it, null) }
    }

    private fun gridChildCount(): Int {
        var count = 0
        activityRule.scenario.onActivity { count = it.findViewById<GridLayout>(R.id.favorites_grid).childCount }
        return count
    }

    private fun focusedCell(): Int {
        var index = -1
        activityRule.scenario.onActivity { activity ->
            val grid = activity.findViewById<GridLayout>(R.id.favorites_grid)
            activity.currentFocus?.let { index = grid.indexOfChild(it) }
        }
        return index
    }
}
