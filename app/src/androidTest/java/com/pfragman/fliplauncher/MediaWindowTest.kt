package com.pfragman.fliplauncher

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.ParcelFileDescriptor
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.service.FlipNotificationListenerService
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Home hears from a player by itself: nothing here asks it to look again. */
@RunWith(AndroidJUnit4::class)
class MediaWindowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val listener = "${context.packageName}/${FlipNotificationListenerService::class.java.name}"
    private var session: MediaSession? = null

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Before
    fun allowAccess() {
        shell("cmd notification allow_listener $listener")
        // Home asks for the players when it comes to the front, so it has to come back with the access.
        activityRule.scenario.recreate()
    }

    @After
    fun removeAccess() {
        instrumentation.runOnMainSync { session?.release() }
        shell("cmd notification disallow_listener $listener")
    }

    @Test
    fun window_followsThePlayer() {
        onView(withId(R.id.media_card)).check(matches(withEffectiveVisibility(Visibility.GONE)))

        instrumentation.runOnMainSync {
            session = MediaSession(context, "test").apply { isActive = true }
            show("First song", PlaybackState.STATE_PLAYING)
        }
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.media_card)).check(matches(isDisplayed()))
            onView(withId(R.id.media_title)).check(matches(withText("First song")))
        }

        // Paused, nothing is counted any more, so only the player's own message can bring the next title.
        instrumentation.runOnMainSync { show("First song", PlaybackState.STATE_PAUSED) }
        Thread.sleep(COVER_WAIT_MS)
        instrumentation.runOnMainSync { show("Second song", PlaybackState.STATE_PAUSED) }
        LauncherUiTestHelper.waitForCheck { onView(withId(R.id.media_title)).check(matches(withText("Second song"))) }

        instrumentation.runOnMainSync { session?.isActive = false }
        LauncherUiTestHelper.waitForCheck {
            onView(withId(R.id.media_card)).check(matches(withEffectiveVisibility(Visibility.GONE)))
        }
    }

    private fun show(title: String, state: Int) {
        session?.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).build())
        session?.setPlaybackState(PlaybackState.Builder().setState(state, 0L, 1f).build())
    }

    private fun shell(command: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }

    private companion object {
        /** Longer than home keeps looking for a cover that comes late. */
        const val COVER_WAIT_MS = 7000L
    }
}
