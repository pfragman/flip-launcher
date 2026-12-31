package com.pfragman.fliplauncher.ui

import android.content.Context
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.HiddenApps
import com.pfragman.fliplauncher.data.HiddenAppsStore
import com.pfragman.fliplauncher.data.LaunchableApp

/** The apps hidden from the app list. Center shows one again; after the last one the window closes by itself. */
class HiddenAppsDialog(
    private val context: Context,
    private val store: HiddenAppsStore,
    private val onClosed: () -> Unit
) {
    private val window = ListWindow(context)

    fun show() {
        window.setTitle(context.getString(R.string.hidden_apps_title))
        window.setMessage(context.getString(R.string.hidden_apps_message))
        window.dialog.setOnDismissListener { onClosed() }
        showRows(hiddenApps(), focusIndex = 0)
        window.show()
    }

    private fun hiddenApps(): List<LaunchableApp> = HiddenApps.hidden(AppRepository().getLaunchableApps(context), store.keys())

    private fun showRows(apps: List<LaunchableApp>, focusIndex: Int) {
        window.clearRows()
        val rows = apps.map { app -> window.addRow(app.label) { showAgain(app) } }
        rows.getOrNull(focusIndex.coerceAtMost(rows.lastIndex))?.requestFocus()
    }

    private fun showAgain(app: LaunchableApp) {
        val index = window.focusedIndex()
        store.show(app.componentKey)
        val left = hiddenApps()
        if (left.isEmpty()) window.dialog.dismiss() else showRows(left, index)
    }
}
