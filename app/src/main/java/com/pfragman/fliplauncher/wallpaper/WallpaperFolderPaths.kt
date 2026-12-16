package com.pfragman.fliplauncher.wallpaper

/** Pure path rules for the document ids of Android's storage provider, e.g. "839C-1916:DCIM/Camera". */
object WallpaperFolderPaths {

    /** Document ids from [rootId] down to [targetId], so Back can walk up one folder at a time. */
    fun ancestors(rootId: String, targetId: String?): List<String> {
        if (targetId == null || targetId == rootId) {
            return listOf(rootId)
        }
        if (!targetId.startsWith(rootId)) {
            return listOf(rootId, targetId)
        }
        val steps = mutableListOf(rootId)
        targetId.removePrefix(rootId).split('/').filter { it.isNotEmpty() }.forEach { segment ->
            steps.add(child(steps.last(), segment))
        }
        return steps
    }

    /** The folder's own name: the last path segment, or the volume part for a storage's top folder. */
    fun lastSegment(documentId: String): String {
        val path = documentId.substringAfter(':', documentId).trimEnd('/')
        return path.substringAfterLast('/').ifBlank { documentId.substringBefore(':') }
    }

    private fun child(parentId: String, segment: String): String {
        return if (parentId.endsWith(':') || parentId.endsWith('/')) parentId + segment else "$parentId/$segment"
    }
}
