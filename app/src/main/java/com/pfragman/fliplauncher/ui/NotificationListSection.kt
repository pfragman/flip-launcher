package com.pfragman.fliplauncher.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppLauncher
import com.pfragman.fliplauncher.notifications.NotificationCommands
import com.pfragman.fliplauncher.notifications.NotificationSnapshot

/**
 * The notification rows under the quick settings tiles. Center opens a notification the way the
 * system shade would and the last row clears them all. Without notification access it offers the
 * settings screen instead. When the focused row goes away, focus moves to the next one or to [onEmptied].
 */
class NotificationListSection(
    private val container: LinearLayout,
    private val appLabels: AppLabels,
    private val onEmptied: () -> Unit
) {
    private val context: Context = container.context
    private var shown: List<NotificationSnapshot>? = null
    private var shownWithAccess: Boolean? = null

    fun render(notifications: List<NotificationSnapshot>, hasAccess: Boolean) {
        if (notifications == shown && hasAccess == shownWithAccess) {
            return
        }
        val focusedIndex = container.focusedChild?.let(container::indexOfChild) ?: -1
        container.removeAllViews()
        // Notifications only arrive through access, so the offer to allow it is shown only for an empty list.
        if (notifications.isEmpty() && !hasAccess) {
            addActionRow(R.string.enable_notification_access, ::openAccessSettings)
        } else {
            addNotificationRows(notifications)
        }
        shown = notifications
        shownWithAccess = hasAccess
        if (focusedIndex >= 0) {
            restoreFocus(focusedIndex)
        }
    }

    private fun addNotificationRows(notifications: List<NotificationSnapshot>) {
        val inflater = LayoutInflater.from(context)
        notifications.forEach { snapshot ->
            val row = inflater.inflate(R.layout.item_notification_row, container, false)
            row.findViewById<TextView>(R.id.notification_app).text = appLabels.labelFor(snapshot.packageName)
            row.findViewById<TextView>(R.id.notification_text).text =
                listOf(snapshot.title, snapshot.body).filter { it.isNotBlank() }.joinToString(": ")
            onCenter(row) { open(snapshot) }
            container.addView(row)
        }
        if (notifications.any { it.isClearable }) {
            addActionRow(R.string.main_notifications_clear_all, ::clearAll).id = R.id.notification_clear_all
        }
    }

    private fun addActionRow(@StringRes text: Int, action: () -> Unit): View {
        val row = LayoutInflater.from(context).inflate(R.layout.item_popup_action, container, false) as TextView
        row.setText(text)
        onCenter(row, action)
        container.addView(row)
        return row
    }

    /** Acts on key down, like the launcher's other rows; the matching key up lands on whatever has focus next. */
    private fun onCenter(row: View, action: () -> Unit) {
        row.setOnClickListener { action() }
        row.setOnKeyListener { _, keyCode, event ->
            val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
            if (isCenter && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                action()
            }
            isCenter
        }
    }

    private fun restoreFocus(index: Int) {
        val count = container.childCount
        if (count == 0 || !container.getChildAt(index.coerceAtMost(count - 1)).requestFocus()) {
            onEmptied()
        }
    }

    /** Android routes the notification's own tap action; opening the app is the fallback. */
    private fun open(snapshot: NotificationSnapshot) {
        val opened = NotificationCommands.open(snapshot.systemKey) || AppLauncher.launchPackage(context, snapshot.packageName)
        if (!opened) {
            toast(R.string.error_app_launch_failed)
        }
    }

    private fun clearAll() {
        if (!NotificationCommands.clearAll()) {
            toast(R.string.main_notifications_clear_failed)
        }
    }

    private fun openAccessSettings() {
        if (!SystemScreens.open(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) {
            toast(R.string.settings_open_failed)
        }
    }

    private fun toast(@StringRes message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
