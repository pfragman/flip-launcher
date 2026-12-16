package com.pfragman.fliplauncher.wallpaper

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

/** One entry inside a folder of a storage granted with ACTION_OPEN_DOCUMENT_TREE. */
data class FolderEntry(val documentId: String, val name: String, val mimeType: String) {
    val isImage: Boolean get() = mimeType.startsWith("image/")
    val isFolder: Boolean get() = mimeType == Document.MIME_TYPE_DIR
}

/** Reads folder contents inside a granted storage; only ever the folder it is asked about. */
class WallpaperFolderScanner(private val contentResolver: ContentResolver) {

    fun listImages(folder: WallpaperSource.Folder): List<Uri> {
        val documentId = folder.folderDocumentId ?: return emptyList()
        return listChildren(folder.treeUri, documentId)
            .filter { it.isImage }
            .map { DocumentsContract.buildDocumentUriUsingTree(folder.treeUri, it.documentId) }
    }

    /** Everything directly inside [documentId], sorted by name, hidden entries left out. */
    fun listChildren(treeUri: Uri, documentId: String): List<FolderEntry> {
        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        }.getOrNull() ?: return emptyList()
        val cursor = runCatching {
            contentResolver.query(childrenUri, PROJECTION, null, null, null)
        }.getOrNull() ?: return emptyList()

        val found = ArrayList<FolderEntry>()
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(2) ?: ""
                if (!name.startsWith(".")) {
                    found.add(FolderEntry(id, name, it.getString(1) ?: ""))
                }
            }
        }
        return found.sortedBy { it.name.lowercase() }
    }

    /** The provider's own name for a folder, e.g. "SD card" for the top of the card. */
    fun displayName(treeUri: Uri, documentId: String): String? {
        val uri = runCatching { DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId) }.getOrNull()
            ?: return null
        return runCatching {
            contentResolver.query(uri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
    }

    companion object {
        private val PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME
        )
    }
}
