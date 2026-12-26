package com.pfragman.fliplauncher.ui.settings

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.View
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.ui.HomeApp
import com.pfragman.fliplauncher.ui.SettingsItemView
import com.pfragman.fliplauncher.ui.ShortMessage

/** What the phone has to allow in its own settings, and the first-start setup to see again. */
class SetupSettingsSection(override val root: View) : SettingsSection {
    private val context = root.context
    private val tourRow: SettingsItemView = root.findViewById(R.id.setting_setup_tour)
    private val homeRow: SettingsItemView = root.findViewById(R.id.setting_setup_home)
    private val notificationsRow: SettingsItemView = root.findViewById(R.id.setting_setup_notifications)
    private val dndRow: SettingsItemView = root.findViewById(R.id.setting_setup_dnd)

    init {
        tourRow.setOnClickListener { (context as? MainActivity)?.startSetup() }
        homeRow.setOnClickListener { open(Settings.ACTION_HOME_SETTINGS) }
        notificationsRow.setOnClickListener { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }
        dndRow.setOnClickListener { open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }
    }

    override fun firstRow(): View = homeRow

    override fun render() {
        homeRow.setValue(context.getString(if (HomeApp.isDefault(context)) R.string.settings_yes else R.string.settings_no))
        notificationsRow.setValue(allowed(NotificationAccess.isEnabled(context)))
        dndRow.setValue(allowed(canSetDoNotDisturb()))
    }

    private fun allowed(allowed: Boolean): String {
        return context.getString(if (allowed) R.string.settings_notification_summary_allowed else R.string.settings_notification_summary_missing)
    }

    private fun canSetDoNotDisturb(): Boolean {
        return context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true
    }

    private fun open(action: String) {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            ShortMessage.show(context, R.string.settings_open_failed)
        }
    }

    companion object {
        /** Do not disturb is optional, so it does not count as something left to do. */
        fun summary(context: Context): String {
            val open = listOf(HomeApp.isDefault(context), NotificationAccess.isEnabled(context)).count { !it }
            return if (open == 0) context.getString(R.string.settings_setup_done) else context.getString(R.string.settings_setup_todo, open)
        }
    }
}
