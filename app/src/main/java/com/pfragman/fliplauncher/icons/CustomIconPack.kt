package com.pfragman.fliplauncher.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Xml
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Which entries of a pack .zip are icons, and what they are called. Pure, so it can be unit tested. */
object CustomIconNames {
    private val IMAGE_TYPES = setOf("png", "webp", "jpg", "jpeg")
    private val SAFE_NAME = Regex("[A-Za-z0-9._-]+")

    /**
     * The icon name of a zip entry: its file name without folders and without the picture
     * extension, such as "com.whatsapp" for "icons/com.whatsapp.png". Null for anything else.
     */
    fun iconName(entryPath: String): String? {
        val file = fileName(entryPath)
        val dot = file.lastIndexOf('.')
        if (dot <= 0 || file.substring(dot + 1).lowercase() !in IMAGE_TYPES) {
            return null
        }
        return file.substring(0, dot).takeIf { SAFE_NAME.matches(it) && !it.startsWith(".") }
    }

    fun isFilter(entryPath: String): Boolean = fileName(entryPath).equals("appfilter.xml", ignoreCase = true)

    private fun fileName(entryPath: String): String = entryPath.replace('\\', '/').substringAfterLast('/')
}

/**
 * The user's own icon pack. Its pictures are unpacked once from a .zip into app storage, so no
 * lasting access to the file is kept. A picture named after an app's package is that app's icon;
 * an appfilter.xml in the zip, in the usual icon pack format, can map apps to pictures as well.
 */
object CustomIconPack {
    private const val DIR = "icon_pack"
    private const val INCOMING_DIR = "icon_pack_incoming"
    private const val FILTER_FILE = "appfilter.xml"
    private const val MAX_ICONS = 4000
    private const val MAX_ENTRY_BYTES = 4L * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 96L * 1024 * 1024

    fun exists(context: Context): Boolean = names(context).isNotEmpty()

    /** The icon names, sorted. */
    fun names(context: Context): List<String> {
        return directory(context).list()?.filter { it != FILTER_FILE }?.sorted().orEmpty()
    }

    /**
     * Unpacks the zip and replaces the pack with it. False, with the old pack untouched, when the
     * zip holds no usable picture. Slow; call off the main thread.
     */
    fun import(context: Context, zip: InputStream): Boolean {
        val incoming = File(context.filesDir, INCOMING_DIR)
        incoming.deleteRecursively()
        incoming.mkdirs()
        val icons = runCatching { unpack(zip, incoming) }.getOrDefault(0)
        if (icons == 0) {
            incoming.deleteRecursively()
            return false
        }
        val target = directory(context)
        target.deleteRecursively()
        return incoming.renameTo(target)
    }

    private fun unpack(zip: InputStream, into: File): Int {
        var icons = 0
        var total = 0L
        ZipInputStream(zip.buffered()).use { entries ->
            while (true) {
                val entry = entries.nextEntry ?: break
                // Only the bare file name is used, so an entry cannot write outside the folder.
                val name = when {
                    entry.isDirectory -> null
                    CustomIconNames.isFilter(entry.name) -> FILTER_FILE
                    icons < MAX_ICONS -> CustomIconNames.iconName(entry.name)
                    else -> null
                }
                val target = name?.let { File(into, it) }?.takeIf { !it.exists() } ?: continue
                val written = copyLimited(entries, target)
                if (written == null) {
                    target.delete()
                    continue
                }
                total += written
                if (total > MAX_TOTAL_BYTES) {
                    target.delete()
                    break
                }
                if (name != FILTER_FILE) {
                    icons++
                }
            }
        }
        return icons
    }

    /** Bytes written, or null when the entry is too big. */
    private fun copyLimited(input: InputStream, target: File): Long? {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        target.outputStream().use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) {
                    return total
                }
                total += read
                if (total > MAX_ENTRY_BYTES) {
                    return null
                }
                output.write(buffer, 0, read)
            }
        }
    }

    /**
     * Feeds the pack to [builder]: first what its appfilter.xml says, then every picture named
     * after a package that [wantsPackage]. The first entry for an app wins. False when there is no pack.
     */
    fun feed(context: Context, builder: IconPackFilter.Builder, wantsPackage: (String) -> Boolean): Boolean {
        val names = names(context)
        if (names.isEmpty()) {
            return false
        }
        val filterFile = File(directory(context), FILTER_FILE)
        if (filterFile.isFile) {
            runCatching {
                filterFile.inputStream().use { stream ->
                    val parser = Xml.newPullParser()
                    parser.setInput(stream, null)
                    IconPacks.readElements(parser, builder::add)
                }
            }
        }
        names.filter(wantsPackage).forEach { name ->
            builder.add("item", mapOf("component" to "ComponentInfo{$name/*}", "drawable" to name))
        }
        return true
    }

    /** One picture of the pack as a [sizePx] square; null when there is no such picture. */
    fun load(context: Context, name: String, sizePx: Int): Bitmap? {
        if (CustomIconNames.iconName("$name.png") != name) {
            return null
        }
        val file = File(directory(context), name).takeIf { it.isFile } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null
        }
        // Read a big picture at a fraction of its size, then scale the last bit.
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= sizePx && bounds.outHeight / (sample * 2) >= sizePx) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        // Small pixel art is enlarged with hard edges, anything else smoothly.
        val smooth = decoded.width > sizePx || decoded.width > PIXEL_ART_MAX
        return if (decoded.width == sizePx && decoded.height == sizePx) decoded else Bitmap.createScaledBitmap(decoded, sizePx, sizePx, smooth)
    }

    private const val PIXEL_ART_MAX = 48

    private fun directory(context: Context): File = File(context.filesDir, DIR)
}
