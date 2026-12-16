package com.pfragman.fliplauncher.icons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.Bitmap
import android.os.Build
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.AppChanges
import com.pfragman.fliplauncher.data.AppRepository
import com.pfragman.fliplauncher.data.IconSettings
import org.xmlpull.v1.XmlPullParser
import java.io.Closeable
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class IconPackInfo(val packageName: String, val label: String)

/**
 * Finds installed icon packs and reads them. An icon pack is an ordinary app that answers one of
 * the theme intents below and carries an appfilter.xml plus drawables; there is no system API for
 * them, so this uses only PackageManager and the pack's Resources.
 * Two packs are built into the launcher: [RETRO] and [RETRO_BUTTONS], the same pixel-art icons
 * without and with a grey button behind every icon.
 */
object IconPacks {
    const val RETRO = "builtin.retro"
    const val RETRO_BUTTONS = "builtin.retro.buttons"

    /** The user's own pack, unpacked from a .zip; see [CustomIconPack]. */
    const val CUSTOM = "custom.file"

    /** Where a pack's files are: another app's resources, or for a built-in pack the launcher's own. */
    private class Source(val resources: Resources, val resourcePackage: String, val builtIn: Boolean) {
        val filterFile = if (builtIn) "retro_appfilter" else "appfilter"
        val listFile = if (builtIn) "retro_drawable" else "drawable"
    }

    /** The intents the common pack formats (ADW, Nova, Apex, GO, Atom...) answer. */
    private val THEME_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "org.adw.launcher.icons.ACTION_PICK_ICON",
        "com.novalauncher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.anddoes.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.fede.launcher.THEME_ICONPACK",
        "com.dlto.atom.launcher.THEME"
    )

    /** The parsed appfilter of one pack; [filter] is null when the pack could not be read. */
    private class Loaded(val packageName: String, val filter: IconPackFilter?, val appPackages: Set<String>)

    /** How much of the grey button a "Retro buttons" icon fills. */
    private const val RETRO_BUTTON_SCALE = "0.72"

    private val loadLock = Any()
    private val usedPacks = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var loaded: Loaded? = null

    @Volatile
    private var installed: List<IconPackInfo>? = null

    init {
        AppChanges.addListener { packageName ->
            installed = null
            val current = loaded
            // A new or updated pack is read again; a newly installed app may have an icon that was filtered out.
            if (current != null && (packageName == null || packageName == current.packageName || packageName !in current.appPackages)) {
                loaded = null
            }
        }
    }

    /** The built-in packs, then installed ones by name. Asks the package manager once, then answers from memory until an app changes. */
    fun installed(context: Context): List<IconPackInfo> {
        AppChanges.watch(context)
        installed?.let { return it }
        val packageManager = context.packageManager
        val packs = THEME_ACTIONS
            .flatMap { queryActivities(packageManager, Intent(it)) }
            .mapNotNull { it.activityInfo?.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { IconPackInfo(it.packageName, runCatching { it.loadLabel(packageManager).toString() }.getOrDefault(it.packageName)) }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
        val all = listOf(
            IconPackInfo(RETRO, context.getString(R.string.icon_pack_retro)),
            IconPackInfo(RETRO_BUTTONS, context.getString(R.string.icon_pack_retro_buttons))
        ) + listOfNotNull(customPack(context)) + packs
        installed = all
        return all
    }

    private fun customPack(context: Context): IconPackInfo? {
        if (!CustomIconPack.exists(context)) {
            return null
        }
        return IconPackInfo(CUSTOM, IconSettings(context).customPackName ?: context.getString(R.string.settings_icon_pack_custom))
    }

    /** The user loaded another pack file: forget what was read from the old one. */
    fun customPackChanged() {
        installed = null
        if (loaded?.packageName == CUSTOM) {
            loaded = null
        }
    }

    /** The installed packs if they are already known; never touches the package manager. */
    fun installedIfKnown(): List<IconPackInfo>? = installed

    /** For picking a single icon: the two built-in packs hold the same icons, so one of them is enough. */
    fun forPicking(packs: List<IconPackInfo>): List<IconPackInfo> = packs.filter { it.packageName != RETRO_BUTTONS }

    private fun queryActivities(packageManager: PackageManager, intent: Intent) = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
    }.getOrDefault(emptyList())

    /**
     * The pack's appfilter, kept in memory for the one pack in use and cut down to installed apps.
     * Null when the pack is gone or has no appfilter. Reading a big pack takes a moment, so the
     * first call should come from a background thread; later calls return at once.
     */
    fun filter(context: Context, packageName: String): IconPackFilter? {
        AppChanges.watch(context)
        loaded?.takeIf { it.packageName == packageName }?.let { return it.filter }
        synchronized(loadLock) {
            loaded?.takeIf { it.packageName == packageName }?.let { return it.filter }
            val appPackages = AppRepository().getLaunchableApps(context).mapTo(HashSet()) { it.packageName }
            val filter = readFilter(context, packageName) { it in appPackages }
            loaded = Loaded(packageName, filter, appPackages)
            return filter
        }
    }

    /** The drawable the pack in use gives an app, when that pack is already in memory. */
    fun mappedDrawableIfLoaded(packageName: String, componentKey: String): String? {
        return loaded?.takeIf { it.packageName == packageName }?.filter?.drawableFor(componentKey)
    }

    private fun readFilter(context: Context, packageName: String, wantsPackage: (String) -> Boolean): IconPackFilter? {
        if (packageName == CUSTOM) {
            val custom = IconPackFilter.Builder(wantsPackage)
            return if (CustomIconPack.feed(context, custom, wantsPackage)) custom.build() else null
        }
        val source = sourceOf(context, packageName) ?: return null
        val builder = IconPackFilter.Builder(wantsPackage)
        if (!readXml(source, source.filterFile, builder::add)) {
            return null
        }
        if (packageName == RETRO_BUTTONS) {
            builder.add("iconback", mapOf("img1" to "retro_tile"))
            builder.add("scale", mapOf("factor" to RETRO_BUTTON_SCALE))
            builder.framePackIcons()
        }
        return builder.build()
    }

    /**
     * Every icon the pack offers, for the picker: its drawable.xml list, or else what appfilter
     * names. Names without a drawable behind them are dropped. Slow on big packs; call off the main thread.
     */
    fun drawableNames(context: Context, packageName: String): List<String> {
        if (packageName == CUSTOM) {
            return CustomIconPack.names(context)
        }
        val source = sourceOf(context, packageName) ?: return emptyList()
        val names = LinkedHashSet<String>()
        readXml(source, source.listFile) { tag, attributes ->
            if (tag == "item") attributes["drawable"]?.trim()?.takeIf { it.isNotEmpty() }?.let(names::add)
        }
        if (names.isEmpty()) {
            readFilter(context, packageName) { true }?.allDrawables()?.let(names::addAll)
        }
        return names.filter { drawableId(source, it) != 0 }
    }

    /** A pack icon by name as a [sizePx] square; null when the pack has no such drawable. */
    fun loadIcon(context: Context, packageName: String, name: String, sizePx: Int): Bitmap? {
        if (packageName == CUSTOM) {
            return runCatching { CustomIconPack.load(context, name, sizePx) }.getOrNull()?.also { usedPacks.add(packageName) }
        }
        val source = sourceOf(context, packageName) ?: return null
        val id = drawableId(source, name)
        if (id == 0) {
            return null
        }
        usedPacks.add(packageName)
        return runCatching {
            if (source.builtIn) {
                IconBitmaps.pixelArt(source.resources, id, sizePx)
            } else {
                // From the density that suits the size, so the icon is scaled down, not up.
                ResourcesCompat.getDrawableForDensity(source.resources, id, IconDensity.forSize(sizePx), null)
                    ?.let { IconBitmaps.fromDrawable(it, sizePx) }
            }
        }.getOrNull()
    }

    /** True when icons from this pack may sit in the icon cache. */
    fun isInUse(packageName: String): Boolean = packageName in usedPacks

    fun anyInUse(): Boolean = usedPacks.isNotEmpty()

    // Not kept: the system hands out the same Resources while they are in use and lets the APK close afterwards.
    private fun sourceOf(context: Context, packageName: String): Source? {
        if (packageName == RETRO || packageName == RETRO_BUTTONS) {
            return Source(context.resources, context.packageName, builtIn = true)
        }
        return runCatching { context.packageManager.getResourcesForApplication(packageName) }.getOrNull()
            ?.let { Source(it, packageName, builtIn = false) }
    }

    private fun drawableId(source: Source, name: String): Int {
        val id = source.resources.getIdentifier(name, "drawable", source.resourcePackage)
        return if (id != 0) id else source.resources.getIdentifier(name, "mipmap", source.resourcePackage)
    }

    /**
     * Feeds every element of the pack's [name].xml to [onElement]. Packs keep the file in res/xml,
     * res/raw or assets. False when there is no such file; a file that breaks halfway keeps what was read.
     */
    private fun readXml(source: Source, name: String, onElement: (String, Map<String, String>) -> Unit): Boolean {
        val (parser, file) = openXml(source.resources, source.resourcePackage, name) ?: return false
        try {
            readElements(parser, onElement)
        } finally {
            runCatching { file.close() }
        }
        return true
    }

    /** Hand-written pack files are often slightly broken; a file that breaks halfway keeps what was read. */
    internal fun readElements(parser: XmlPullParser, onElement: (String, Map<String, String>) -> Unit) {
        try {
            while (true) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> onElement(parser.name, attributesOf(parser))
                    XmlPullParser.END_DOCUMENT -> break
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun openXml(resources: Resources, packageName: String, name: String): Pair<XmlPullParser, Closeable>? {
        val xmlId = resources.getIdentifier(name, "xml", packageName)
        if (xmlId != 0) {
            runCatching { resources.getXml(xmlId) }.getOrNull()?.let { parser: XmlResourceParser ->
                return parser to Closeable { parser.close() }
            }
        }
        val rawId = resources.getIdentifier(name, "raw", packageName)
        val stream = runCatching {
            if (rawId != 0) resources.openRawResource(rawId) else resources.assets.open("$name.xml")
        }.getOrNull() ?: return null
        return runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(stream, null)
            parser to (stream as Closeable)
        }.getOrElse {
            runCatching { stream.close() }
            null
        }
    }

    private fun attributesOf(parser: XmlPullParser): Map<String, String> {
        val count = parser.attributeCount
        val attributes = HashMap<String, String>(count * 2)
        for (index in 0 until count) {
            attributes[parser.getAttributeName(index)] = parser.getAttributeValue(index)
        }
        return attributes
    }
}
