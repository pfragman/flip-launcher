package com.pfragman.fliplauncher

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText

object LauncherUiAssertions {

    fun assertMainPageVisible() {
        onView(withId(R.id.main_page_root)).check(matches(isDisplayed()))
    }

    fun assertAppDrawerPageVisible() {
        onView(withId(R.id.app_drawer_root)).check(matches(isDisplayed()))
    }

    fun assertQuickTogglesPageVisible() {
        onView(withId(R.id.quick_tiles)).check(matches(isDisplayed()))
    }

    fun assertFavoritesPageVisible() {
        onView(withId(R.id.favorites_grid)).check(matches(isDisplayed()))
    }

    fun assertSettingsPageVisible() {
        onView(withId(R.id.page_title)).check(matches(withText(R.string.page_settings)))
        onView(withId(R.id.page_title)).check(matches(isDisplayed()))
    }
}
