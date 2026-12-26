package com.pfragman.fliplauncher

import android.view.KeyEvent
import android.widget.TextView
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.FavoritesRepository
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.keys.ModifierKeyMap
import com.pfragman.fliplauncher.setup.SetupStage
import com.pfragman.fliplauncher.setup.SetupStore
import com.pfragman.fliplauncher.ui.ModifierKeyBar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupWizardTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings = SettingsRepository(context)
    private val setup = SetupStore(context)
    private lateinit var favorites: List<String?>

    @Before
    fun setUp() {
        favorites = FavoritesRepository(context).getSlots()
        favorites.indices.forEach { FavoritesRepository(context).setSlot(it, null) }
        KeyMappingStore(context).clear()
        settings.setModifierKeyMap(ModifierKeyMap())
        activityRule.scenario.onActivity {
            it.finishSetup() // The test before may have left its setup open.
            it.startSetup()
        }
    }

    @After
    fun tearDown() {
        setup.finish()
        KeyMappingStore(context).clear()
        settings.setModifierKeyMap(ModifierKeyMap())
        favorites.forEachIndexed { slot, app -> FavoritesRepository(context).setSlot(slot, app) }
    }

    @Test
    fun wholeSetup_fromTheFirstKeyToHome() {
        shows(R.id.setup_message, R.string.setup_welcome)
        press(KeyEvent.KEYCODE_DPAD_UP)
        shows(R.id.setup_note, R.string.setup_wrong_1)
        press(KeyEvent.KEYCODE_BACK)
        shows(R.id.setup_note, R.string.setup_wrong_2)
        assertEquals("Misclicks: 2", shown(R.id.setup_counter))
        press(KeyEvent.KEYCODE_DPAD_CENTER)

        shows(R.id.setup_message, R.string.setup_left)
        assertEquals(text(R.string.setup_this_one) to "", labels())
        press(KeyEvent.KEYCODE_5)
        shows(R.id.setup_note, R.string.key_taken)
        press(KeyEvent.KEYCODE_F3)
        assertEquals(KeyEvent.KEYCODE_F3, settings.getModifierKeyMap().left)
        shows(R.id.setup_message, R.string.setup_right)
        press(KeyEvent.KEYCODE_F3)
        shows(R.id.setup_note, R.string.setup_key_other_side)
        press(KeyEvent.KEYCODE_F2)

        shows(R.id.setup_map_hint, R.string.setup_look)
        visitEveryPage()
        shows(R.id.setup_map_hint, R.string.setup_look_all)
        assertEquals(text(R.string.modifier_key_next), labels().second)

        press(KeyEvent.KEYCODE_F2)
        shows(R.id.setup_message, R.string.setup_allow)
        press(KeyEvent.KEYCODE_F2)
        LauncherUiTestHelper.waitForCheck { assertTrue(shown(R.id.setup_message).startsWith(text(R.string.setup_about))) }
        press(KeyEvent.KEYCODE_F2)
        shows(R.id.setup_map_hint, R.string.setup_ready)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiAssertions.assertMainPageVisible()
        assertNull(setup.stage())
    }

    private fun visitEveryPage() {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("Down opens Contacts.", shown(R.id.setup_map_hint))
        press(KeyEvent.KEYCODE_7)
        shows(R.id.setup_map_hint, R.string.setup_digits)

        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        shows(R.id.tour_tip, R.string.tour_apps)
        press(KeyEvent.KEYCODE_6)
        shows(R.id.tour_tip, R.string.tour_apps_done)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // opens no app
        shows(R.id.tour_tip, R.string.tour_not_now)
        pressBack()
        shows(R.id.setup_map_hint, R.string.setup_look_more)

        press(KeyEvent.KEYCODE_DPAD_CENTER)
        shows(R.id.tour_tip, R.string.tour_favorites)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        shows(R.id.tour_tip, R.string.tour_pick)
        LauncherUiTestHelper.waitForCheck {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue(FavoritesRepository(context).getSlots().any { it != null })
        }
        shows(R.id.tour_tip, R.string.tour_favorites_done)
        press(KeyEvent.KEYCODE_1) // nor does its number
        shows(R.id.tour_tip, R.string.tour_not_now)
        pressBack()

        press(KeyEvent.KEYCODE_DPAD_LEFT)
        shows(R.id.tour_tip, R.string.tour_quick)
        pressBack()

        press(KeyEvent.KEYCODE_DPAD_UP)
        shows(R.id.tour_tip, R.string.tour_settings)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        shows(R.id.tour_tip, R.string.tour_not_now)
        pressBack() // still the menu, so this is the map again
    }

    @Test
    fun back_goesOneScreenBack_andKeepsTheKeys() {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_F3)
        press(KeyEvent.KEYCODE_BACK)
        shows(R.id.setup_message, R.string.setup_left)
        press(KeyEvent.KEYCODE_BACK)
        shows(R.id.setup_message, R.string.setup_welcome)
        press(KeyEvent.KEYCODE_BACK)
        shows(R.id.setup_message, R.string.setup_welcome)
        assertEquals(KeyEvent.KEYCODE_F3, settings.getModifierKeyMap().left)
    }

    @Test
    fun setup_goesOnFromTheSameScreen() {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_F1)
        press(KeyEvent.KEYCODE_F2)
        press(KeyEvent.KEYCODE_F2)
        shows(R.id.setup_message, R.string.setup_allow)
        activityRule.scenario.recreate()
        shows(R.id.setup_message, R.string.setup_allow)
        assertEquals(SetupStage.ALLOW, setup.stage())
        assertTrue(settings.getModifierKeyMap().isDefault)
    }

    @Test
    fun wrongKey69Times_goesOnByItself_andCenterIsRememberedForIt() {
        repeat(68) { press(KeyEvent.KEYCODE_DPAD_UP) }
        shows(R.id.setup_note, R.string.setup_wrong_dots)
        press(KeyEvent.KEYCODE_DPAD_UP)
        shows(R.id.setup_note, R.string.setup_wrong_nice)
        shows(R.id.setup_message, R.string.setup_welcome)
        LauncherUiTestHelper.waitForCheck(timeoutMs = 5_000L) { assertEquals(text(R.string.setup_left), shown(R.id.setup_message)) }
        assertEquals("", shown(R.id.setup_note))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        shows(R.id.setup_note, R.string.setup_center_again)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // the way on for a phone without a free key
        shows(R.id.setup_message, R.string.setup_right)
    }

    @Test
    fun centerForTheRightKey_meansWaiting_andNoKeyHelps() {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        shows(R.id.setup_note, R.string.key_taken) // no dots seen, so the plain answer
        press(KeyEvent.KEYCODE_F1)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        LauncherUiTestHelper.waitForCheck { assertTrue(shown(R.id.setup_counter).endsWith("seconds left")) }
        assertEquals("" to "", labels())
        assertTrue(shown(R.id.setup_note).let { it.isNotEmpty() && "127.0.0.1" !in it })

        setup.setWaitUntil(System.currentTimeMillis() + 5_000L) // not the whole minute in a test
        activityRule.scenario.recreate() // as when the phone is closed and opened
        LauncherUiTestHelper.waitForCheck { assertTrue(shown(R.id.setup_counter).endsWith("seconds left")) }
        listOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_F2, KeyEvent.KEYCODE_DPAD_CENTER).forEach(::press)
        assertEquals(SetupStage.RIGHT_KEY, setup.stage())
        LauncherUiTestHelper.waitForCheck(timeoutMs = 7_000L) { assertEquals(text(R.string.setup_look), shown(R.id.setup_map_hint)) }
        assertNull(setup.waitUntilMs())
    }

    private fun press(keyCode: Int) {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(keyCode)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun shows(@IdRes view: Int, @StringRes text: Int) {
        LauncherUiTestHelper.waitForCheck { assertEquals(text(text), shown(view)) }
    }

    /** Read from the page itself, which a small window may cover; empty when it is not there. */
    private fun shown(@IdRes view: Int): String {
        var text = ""
        activityRule.scenario.onActivity {
            text = it.findViewById<TextView>(view)?.takeIf(TextView::isShown)?.text?.toString().orEmpty()
        }
        return text
    }

    private fun labels(): Pair<String, String> {
        var labels = "" to ""
        activityRule.scenario.onActivity {
            val bar = it.findViewById<ModifierKeyBar>(R.id.modifier_key_bar)
            labels = bar.leftText().toString() to bar.rightText().toString()
        }
        return labels
    }

    private fun text(@StringRes id: Int): String = context.getText(id).toString()
}
