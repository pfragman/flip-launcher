package com.pfragman.fliplauncher.wallpaper

import android.content.Context
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns

/** Human-readable names for picked documents and folders, shown in Settings and the folder list. */
class WallpaperSourceLabeler(private val context: Context) {
    private val contentResolver = context.contentResolver
    private val scanner = WallpaperFolderScanner(contentResolver)

    fun imageName(uri: Uri): String {
        val name = runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
        return name ?: uri.lastPathSegment ?: ""
    }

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
