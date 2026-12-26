package com.pfragman.fliplauncher.ui

import android.content.Context
import android.view.KeyEvent
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.timer.TimerMinutes

/**
 * Starts a timer with one press: number keys pick a line at once, Center the line in focus. It
 * opens on the length used last; "Other…" asks for any number of minutes, see [TimerPickerDialog].
 */
class TimerListDialog(
    private val context: Context,
    private val lastMinutes: Int,
    private val onStart: (Int) -> Unit
) {
    private val window = ListWindow(context)
    private val rows = ArrayList<SettingsItemView>()

    fun show() {
        window.setTitle(context.getString(R.string.quick_tile_timer))
        TimerMinutes.PRESETS.forEach { minutes -> addRow(label(minutes), isLast = minutes == lastMinutes) { start(minutes) } }
        val isOther = lastMinutes !in TimerMinutes.PRESETS
        addRow(context.getString(R.string.timer_other), isLast = isOther, ::askOther)
        if (isOther) {
            rows.last().setValue(label(lastMinutes))
        }
        window.show()
        rows[TimerMinutes.PRESETS.indexOf(lastMinutes).takeIf { it >= 0 } ?: rows.lastIndex].requestFocus()
    }

    private fun addRow(title: String, isLast: Boolean, action: () -> Unit) {
        val value = if (isLast) context.getString(R.string.timer_last_used) else null
        val row = window.addRow(title, value, action)
        row.setBadge((rows.size + 1).toString())
        row.setOnKeyListener { _, keyCode, event -> handleNumber(keyCode, event) }
        rows.add(row)
    }

    /** Key down only: the release of the number key that opened this window lands here too. */
    private fun handleNumber(keyCode: Int, event: KeyEvent): Boolean {
        val row = rows.getOrNull(FavoriteKeys.slotForKey(keyCode) ?: return false) ?: return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            row.requestFocus()
            row.performClick()
        }
        return true
    }

    private fun label(minutes: Int): String =
        if (minutes == MINUTES_PER_HOUR) context.getString(R.string.timer_one_hour) else context.getString(R.string.timer_minutes, minutes)

    private fun start(minutes: Int) {
        window.dialog.dismiss()
        onStart(minutes)
    }

    /** Back from there returns to this list. */
    private fun askOther() {
        LauncherPopup.setCovered(window.dialog, true)
        TimerPickerDialog(context, lastMinutes, onClosed = { LauncherPopup.setCovered(window.dialog, false) }, onStart = ::start).show()
    }

    private companion object {
        const val MINUTES_PER_HOUR = 60
    }
}
