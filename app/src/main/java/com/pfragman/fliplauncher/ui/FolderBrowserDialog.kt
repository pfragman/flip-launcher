package com.pfragman.fliplauncher.ui

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.view.KeyEvent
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
    private lateinit var window: RetroListDialog

    /** Opens at [startDocumentId] (the folder in use) or at the top of the granted storage. */
    fun show(startDocumentId: String?) {
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (rootId == null) {
            listener.onClosedWithoutChoice()
            return
        }
        WallpaperFolderPaths.ancestors(rootId, startDocumentId).forEach { steps.add(Step(it, labeler.folderName(treeUri, it))) }
        window = RetroListDialog(context, onBack = ::handleBack)
        window.dialog.setOnDismissListener { (outcome ?: listener::onClosedWithoutChoice).invoke() }
        window.show()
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
        window.setTitle(level.name)
        window.clearRows()
        val useRow = window.addRow(context.getString(R.string.folder_browser_use), context.getString(R.string.folder_browser_counting)) {}
        useRow.requestFocus()
        Thread {
            val children = scanner.listChildren(treeUri, level.documentId)
            mainHandler.post {
                if (requestId == generation && window.dialog.isShowing) fillLevel(level, children, useRow, focusDocumentId)
            }
        }.start()
    }

    private fun fillLevel(level: Step, children: List<FolderEntry>, useRow: SettingsItemView, focusDocumentId: String?) {
        val pictures = children.count { it.isImage }
        useRow.setValue(picturesLabel(pictures))
        useRow.setOnClickListener { choose(level, pictures) }
        children.filter { it.isFolder }.forEach { entry ->
            val row = window.addRow(entry.name) { open(entry) }
            if (entry.documentId == focusDocumentId) {
                row.requestFocus()
            }
        }
        if (steps.size == 1) {
            window.addRow(context.getString(R.string.folder_browser_other_storage)) { finish { listener.onOtherStorageRequested() } }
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
        window.dialog.dismiss()
    }
}
