package com.pfragman.fliplauncher.icons

/**
 * What an icon pack's appfilter.xml says: which drawable replaces which app's icon, and how to
 * dress the icons it has no drawable for (a background, a cut-out mask, an overlay and a scale).
 * Pure, so it can be unit tested; [Builder] is fed one XML element at a time.
 */
class IconPackFilter private constructor(
    private val icons: Map<String, String>,
    private val calendars: Map<String, String>,
    private val backs: List<String>,
    val mask: String?,
    val upon: String?,
    val scale: Float,
    /** True when the pack's own icons sit on its background too, not only the icons it lacks. */
    val framesPackIcons: Boolean
) {
    /** True when the pack can restyle an icon it has no drawable for. */
    val shapesOtherIcons: Boolean
        get() = backs.isNotEmpty() || mask != null || upon != null || scale != 1f

    /**
     * Drawable names to try for an app, best first. A calendar app gets today's dated icon
     * (prefix + day of month) ahead of its plain one; [dayOfMonth] is only asked for such apps.
     */
    fun drawablesFor(componentKey: String, dayOfMonth: () -> Int): List<String> {
        val themed = lookUp(icons, componentKey)
        val prefix = lookUp(calendars, componentKey) ?: return listOfNotNull(themed)
        return listOfNotNull(prefix + dayOfMonth(), themed)
    }

    /** The pack's plain drawable for an app, ignoring dated calendar icons. */
    fun drawableFor(componentKey: String): String? = lookUp(icons, componentKey)

    /** An entry for the exact activity wins over one for the whole app, written "package/\*". */
    private fun lookUp(entries: Map<String, String>, componentKey: String): String? {
        return entries[componentKey] ?: entries[componentKey.substringBefore('/') + "/*"]
    }

    /** Packs may ship several backgrounds; an app always gets the same one. */
    fun backFor(componentKey: String): String? {
        if (backs.isEmpty()) {
            return null
        }
        return backs[componentKey.hashCode().mod(backs.size)]
    }

    fun allDrawables(): List<String> = icons.values.distinct()

    /** [wantsPackage] keeps the map small: big packs list thousands of apps that are not installed. */
    class Builder(private val wantsPackage: (String) -> Boolean = { true }) {
        private val icons = HashMap<String, String>()
        private val calendars = HashMap<String, String>()
        private val backs = ArrayList<String>()
        private var mask: String? = null
        private var upon: String? = null
        private var scale = 1f
        private var framesPackIcons = false

        fun framePackIcons() {
            framesPackIcons = true
        }

        fun add(tag: String, attributes: Map<String, String>) {
            when (tag) {
                "item" -> addComponent(icons, attributes, "drawable")
                "calendar" -> addComponent(calendars, attributes, "prefix")
                "iconback" -> backs.addAll(images(attributes))
                "iconmask" -> mask = mask ?: images(attributes).firstOrNull()
                "iconupon" -> upon = upon ?: images(attributes).firstOrNull()
                "scale" -> attributes["factor"]?.trim()?.toFloatOrNull()?.takeIf { it > 0f }?.let {
                    scale = it.coerceIn(MIN_SCALE, MAX_SCALE)
                }
            }
        }

        fun build() = IconPackFilter(icons, calendars, backs, mask, upon, scale, framesPackIcons)

        /** The first entry for a component wins, as in other launchers. */
        private fun addComponent(target: MutableMap<String, String>, attributes: Map<String, String>, valueName: String) {
            val key = ComponentKeys.parse(attributes["component"]) ?: return
            val value = attributes[valueName]?.trim()?.takeIf { it.isNotEmpty() } ?: return
            if (key !in target && wantsPackage(key.substringBefore('/'))) {
                target[key] = value
            }
        }

        /** img1, img2, ... in order. */
        private fun images(attributes: Map<String, String>): List<String> {
            return attributes.entries
                .filter { it.key.startsWith("img") && it.value.isNotBlank() }
                .sortedBy { it.key.removePrefix("img").toIntOrNull() ?: Int.MAX_VALUE }
                .map { it.value.trim() }
        }
    }

    private companion object {
        const val MIN_SCALE = 0.3f
        const val MAX_SCALE = 1.5f
    }
}

object ComponentKeys {
    /**
     * "ComponentInfo{package/class}" as "package/class", the same form as LaunchableApp.componentKey.
     * A class written as ".Main" is completed with the package. Placeholders such as ":BROWSER" give null.
     */
    fun parse(raw: String?): String? {
        val inner = raw?.trim()?.removePrefix("ComponentInfo{")?.removeSuffix("}") ?: return null
        val slash = inner.indexOf('/')
        if (slash <= 0 || slash == inner.lastIndex) {
            return null
        }
        val packageName = inner.substring(0, slash).trim()
        val className = inner.substring(slash + 1).trim()
        if (packageName.startsWith(":") || packageName.isEmpty() || className.isEmpty()) {
            return null
        }
        return packageName + "/" + if (className.startsWith(".")) packageName + className else className
    }
}

/** An icon the user picked for one app: a drawable of an installed pack. */
data class IconOverride(val packPackage: String, val drawable: String) {
    fun encode(): String = "$packPackage/$drawable"

    companion object {
        fun decode(stored: String?): IconOverride? {
            val slash = stored?.indexOf('/') ?: return null
            if (slash <= 0 || slash == stored.lastIndex) {
                return null
            }
            return IconOverride(stored.substring(0, slash), stored.substring(slash + 1))
        }
    }
}

object IconDensity {
    private val BUCKETS = intArrayOf(160, 240, 320, 480, 640)
    private const val ICON_DP = 48

    /** The screen density whose 48 dp launcher icon is at least [sizePx] wide, so the icon is scaled down, not up. */
    fun forSize(sizePx: Int): Int {
        return BUCKETS.firstOrNull { ICON_DP * it / 160 >= sizePx } ?: BUCKETS.last()
    }
}
