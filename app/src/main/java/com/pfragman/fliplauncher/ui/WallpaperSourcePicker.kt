package com.pfragman.fliplauncher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository
import com.pfragman.fliplauncher.wallpaper.WallpaperSource

/**
 * Picks the wallpaper source and stores it. Images come from Android's file picker. For folders,
 * Android's picker grants a storage (keypad builds of it can only grant a whole storage), then
 * [FolderBrowserDialog] chooses the folder inside it.
 * Must be created before the owning fragment is started (activity result registration).
 */
class WallpaperSourcePicker(
    private val fragment: Fragment,
    private val settings: SettingsRepository,
    private val onChanged: () -> Unit
) {
    private val imagePicker = fragment.registerForActivityResult(OpenImageDocument()) { uri ->
        uri?.let { persist(WallpaperSource.SingleImage(it)) }
    }

    private val storagePicker = fragment.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(::onStorageGranted)
    }

    fun pickImage() {
        launchSafely { imagePicker.launch(arrayOf("image/*")) }
    }

    /** Reopens the folder browser on the storage already granted, or asks Android for one first. */
    fun pickFolder() {
        val current = settings.getWallpaperSource() as? WallpaperSource.Folder
        if (current != null && hasPermission(current.treeUri)) {
            browse(current.treeUri, current.documentId)
        } else {
            launchStoragePicker()
        }
    }

    fun clear() {
        releasePermission(settings.getWallpaperSource().uriOrNull)
        settings.setWallpaperSource(WallpaperSource.None)
        onChanged()
    }

    private fun launchStoragePicker() {
        if (!fragment.isAdded) {
            return
        }
        StorageAccessIntro.show(fragment.requireContext()) {
            launchSafely { storagePicker.launch(PICTURES_URI) }
        }
    }

    private fun launchSafely(launch: () -> Unit) {
        runCatching(launch).onFailure { showToast(R.string.settings_wallpaper_picker_failed) }
    }

    private fun onStorageGranted(treeUri: Uri) {
        takePermission(treeUri)
        browse(treeUri, startDocumentId = null)
    }

    private fun browse(treeUri: Uri, startDocumentId: String?) {
        if (!fragment.isAdded) {
            releaseIfUnused(treeUri)
            return
        }
        val listener = object : FolderBrowserDialog.Listener {
            override fun onFolderChosen(folder: WallpaperSource.Folder) = persist(folder)

            override fun onOtherStorageRequested() {
                releaseIfUnused(treeUri)
                launchStoragePicker()
            }

            override fun onClosedWithoutChoice() = releaseIfUnused(treeUri)
        }
        FolderBrowserDialog(fragment.requireContext(), treeUri, listener).show(startDocumentId)
    }

    private fun persist(source: WallpaperSource) {
        val newUri = source.uriOrNull ?: return
        val previous = settings.getWallpaperSource().uriOrNull
        takePermission(newUri)
        if (previous != null && previous != newUri) {
            releasePermission(previous)
        }
        settings.setWallpaperSource(source)
        onChanged()
    }

    /** A storage granted for browsing is given back unless the wallpaper still uses it. */
    private fun releaseIfUnused(treeUri: Uri) {
        if (settings.getWallpaperSource().uriOrNull != treeUri) {
            releasePermission(treeUri)
        }
    }

    private fun hasPermission(uri: Uri): Boolean {
        return fragment.requireContext().contentResolver.persistedUriPermissions
            .any { it.uri == uri && it.isReadPermission }
    }

    private fun takePermission(uri: Uri) {
        // Some providers do not offer persistable grants; the pick still works until reboot.
        runCatching {
            fragment.requireContext().contentResolver
                .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun releasePermission(uri: Uri?) {
        if (uri == null) {
            return
        }
        runCatching {
            fragment.requireContext().applicationContext.contentResolver
                .releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun showToast(messageRes: Int) {
        if (!fragment.isAdded) {
            return
        }
        Toast.makeText(fragment.requireContext(), messageRes, Toast.LENGTH_SHORT).show()
    }

    /** Same as OpenDocument but starts in the Pictures folder, since the picker hides internal storage by default. */
    private class OpenImageDocument : ActivityResultContracts.OpenDocument() {
        override fun createIntent(context: Context, input: Array<String>): Intent {
            return super.createIntent(context, input)
                .putExtra(DocumentsContract.EXTRA_INITIAL_URI, PICTURES_URI)
        }
    }

    companion object {
        // Primary shared storage as exposed by the system documents provider.
        private val PICTURES_URI: Uri = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Pictures"
        )
    }
}
