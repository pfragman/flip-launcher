package com.pfragman.fliplauncher.ui.settings

import android.content.Intent
import android.provider.Settings
import android.view.View
import android.widget.Toast
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.ui.SettingRowView

class NotificationSettingsSection(override val root: View) : SettingsSection {
    private val context = root.context
    private val accessRow: SettingRowView = root.findViewById(R.id.setting_notification_access)

    init {
        accessRow.setOnClickListener { openAccessSettings() }
    }

    override fun firstRow(): View = accessRow

    override fun summary(): String {
        val allowed = NotificationAccess.isEnabled(context)
        return context.getString(if (allowed) R.string.settings_notification_summary_allowed else R.string.settings_notification_summary_missing)
    }

    override fun render() {
        val allowed = NotificationAccess.isEnabled(context)
        accessRow.setValue(context.getString(if (allowed) R.string.settings_notification_access_allowed else R.string.settings_notification_access_value))
    }

    private fun openAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, R.string.settings_open_failed, Toast.LENGTH_SHORT).show()
        }
    }
}
