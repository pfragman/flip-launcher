package com.pfragman.fliplauncher.ui

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.theme.LauncherTheme

/** The short messages that come and go at the bottom of the screen, as a small window of the theme. */
object ShortMessage {
    fun show(context: Context, @StringRes text: Int, isLong: Boolean = false) = show(context, context.getString(text), isLong)

    fun show(context: Context, text: String, isLong: Boolean = false) {
        // Some callers only have the application's context, which carries no theme.
        val themed = ContextThemeWrapper(context.applicationContext, R.style.Theme_Fliplauncher)
        themed.theme.applyStyle(LauncherTheme.current.slots, true)
        val view = LayoutInflater.from(themed).inflate(R.layout.view_short_message, null) as TextView
        view.text = text
        Toast(themed).apply {
            duration = if (isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            @Suppress("DEPRECATION") // Still how an app in front gives its message a look.
            this.view = view
            // Just above the modifier keys, so their labels stay readable.
            val bar = context.resources.getDimensionPixelSize(R.dimen.modifier_key_bar_height)
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, bar + bar / 4)
        }.show()
    }
}
