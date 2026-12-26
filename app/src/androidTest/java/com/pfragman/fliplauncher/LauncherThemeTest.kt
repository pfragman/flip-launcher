package com.pfragman.fliplauncher

import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.theme.LauncherTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherThemeTest {

    @Test
    fun everyTheme_fillsEverySlot() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        LauncherTheme.entries.forEach { theme ->
            val themed = ContextThemeWrapper(context, R.style.Theme_Fliplauncher).apply { getTheme().applyStyle(theme.slots, true) }
            val empty = R.styleable.ThemeSlots
                .filterNot { themed.theme.resolveAttribute(it, TypedValue(), true) }
                .map(context.resources::getResourceEntryName)
            assertTrue("$theme leaves $empty empty", empty.isEmpty())
        }
    }
}
