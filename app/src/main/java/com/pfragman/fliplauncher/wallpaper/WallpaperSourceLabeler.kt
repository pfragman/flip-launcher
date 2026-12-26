package com.pfragman.fliplauncher.wallpaper

import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import com.pfragman.fliplauncher.data.PickedFile

/** Human-readable names for picked documents and folders, shown in Settings and the folder list. */
class WallpaperSourceLabeler(private val context: Context) {
    private val scanner = WallpaperFolderScanner(context.contentResolver)

    fun imageName(uri: Uri): String = PickedFile.displayName(context, uri) ?: uri.lastPathSegment ?: ""

    fun folderName(folder: WallpaperSource.Folder): String {
        val documentId = folder.folderDocumentId ?: return folder.treeUri.lastPathSegment ?: ""
        return folderName(folder.treeUri, documentId)
    }

    /** "SD card" for the top of a storage, the provider's name for a granted folder, else the path. */
    fun folderName(treeUri: Uri, documentId: String): String {
        volumeName(documentId)?.let { return it }
        val isGrantedTop = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() == documentId
        if (isGrantedTop) {
            scanner.displayName(treeUri, documentId)?.let { return it }
        }
        return WallpaperFolderPaths.lastSegment(documentId)
    }

    /** Storage tops have ids like "839C-1916:" (SD card) or "primary:" (phone storage). */
    private fun volumeName(documentId: String): String? {
        if (!documentId.endsWith(':')) {
            return null
        }
        val volumeId = documentId.removeSuffix(":")
        val storage = context.getSystemService(StorageManager::class.java) ?: return null
        val volume = storage.storageVolumes.firstOrNull {
            if (volumeId == PRIMARY_VOLUME) it.isPrimary else it.uuid.equals(volumeId, ignoreCase = true)
        }
        return volume?.getDescription(context)
    }

    companion object {
        private const val PRIMARY_VOLUME = "primary"
    }
}
