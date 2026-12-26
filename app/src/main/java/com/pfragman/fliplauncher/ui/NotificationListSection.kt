package com.pfragman.fliplauncher.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppLauncher
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.notifications.NotificationCommands
import com.pfragman.fliplauncher.notifications.NotificationSnapshot

/**
 * The notification cards under the controls window, each a small grey window of its own. Center
 * opens a notification the way the system shade would, [clearFocused] clears the focused one and
 * the strip above the first card counts them and clears them all. Without notification access one
 * card offers to allow it; it can be cleared like the others and then stays away. When the focused row goes away, focus moves to the next one or to [onEmptied].
 */
class NotificationListSection(
    private val container: LinearLayout,
    private val appLabels: AppLabels,
    private val onEmptied: () -> Unit,
    /** Runs after focus moves onto, off or between the cards, so the page can relabel its modifier keys. */
    private val onFocusMoved: () -> Unit
) {
    private val context: Context = container.context
    private val settings = SettingsRepository(context)
    private var shown: List<NotificationSnapshot>? = null
    private var shownWithAccess: Boolean? = null

    fun render(notifications: List<NotificationSnapshot>, hasAccess: Boolean) {
        if (notifications == shown && hasAccess == shownWithAccess) {
            return
        }
        val focusedIndex = container.focusedChild?.let(container::indexOfChild) ?: -1
        container.removeAllViews()
        if (hasAccess && settings.isAccessOfferCleared()) {
            settings.setAccessOfferCleared(false) // Offer it again if access is ever lost.
        }
        // Notifications only arrive through access, so the offer to allow it is shown only for an empty list.
        if (notifications.isEmpty() && !hasAccess) {
            if (!settings.isAccessOfferCleared()) {
                addAccessOffer()
            }
        } else {
            addNotificationRows(notifications)
        }
        shown = notifications
        shownWithAccess = hasAccess
        if (focusedIndex >= 0) {
            restoreFocus(focusedIndex)
        }
        container.post(onFocusMoved)
    }

    /** Whether the focused card is one the user could swipe away. */
    fun canClearFocused(): Boolean = container.focusedChild?.id == R.id.notification_access_offer || focusedClearable() != null

    private fun focusedClearable(): NotificationSnapshot? {
        val snapshot = container.focusedChild?.tag as? NotificationSnapshot
        return snapshot?.takeIf { it.isClearable && it.systemKey.isNotEmpty() }
    }

    fun clearFocused(): Boolean {
        if (container.focusedChild?.id == R.id.notification_access_offer) {
            settings.setAccessOfferCleared(true)
            shown = null
            render(emptyList(), hasAccess = false)
            return true
        }
        val snapshot = focusedClearable() ?: return false
        if (!NotificationCommands.clear(snapshot.systemKey)) {
            toast(R.string.main_notifications_clear_failed)
        }
        return true
    }

    private fun addNotificationRows(notifications: List<NotificationSnapshot>) {
        val inflater = LayoutInflater.from(context)
        if (notifications.isNotEmpty()) {
            addHeader(inflater, notifications.size, canClear = notifications.any { it.isClearable })
        }
        notifications.forEach { snapshot ->
            val text = listOf(snapshot.title, snapshot.body).filter { it.isNotBlank() }.joinToString(": ")
            val row = addCard(inflater, appLabels.labelFor(snapshot.packageName), timeLabel(snapshot.postTime), text) { open(snapshot) }
            row.tag = snapshot
        }
    }

    private fun addCard(inflater: LayoutInflater, title: String, time: String, body: String, action: () -> Unit): View {
        val row = inflater.inflate(R.layout.item_notification_row, container, false)
        row.findViewById<TextView>(R.id.notification_app).text = title
        row.findViewById<TextView>(R.id.notification_time).text = time
        val text = row.findViewById<TextView>(R.id.notification_text)
        text.text = body
        // The focused card opens up to show more of its text.
        row.setOnFocusChangeListener { _, hasFocus ->
            text.maxLines = if (hasFocus) FOCUSED_LINES else RESTING_LINES
            container.post(onFocusMoved)
        }
        onCenter(row, action)
        container.addView(row)
        return row
    }

    private fun addAccessOffer() {
        val name = context.getString(R.string.notification_access_offer_title)
        addCard(LayoutInflater.from(context), name, "", context.getString(R.string.notification_access_offer), ::openAccessSettings)
            .id = R.id.notification_access_offer
    }

    private fun addHeader(inflater: LayoutInflater, count: Int, canClear: Boolean) {
        val header = inflater.inflate(R.layout.item_notification_header, container, false)
        header.findViewById<TextView>(R.id.notification_header_title).text =
            context.getString(R.string.notifications_header, count)
        header.findViewById<View>(R.id.notification_header_clear).visibility = if (canClear) View.VISIBLE else View.GONE
        header.isFocusable = canClear
        if (canClear) {
            header.id = R.id.notification_clear_all
            onCenter(header, ::clearAll)
        }
        container.addView(header)
    }

    /** Puts focus on the newest notification; false when there is none. */
    fun focusFirst(): Boolean {
        for (index in 0 until container.childCount) {
            val row = container.getChildAt(index)
            if (row.tag is NotificationSnapshot) {
                return row.requestFocus()
            }
        }
        return false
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

    /** The time for today's notifications, the day for older ones. */
    private fun timeLabel(postTime: Long): String {
        val flags = if (DateUtils.isToday(postTime)) {
            DateUtils.FORMAT_SHOW_TIME
        } else {
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR
        }
        return DateUtils.formatDateTime(context, postTime, flags)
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
        ShortMessage.show(context, message)
    }

    private companion object {
        const val RESTING_LINES = 2
        const val FOCUSED_LINES = 6
    }
}
