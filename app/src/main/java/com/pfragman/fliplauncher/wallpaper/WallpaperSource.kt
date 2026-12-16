package com.pfragman.fliplauncher.wallpaper

import android.net.Uri
import android.provider.DocumentsContract

/** Where the launcher background comes from. Persisted as a mode string, a URI and a folder id. */
sealed class WallpaperSource {
    object None : WallpaperSource()
    data class SingleImage(val uri: Uri) : WallpaperSource()
    /** A folder inside the storage Android granted as [treeUri]; null [documentId] means its top folder. */
    data class Folder(val treeUri: Uri, val documentId: String? = null) : WallpaperSource() {
        val folderDocumentId: String?
            get() = documentId ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
    }

    val uriOrNull: Uri?
        get() = when (this) {
            None -> null
            is SingleImage -> uri
            is Folder -> treeUri
        }

    companion object {
        const val MODE_NONE = "none"
        const val MODE_IMAGE = "image"
        const val MODE_FOLDER = "folder"

        fun fromPersisted(mode: String?, uriString: String?, folderDocumentId: String? = null): WallpaperSource {
            val uri = uriString?.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: return None
            return when (mode) {
                MODE_IMAGE -> SingleImage(uri)
                MODE_FOLDER -> Folder(uri, folderDocumentId)
                else -> None
            }
        }

        fun modeOf(source: WallpaperSource): String = when (source) {
            None -> MODE_NONE
            is SingleImage -> MODE_IMAGE
            is Folder -> MODE_FOLDER
        }
    }
}
