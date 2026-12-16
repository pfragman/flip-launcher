package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.wallpaper.FolderEntry
import com.pfragman.fliplauncher.wallpaper.WallpaperFolderPaths
import com.pfragman.fliplauncher.wallpaper.WallpaperFolderScanner
import com.pfragman.fliplauncher.wallpaper.WallpaperSource
import com.pfragman.fliplauncher.wallpaper.WallpaperSourceLabeler

/**
 * Walks the folders inside a storage that Android's picker granted, with the D-pad.
 * Keypad builds of the picker can only grant a whole storage, so the folder is chosen here:
 * center opens a folder, "Use this folder" picks it, Back goes up and closes at the top.
 */
class FolderBrowserDialog(
    private val context: Context,
    private val treeUri: Uri,
    private val listener: Listener
) {
    interface Listener {
        fun onFolderChosen(folder: WallpaperSource.Folder)
        fun onOtherStorageRequested()
        fun onClosedWithoutChoice()
    }

    private class Step(val documentId: String, val name: String)

    private val scanner = WallpaperFolderScanner(context.contentResolver)
    private val labeler = WallpaperSourceLabeler(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val steps = ArrayList<Step>()
    private var outcome: (() -> Unit)? = null
    private var generation = 0
    private lateinit var dialog: Dialog
    private lateinit var titleView: TextView
    private lateinit var rows: LinearLayout

    /** Opens at [startDocumentId] (the folder in use) or at the top of the granted storage. */
    fun show(startDocumentId: String?) {
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (rootId == null) {
            listener.onClosedWithoutChoice()
            return
        }
        WallpaperFolderPaths.ancestors(rootId, startDocumentId).forEach { steps.add(Step(it, labeler.folderName(treeUri, it))) }
        dialog = Dialog(context, R.style.Theme_Fliplauncher_Popup)
        LauncherPopup.attach(dialog, onBack = ::handleBack)
        dialog.setContentView(R.layout.dialog_folder_browser)
        titleView = dialog.findViewById(R.id.folder_browser_title)
        rows = dialog.findViewById(R.id.folder_browser_rows)
        dialog.setOnDismissListener { (outcome ?: listener::onClosedWithoutChoice).invoke() }
        dialog.show()
        // Fixed width, so the popup does not jump in size between folders.
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        showLevel(focusDocumentId = null)
    }

    private fun handleBack(event: KeyEvent): Boolean {
        if (steps.size <= 1) {
            return false
        }
        if (event.action == KeyEvent.ACTION_UP) {
            val left = steps.removeAt(steps.lastIndex)
            showLevel(focusDocumentId = left.documentId)
        }
        return true
    }

    private fun showLevel(focusDocumentId: String?) {
        val level = steps.last()
        val requestId = ++generation
        titleView.text = steps.joinToString(" / ") { it.name }
        rows.removeAllViews()
        val useRow = addRow(context.getString(R.string.folder_browser_use), context.getString(R.string.folder_browser_counting)) {}
        useRow.requestFocus()
        Thread {
            val children = scanner.listChildren(treeUri, level.documentId)
            mainHandler.post {
                if (requestId == generation && dialog.isShowing) fillLevel(level, children, useRow, focusDocumentId)
            }
        }.start()
    }

    private fun fillLevel(level: Step, children: List<FolderEntry>, useRow: SettingRowView, focusDocumentId: String?) {
        val pictures = children.count { it.isImage }
        useRow.setValue(picturesLabel(pictures))
        useRow.setOnClickListener { choose(level, pictures) }
        children.filter { it.isFolder }.forEach { entry ->
            val row = addRow(entry.name, null) { open(entry) }
            if (entry.documentId == focusDocumentId) {
                row.requestFocus()
            }
        }
        if (steps.size == 1) {
            addRow(
                context.getString(R.string.folder_browser_other_storage),
                context.getString(R.string.folder_browser_other_storage_value)
            ) { finish { listener.onOtherStorageRequested() } }
        }
    }

    private fun picturesLabel(count: Int): String {
        if (count == 0) {
            return context.getString(R.string.folder_browser_no_pictures)
        }
        return context.resources.getQuantityString(R.plurals.folder_browser_pictures, count, count)
    }

    private fun open(entry: FolderEntry) {
        steps.add(Step(entry.documentId, entry.name))
        showLevel(focusDocumentId = null)
    }

    private fun choose(level: Step, pictures: Int) {
        if (pictures == 0) {
            Toast.makeText(context, R.string.settings_wallpaper_folder_empty, Toast.LENGTH_SHORT).show()
            return
        }
        finish { listener.onFolderChosen(WallpaperSource.Folder(treeUri, level.documentId)) }
    }

    private fun finish(action: () -> Unit) {
        outcome = action
        dialog.dismiss()
    }

    private fun addRow(title: String, value: String?, onClick: () -> Unit): SettingRowView {
        val row = SettingRowView(context)
        row.setTitle(title)
        row.setValue(value)
        row.setOnClickListener { onClick() }
        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        params.topMargin = context.resources.getDimensionPixelSize(R.dimen.favorite_slot_margin)
        rows.addView(row, params)
        return row
    }

    companion object {
        private const val WIDTH_FRACTION = 0.92f
    }
}
