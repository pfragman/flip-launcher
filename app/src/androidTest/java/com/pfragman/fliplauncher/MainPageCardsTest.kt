package com.pfragman.fliplauncher

import android.view.KeyEvent
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pfragman.fliplauncher.notifications.NotificationActionInfo
import com.pfragman.fliplauncher.notifications.NotificationActionType
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationSnapshot
import com.pfragman.fliplauncher.notifications.NotificationState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainPageCardsTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Before
    fun setUp() {
        activityRule.scenario.onActivity { activity ->
            LauncherUiTestHelper.resetNotificationState(activity.applicationContext)
        }
    }

    @Test
    fun mainPage_hidesEmptyCardsByDefault() {
        LauncherUiAssertions.assertMainPageVisible()
        onView(withId(R.id.call_card)).check(matches(withEffectiveVisibility(Visibility.GONE)))
        onView(withId(R.id.media_card)).check(matches(withEffectiveVisibility(Visibility.GONE)))
    }

    @Test
    fun mainPage_showsCallCardWhenBridgeSendsActiveCall() {
        LauncherUiAssertions.assertMainPageVisible()
        sendNotificationState(
            NotificationState(
                activeCall = callSnapshot(title = "Alice", body = "Incoming voice call"),
                latestNotification = null
            )
        )

        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.call_card)).check(matches(isDisplayed()))
        }
        onView(withText("WhatsApp - Alice: Incoming voice call")).check(matches(isDisplayed()))
    }

    @Test
    fun mainPage_hidesCallCardWhenBridgeClearsCall() {
        LauncherUiAssertions.assertMainPageVisible()
        sendNotificationState(
            NotificationState(
                activeCall = callSnapshot(title = "Alice", body = "Incoming voice call"),
                latestNotification = null
            )
        )
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.call_card)).check(matches(isDisplayed()))
        }

        sendNotificationState(NotificationState(activeCall = null, latestNotification = null))
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.call_card)).check(matches(withEffectiveVisibility(Visibility.GONE)))
        }
    }

    @Test
    fun mainPage_navigationStillWorksWhileCallCardVisible() {
        sendNotificationState(
            NotificationState(
                activeCall = callSnapshot(title = "Alice", body = "Incoming voice call"),
                latestNotification = null
            )
        )
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.call_card)).check(matches(isDisplayed()))
        }

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_RIGHT)
        LauncherUiAssertions.assertAppDrawerPageVisible()
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_LEFT)
        LauncherUiAssertions.assertMainPageVisible()
        onView(withId(R.id.call_card)).check(matches(isDisplayed()))
    }

    /** Notifications live on the quick settings page now; home stays a clock, so center still means favorites. */
    @Test
    fun mainPage_showsNoNotifications_andCenterStillOpensFavorites() {
        LauncherUiAssertions.assertMainPageVisible()
        sendNotificationState(
            NotificationState(
                activeCall = null,
                latestNotification = messageSnapshot(title = "Bob", body = "Hello")
            )
        )
        LauncherUiTestHelper.waitForCheck {
            onView(withText("Bob: Hello")).check(doesNotExist())
        }

        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiAssertions.assertFavoritesPageVisible()
    }

    private fun sendNotificationState(state: NotificationState) {
        activityRule.scenario.onActivity { NotificationBridge.sendStateUpdate(state) }
    }

    private fun callSnapshot(title: String, body: String): NotificationSnapshot {
        return NotificationSnapshot(
            packageName = "com.whatsapp",
            title = title,
            body = body,
            category = "call",
            isOngoing = true,
            postTime = 1L,
            isCall = true,
            actions = listOf(
                NotificationActionInfo("Answer", NotificationActionType.ANSWER, 0),
                NotificationActionInfo("Decline", NotificationActionType.DECLINE, 1)
            ),
            notificationKey = "com.whatsapp:1:"
        )
    }

    private fun messageSnapshot(title: String, body: String): NotificationSnapshot {
        return NotificationSnapshot(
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
    }
}
