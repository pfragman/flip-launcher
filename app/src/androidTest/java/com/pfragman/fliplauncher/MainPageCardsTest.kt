package com.pfragman.fliplauncher

import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.os.Process
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasFocus
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pfragman.fliplauncher.notifications.ActiveCallHolder
import com.pfragman.fliplauncher.notifications.NotificationActionInfo
import com.pfragman.fliplauncher.notifications.NotificationActionType
import com.pfragman.fliplauncher.notifications.NotificationBridge
import com.pfragman.fliplauncher.notifications.NotificationSnapshot
import com.pfragman.fliplauncher.notifications.NotificationState
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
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
        onView(withId(R.id.call_title)).check(matches(withText(R.string.main_call_title)))
        onView(withId(R.id.call_app)).check(matches(withText("WhatsApp")))
        onView(withId(R.id.call_name)).check(matches(withText("Alice")))
        onView(withId(R.id.call_detail)).check(matches(withText("Incoming voice call")))
        onView(withId(R.id.call_answer)).check(matches(hasFocus()))
    }

    @Test
    fun runningCall_offersOnlyToEndIt_andLeavesTheFocusAlone() {
        val ringing = callSnapshot(title = "Alice", body = "Ongoing voice call")
        val running = ringing.copy(actions = listOf(NotificationActionInfo("Hang up", NotificationActionType.DECLINE, 0)))
        sendNotificationState(NotificationState(activeCall = running, latestNotification = null))
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.call_title)).check(matches(withText(R.string.call_running_title)))
        }
        onView(withId(R.id.call_answer)).check(matches(withEffectiveVisibility(Visibility.GONE)))
        onView(withId(R.id.call_decline)).check(matches(withText(R.string.call_end)))
        LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiAssertions.assertFavoritesPageVisible()
    }

    @Test
    fun pickUpAndEndKeys_answerAndDeclineTheAppsCall() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pressed = LinkedBlockingQueue<String>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                pressed += intent.action.orEmpty()
            }
        }
        val names = listOf("Answer", "Decline")
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter().apply { names.forEach(::addAction) }, ContextCompat.RECEIVER_EXPORTED
        )
        try {
            val buttons = names.mapIndexed { index, name ->
                val intent = PendingIntent.getBroadcast(context, index, Intent(name).setPackage(context.packageName), PendingIntent.FLAG_IMMUTABLE)
                Notification.Action.Builder(null as Icon?, name, intent).build()
            }
            val notification = Notification.Builder(context, "test").setCategory(Notification.CATEGORY_CALL)
                .setContentTitle("Alice").setActions(*buttons.toTypedArray()).build()
            @Suppress("DEPRECATION")
            val posted = StatusBarNotification("com.whatsapp", "com.whatsapp", 1, null, 0, 0, 0, notification, Process.myUserHandle(), 1L)
            val call = callSnapshot(title = "Alice", body = "Incoming voice call")
            ActiveCallHolder.update(call, posted)
            sendNotificationState(NotificationState(activeCall = call, latestNotification = null))

            LauncherUiTestHelper.pressDpad(KeyEvent.KEYCODE_CALL)
            assertEquals("Answer", pressed.poll(5, TimeUnit.SECONDS))

            // What the end key does on this kind of phone: Android sends home to the home that is already in front.
            activityRule.scenario.onActivity { it.startActivity(Intent(it, MainActivity::class.java).addCategory(Intent.CATEGORY_HOME)) }
            assertEquals("Decline", pressed.poll(5, TimeUnit.SECONDS))
        } finally {
            ActiveCallHolder.clear()
            context.unregisterReceiver(receiver)
        }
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
        onView(withId(R.id.call_decline)).check(matches(hasFocus()))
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
