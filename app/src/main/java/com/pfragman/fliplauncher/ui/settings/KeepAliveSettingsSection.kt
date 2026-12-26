package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.keepalive.KeepAlive
import com.pfragman.fliplauncher.keepalive.KeepAlivePolicy
import com.pfragman.fliplauncher.keepalive.KeepAliveStore
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.ui.RetroListDialog
import com.pfragman.fliplauncher.ui.SettingInfoDialog
import com.pfragman.fliplauncher.ui.SettingsItemView
import java.util.Date

/** The apps the launcher starts again when they die, and the least time between two restarts. */
class KeepAliveSettingsSection(override val root: View) : SettingsSection {
    private val context = root.context
    private val store = KeepAliveStore(context)
    private val gapRow: SettingsItemView = root.findViewById(R.id.setting_keep_alive_gap)
    private val accessRow: SettingsItemView = root.findViewById(R.id.setting_keep_alive_access)
    private val addRow: SettingsItemView = root.findViewById(R.id.setting_keep_alive_add)
    private val appsHeading: View = root.findViewById(R.id.keep_alive_heading)
    private val appRows = linkedMapOf<String, SettingsItemView>()

    init {
        gapRow.setOnStep { direction ->
            store.setGapMinutes(stepped(store.gapMinutes(), direction, KeepAlivePolicy::nextGap))
            KeepAlive.onGapChanged()
            render()
        }
        accessRow.setOnClickListener { openNotificationAccess() }
        addRow.setOnClickListener { KeepAliveAppPicker(context, store, ::onAppPicked).show() }
    }

    override fun firstRow(): View = addRow

    override fun render() {
        gapRow.setValue(gapLabel(store.gapMinutes()))
        val allowed = NotificationAccess.isEnabled(context)
        if (allowed && accessRow.isFocused) {
            gapRow.requestFocus()
        }
        accessRow.visibility = if (allowed) View.GONE else View.VISIBLE
        accessRow.setValue(context.getString(R.string.settings_notification_summary_missing))
        renderApps()
    }

    private fun renderApps() {
        val names = store.packages().associateWith(::labelOf).toList().sortedBy { it.second.lowercase() }
        if (names.map { it.first } != appRows.keys.toList()) {
            val list = root as ViewGroup
            appRows.values.forEach(list::removeView)
            appRows.clear()
            names.forEach { (packageName, _) ->
                val row = SettingsItemView(context)
                row.setOnClickListener { openApp(packageName) }
                // The same margins as the lines from the layout.
                list.addView(row, LinearLayout.LayoutParams(gapRow.layoutParams as LinearLayout.LayoutParams))
                appRows[packageName] = row
            }
        }
        appsHeading.visibility = if (names.isEmpty()) View.GONE else View.VISIBLE
        names.forEach { (packageName, label) ->
            appRows[packageName]?.setTitle(label)
            appRows[packageName]?.setValue(restartText(packageName))
        }
    }

    private fun openApp(packageName: String) {
        val window = RetroListDialog(context)
        window.setTitle(labelOf(packageName))
        window.setMessage(context.getString(R.string.keep_alive_app_message, restartText(packageName)))
        window.addRow(context.getString(R.string.keep_alive_remove)) {
            window.dialog.dismiss()
            store.remove(packageName)
            KeepAlive.refresh()
            addRow.requestFocus()
            render()
        }
        window.show()
    }

    private fun onAppPicked(packageName: String, isSure: Boolean) {
        store.add(packageName)
        KeepAlive.refresh()
        render()
        appRows[packageName]?.requestFocus()
        val note = when {
            !isSure -> R.string.keep_alive_unsure_info
            store.packages().size >= MANY_APPS -> R.string.keep_alive_many
            else -> return
        }
        SettingInfoDialog.show(context, labelOf(packageName), context.getString(note))
    }

    private fun restartText(packageName: String): String {
        if (store.isBlocked(packageName)) {
            return context.getString(R.string.keep_alive_blocked)
        }
        val time = store.lastRestart(packageName) ?: return context.getString(R.string.keep_alive_never_restarted)
        val clock = DateFormat.getTimeFormat(context).format(Date(time))
        if (DateUtils.isToday(time)) {
            return context.getString(R.string.keep_alive_restarted, clock)
        }
        val day = DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL or DateUtils.FORMAT_NO_YEAR)
        return context.getString(R.string.keep_alive_restarted, "$day $clock")
    }

    /** The package name stands in for an app that was removed; it can still be taken off the list. */
    private fun labelOf(packageName: String): String {
        val packages = context.packageManager
        return runCatching { packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString() }.getOrDefault(packageName)
    }

    private fun gapLabel(minutes: Int): String {
        return if (minutes == KeepAlivePolicy.RIGHT_AWAY) {
            context.getString(R.string.keep_alive_right_away)
        } else {
            context.getString(R.string.keep_alive_gap, minutes)
        }
    }

    private fun openNotificationAccess() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, R.string.settings_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        /** From this many on, kept apps start to push each other out of a small phone's memory. */
        private const val MANY_APPS = 3

        fun summary(context: Context): String {
            val count = KeepAliveStore(context).packages().size
            return if (count == 0) context.getString(R.string.settings_off) else context.resources.getQuantityString(R.plurals.keep_alive_count, count, count)
        }
    }
}
