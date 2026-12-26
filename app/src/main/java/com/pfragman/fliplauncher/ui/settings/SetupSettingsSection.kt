package com.pfragman.fliplauncher.ui.settings

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.View
import android.widget.Toast
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.keys.KeyMappingStore
import com.pfragman.fliplauncher.notifications.NotificationAccess
import com.pfragman.fliplauncher.ui.SettingsItemView

/** What the launcher needs to do its job: the buttons checked once, and what the phone has to allow in its own settings. */
class SetupSettingsSection(override val root: View, private val settings: SettingsRepository) : SettingsSection {
    private val context = root.context
    private val buttonsRow: SettingsItemView = root.findViewById(R.id.setting_setup_buttons)
    private val homeRow: SettingsItemView = root.findViewById(R.id.setting_setup_home)
    private val notificationsRow: SettingsItemView = root.findViewById(R.id.setting_setup_notifications)
    private val dndRow: SettingsItemView = root.findViewById(R.id.setting_setup_dnd)

    init {
        buttonsRow.setOnClickListener {
            (context as? MainActivity)?.let { ButtonCheck(it, settings, KeyMappingStore(it), ::render).start() }
        }
        homeRow.setOnClickListener { open(Settings.ACTION_HOME_SETTINGS) }
        notificationsRow.setOnClickListener { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }
        dndRow.setOnClickListener { open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }
    }

    override fun firstRow(): View = homeRow

    override fun render() {
        val checked = KeyMappingStore(context).isCheckDone()
        buttonsRow.setValue(context.getString(if (checked) R.string.settings_setup_done else R.string.settings_setup_buttons_todo))
        homeRow.setValue(context.getString(if (isDefaultHome(context)) R.string.settings_yes else R.string.settings_no))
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
            Toast.makeText(context, R.string.settings_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        /** Do not disturb is optional, so it does not count as something left to do. */
        fun summary(context: Context): String {
            val open = listOf(isDefaultHome(context), NotificationAccess.isEnabled(context), KeyMappingStore(context).isCheckDone()).count { !it }
            return if (open == 0) context.getString(R.string.settings_setup_done) else context.getString(R.string.settings_setup_todo, open)
        }

        private fun isDefaultHome(context: Context): Boolean {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            return resolved?.activityInfo?.packageName == context.packageName
        }
    }
}
