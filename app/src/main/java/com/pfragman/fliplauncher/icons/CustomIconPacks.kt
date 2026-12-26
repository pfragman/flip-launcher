package com.pfragman.fliplauncher.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Xml
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.IconSettings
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
 * The user's own icon packs, any number of them, each named by an id that starts with [PREFIX].
 * A pack's pictures are unpacked once from a .zip into app storage, so no
 * lasting access to the file is kept. A picture named after an app's package is that app's icon;
 * an appfilter.xml in the zip, in the usual icon pack format, can map apps to pictures as well.
 */
object CustomIconPacks {
    /** The id of the first pack, from when there could be only one; later ones add a number. */
    private const val PREFIX = "custom.file"
    private const val DIR = "icon_pack"
    private const val INCOMING_DIR = "icon_pack_incoming"
    private const val FILTER_FILE = "appfilter.xml"
    private const val MAX_ICONS = 4000
    private const val MAX_ENTRY_BYTES = 4L * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 96L * 1024 * 1024

    fun isCustom(packId: String): Boolean = packId == PREFIX || packId.startsWith("$PREFIX.")

    /** The packs there are, oldest first, with the names of their files. */
    fun all(context: Context): List<IconPackInfo> {
        val names = IconSettings(context)
        val ids = context.filesDir.list().orEmpty().mapNotNull(::idOfDirectory).sortedBy(::number)
        return ids.filter { names(context, it).isNotEmpty() }
            .map { IconPackInfo(it, names.customPackName(it) ?: context.getString(R.string.settings_icon_pack_custom)) }
    }

    private fun idOfDirectory(name: String): String? = when {
        name == DIR -> PREFIX
        name.startsWith("${DIR}_") -> name.removePrefix("${DIR}_").toIntOrNull()?.let { "$PREFIX.$it" }
        else -> null
    }

    private fun number(packId: String): Int = packId.removePrefix(PREFIX).removePrefix(".").toIntOrNull() ?: 0

    /** Deletes the unpacked pictures; the user's .zip is not touched. Icons picked from it fall back by themselves. */
    fun remove(context: Context, packId: String) {
        directory(context, packId).deleteRecursively()
        IconSettings(context).setCustomPackName(packId, null)
    }

    /** The icon names, sorted. */
    fun names(context: Context, packId: String): List<String> {
        return directory(context, packId).list()?.filter { it != FILTER_FILE }?.sorted().orEmpty()
    }

    /**
     * Unpacks the zip as a pack called [label] and returns its id. A pack of the same name is
     * replaced, so a changed .zip can be loaded again. Null, with nothing changed, when the
     * zip holds no usable picture. Slow; call off the main thread.
     */
    fun import(context: Context, zip: InputStream, label: String?): String? {
        val incoming = File(context.filesDir, INCOMING_DIR)
        incoming.deleteRecursively()
        incoming.mkdirs()
        val icons = runCatching { unpack(zip, incoming) }.getOrDefault(0)
        if (icons == 0) {
            incoming.deleteRecursively()
            return null
        }
        val packs = all(context)
        val packId = packs.firstOrNull { label != null && it.label == label }?.packageName
            ?: if (packs.isEmpty()) PREFIX else "$PREFIX.${packs.maxOf { number(it.packageName) } + 1}"
        val target = directory(context, packId)
        target.deleteRecursively()
        if (!incoming.renameTo(target)) {
            return null
        }
        IconSettings(context).setCustomPackName(packId, label)
        return packId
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
    fun feed(context: Context, packId: String, builder: IconPackFilter.Builder, wantsPackage: (String) -> Boolean): Boolean {
        val names = names(context, packId)
        if (names.isEmpty()) {
            return false
        }
        val filterFile = File(directory(context, packId), FILTER_FILE)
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
    fun load(context: Context, packId: String, name: String, sizePx: Int): Bitmap? {
        if (CustomIconNames.iconName("$name.png") != name) {
            return null
        }
        val file = File(directory(context, packId), name).takeIf { it.isFile } ?: return null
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

    private fun directory(context: Context, packId: String): File {
        val number = number(packId)
        return File(context.filesDir, if (number == 0) DIR else "${DIR}_$number")
    }
}
