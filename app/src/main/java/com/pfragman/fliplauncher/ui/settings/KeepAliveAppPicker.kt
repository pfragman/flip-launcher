package com.pfragman.fliplauncher.ui.settings

import android.content.Context
import android.content.pm.ApplicationInfo
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.LaunchableApp
import com.pfragman.fliplauncher.keepalive.BackgroundEntry
import com.pfragman.fliplauncher.keepalive.KeepAliveStore
import com.pfragman.fliplauncher.ui.RetroListDialog
import com.pfragman.fliplauncher.ui.SettingInfoDialog

/**
 * The installed apps that can still be added. The phone's own apps are left out, because phones
 * look after those themselves. The last line names the apps that can't be started unseen.
 */
internal class KeepAliveAppPicker(
    private val context: Context,
    private val store: KeepAliveStore,
    private val onPicked: (packageName: String, isSure: Boolean) -> Unit
) {
    private val window = RetroListDialog(context)

    fun show() {
        window.setTitle(context.getString(R.string.keep_alive_add_title))
        val entries = candidates().associateWith { BackgroundEntry.find(context, it.packageName) }
        val (supported, unsupported) = entries.keys.partition { entries[it] != null }
        window.setMessage(if (supported.isEmpty()) context.getString(R.string.keep_alive_none_supported) else null)
        supported.forEach { app ->
            // Without a provider it depends on the phone, see BackgroundEntry.
            val isSure = entries[app]?.provider != null
            window.addRow(app.label, if (isSure) null else context.getString(R.string.keep_alive_unsure)) {
                window.dialog.dismiss()
                onPicked(app.packageName, isSure)
            }
        }
        if (unsupported.isNotEmpty()) {
            addUnsupportedRow(unsupported)
        }
        window.show()
    }

    /** One line for all of them, so the list stays short; it answers "where is my app?". */
    private fun addUnsupportedRow(apps: List<LaunchableApp>) {
        val title = context.getString(R.string.keep_alive_unsupported)
        window.addRow(title, apps.size.toString()) {
            val names = apps.joinToString { it.label }
            SettingInfoDialog.show(context, title, context.getString(R.string.keep_alive_unsupported_info, names))
        }
    }

    private fun candidates(): List<LaunchableApp> {
        val taken = store.packages() + context.packageName
        return AppRepository().getLaunchableApps(context)
            .distinctBy { it.packageName }
            .filter { it.packageName !in taken && isInstalledByUser(it.packageName) }
    }

    private fun isInstalledByUser(packageName: String): Boolean {
        val info = runCatching { context.packageManager.getApplicationInfo(packageName, 0) }.getOrNull() ?: return false
        return info.flags and ApplicationInfo.FLAG_SYSTEM == 0
    }
}
