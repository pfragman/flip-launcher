package com.pfragman.fliplauncher.data

import android.content.Context
import android.net.Uri
import com.pfragman.fliplauncher.clock.ClockSettings
import com.pfragman.fliplauncher.clock.ClockTypefaces
import com.pfragman.fliplauncher.clock.TimeFormat
import com.pfragman.fliplauncher.ui.ModifierKeyMap
import com.pfragman.fliplauncher.ui.TimerMinutes
import com.pfragman.fliplauncher.wallpaper.WallpaperFit
import com.pfragman.fliplauncher.wallpaper.WallpaperOptions
import com.pfragman.fliplauncher.wallpaper.WallpaperOrder
import com.pfragman.fliplauncher.wallpaper.WallpaperSource

class SettingsRepository(context: Context) {
    private val sharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getAppDrawerShowIcons(): Boolean {
        return sharedPreferences.getBoolean(KEY_APP_DRAWER_SHOW_ICONS, true)
    }

    fun setAppDrawerShowIcons(showIcons: Boolean) {
        sharedPreferences.edit()
            .putBoolean(KEY_APP_DRAWER_SHOW_ICONS, showIcons)
            .apply()
    }

    /** Length of the last timer started from the quick settings page. */
    fun getTimerMinutes(): Int = sharedPreferences.getInt(KEY_TIMER_MINUTES, TimerMinutes.DEFAULT)

    fun setTimerMinutes(minutes: Int) {
        sharedPreferences.edit()
            .putInt(KEY_TIMER_MINUTES, minutes)
            .apply()
    }

    /** The user cleared the card that offers to allow notification access. */
    fun isAccessOfferCleared(): Boolean = sharedPreferences.getBoolean(KEY_ACCESS_OFFER_CLEARED, false)

    fun setAccessOfferCleared(cleared: Boolean) {
        sharedPreferences.edit()
            .putBoolean(KEY_ACCESS_OFFER_CLEARED, cleared)
            .apply()
    }

    fun getFavoritesOptions(): FavoritesOptions {
        val defaults = FavoritesOptions()
        return FavoritesOptions(
            columns = sharedPreferences.getInt(KEY_FAVORITES_COLUMNS, defaults.columns).coerceIn(FavoritesOptions.COLUMN_CHOICES),
            rows = sharedPreferences.getInt(KEY_FAVORITES_ROWS, defaults.rows).coerceIn(FavoritesOptions.ROW_CHOICES),
            showNames = sharedPreferences.getBoolean(KEY_FAVORITES_SHOW_NAMES, defaults.showNames),
            showKeys = sharedPreferences.getBoolean(KEY_FAVORITES_SHOW_KEYS, defaults.showKeys)
        )
    }

    fun setFavoritesOptions(options: FavoritesOptions) {
        sharedPreferences.edit()
            .putInt(KEY_FAVORITES_COLUMNS, options.columns)
            .putInt(KEY_FAVORITES_ROWS, options.rows)
            .putBoolean(KEY_FAVORITES_SHOW_NAMES, options.showNames)
            .putBoolean(KEY_FAVORITES_SHOW_KEYS, options.showKeys)
            .apply()
    }

    fun getModifierKeyMap(): ModifierKeyMap {
        return ModifierKeyMap(
            left = keyCodeOrNull(KEY_MODIFIER_KEY_LEFT),
            right = keyCodeOrNull(KEY_MODIFIER_KEY_RIGHT),
            center = keyCodeOrNull(KEY_MODIFIER_KEY_CENTER)
        )
    }

    fun setModifierKeyMap(map: ModifierKeyMap) {
        sharedPreferences.edit()
            .putInt(KEY_MODIFIER_KEY_LEFT, map.left ?: NO_KEY)
            .putInt(KEY_MODIFIER_KEY_RIGHT, map.right ?: NO_KEY)
            .putInt(KEY_MODIFIER_KEY_CENTER, map.center ?: NO_KEY)
            .apply()
    }

    private fun keyCodeOrNull(key: String): Int? = sharedPreferences.getInt(key, NO_KEY).takeIf { it != NO_KEY }

    fun getWallpaperOptions(): WallpaperOptions {
        val defaults = WallpaperOptions()
        return WallpaperOptions(
            intervalMinutes = sharedPreferences.getInt(KEY_WALLPAPER_INTERVAL_MINUTES, defaults.intervalMinutes),
            order = enumOrDefault(sharedPreferences.getString(KEY_WALLPAPER_ORDER, null), defaults.order),
            fit = enumOrDefault(sharedPreferences.getString(KEY_WALLPAPER_FIT, null), defaults.fit),
            dimPercent = sharedPreferences.getInt(KEY_WALLPAPER_DIM_PERCENT, NOT_SET).takeIf { it != NOT_SET }
                ?: WallpaperOptions.dimPercentOfLegacy(sharedPreferences.getString(KEY_WALLPAPER_DIM, null))
                ?: defaults.dimPercent
        )
    }

    fun setWallpaperOptions(options: WallpaperOptions) {
        sharedPreferences.edit()
            .putInt(KEY_WALLPAPER_INTERVAL_MINUTES, options.intervalMinutes)
            .putString(KEY_WALLPAPER_ORDER, options.order.name)
            .putString(KEY_WALLPAPER_FIT, options.fit.name)
            .putInt(KEY_WALLPAPER_DIM_PERCENT, options.dimPercent)
            .apply()
    }

    fun getWallpaperSource(): WallpaperSource {
        return WallpaperSource.fromPersisted(
            sharedPreferences.getString(KEY_WALLPAPER_MODE, null),
            sharedPreferences.getString(KEY_WALLPAPER_URI, null),
            sharedPreferences.getString(KEY_WALLPAPER_FOLDER_DOCUMENT, null)
        )
    }

    /** Changing the source also forgets the current rotation position so the new source starts fresh. */
    fun setWallpaperSource(source: WallpaperSource) {
        sharedPreferences.edit()
            .putString(KEY_WALLPAPER_MODE, WallpaperSource.modeOf(source))
            .putString(KEY_WALLPAPER_URI, source.uriOrNull?.toString())
            .putString(KEY_WALLPAPER_FOLDER_DOCUMENT, (source as? WallpaperSource.Folder)?.documentId)
            .remove(KEY_WALLPAPER_CURRENT_URI)
            .remove(KEY_WALLPAPER_LAST_CHANGE_MS)
            .remove(KEY_WALLPAPER_UPCOMING_URI)
            .apply()
    }

    /** What the launcher last set as the phone's wallpaper, so it is only written again when it changes. */
    fun getWallpaperAppliedKey(): String? = sharedPreferences.getString(KEY_WALLPAPER_APPLIED, null)

    fun setWallpaperAppliedKey(key: String?) {
        sharedPreferences.edit().putString(KEY_WALLPAPER_APPLIED, key).apply()
    }

    fun getWallpaperCurrentUri(): Uri? {
        return sharedPreferences.getString(KEY_WALLPAPER_CURRENT_URI, null)?.let(Uri::parse)
    }

    fun getWallpaperLastChangeMs(): Long {
        return sharedPreferences.getLong(KEY_WALLPAPER_LAST_CHANGE_MS, 0L)
    }

    fun setWallpaperCurrent(uri: Uri, changedAtMs: Long) {
        sharedPreferences.edit()
            .putString(KEY_WALLPAPER_CURRENT_URI, uri.toString())
            .putLong(KEY_WALLPAPER_LAST_CHANGE_MS, changedAtMs)
            .apply()
    }

    /** The folder picture chosen to come next, so it can be made ready before it is needed. */
    fun getWallpaperUpcomingUri(): Uri? {
        return sharedPreferences.getString(KEY_WALLPAPER_UPCOMING_URI, null)?.let(Uri::parse)
    }

    fun setWallpaperUpcomingUri(uri: Uri?) {
        sharedPreferences.edit().putString(KEY_WALLPAPER_UPCOMING_URI, uri?.toString()).apply()
    }

    fun getClockSettings(): ClockSettings {
        val defaults = ClockSettings()
        return ClockSettings(
            enabled = sharedPreferences.getBoolean(KEY_CLOCK_ENABLED, defaults.enabled),
            timeSp = sharedPreferences.getInt(KEY_CLOCK_TIME_SP, NOT_SET).takeIf { it != NOT_SET }
                ?: ClockSettings.timeSpOfLegacySize(sharedPreferences.getString(KEY_CLOCK_SIZE, null))
                ?: defaults.timeSp,
            timeFormat = enumOrDefault(sharedPreferences.getString(KEY_CLOCK_TIME_FORMAT, null), defaults.timeFormat),
            showDate = sharedPreferences.getBoolean(KEY_CLOCK_SHOW_DATE, defaults.showDate),
            fontFamily = sharedPreferences.getString(KEY_CLOCK_FONT_FAMILY, null) ?: ClockTypefaces.DEFAULT_FAMILY,
            customFontPath = sharedPreferences.getString(KEY_CLOCK_FONT_PATH, null)
        )
    }

    fun setClockSettings(settings: ClockSettings) {
        sharedPreferences.edit()
            .putBoolean(KEY_CLOCK_ENABLED, settings.enabled)
            .putInt(KEY_CLOCK_TIME_SP, settings.timeSp)
            .putString(KEY_CLOCK_TIME_FORMAT, settings.timeFormat.name)
            .putBoolean(KEY_CLOCK_SHOW_DATE, settings.showDate)
            .putString(KEY_CLOCK_FONT_FAMILY, settings.fontFamily)
            .putString(KEY_CLOCK_FONT_PATH, settings.customFontPath)
            .apply()
    }

    fun getClockFontDisplayName(): String? = sharedPreferences.getString(KEY_CLOCK_FONT_NAME, null)

    fun setClockFontDisplayName(name: String?) {
        sharedPreferences.edit().putString(KEY_CLOCK_FONT_NAME, name).apply()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        return enumValues<T>().firstOrNull { it.name == name } ?: default
    }

    companion object {
        private const val PREFS_NAME = "fliplauncher_prefs"
        private const val KEY_CLOCK_ENABLED = "clock_enabled"
        private const val NOT_SET = Int.MIN_VALUE

        // Read only: what versions with three clock sizes and four dim strengths stored.
        private const val KEY_CLOCK_SIZE = "clock_size"
        private const val KEY_CLOCK_TIME_SP = "clock_time_sp"
        private const val KEY_WALLPAPER_DIM_PERCENT = "wallpaper_dim_percent"
        private const val KEY_CLOCK_TIME_FORMAT = "clock_time_format"
        private const val KEY_CLOCK_SHOW_DATE = "clock_show_date"
        // "_v2" keys: the default changed to match the stock launcher, and values saved under the old default are dropped.
        private const val KEY_CLOCK_FONT_FAMILY = "clock_font_family_v2"
        private const val KEY_CLOCK_FONT_PATH = "clock_font_path"
        private const val KEY_CLOCK_FONT_NAME = "clock_font_name"
        private const val KEY_APP_DRAWER_SHOW_ICONS = "app_drawer_show_icons"
        private const val KEY_ACCESS_OFFER_CLEARED = "access_offer_cleared"
        private const val KEY_TIMER_MINUTES = "timer_minutes"
        private const val KEY_FAVORITES_COLUMNS = "favorites_columns"
        private const val KEY_FAVORITES_ROWS = "favorites_rows"
        private const val KEY_FAVORITES_SHOW_NAMES = "favorites_show_names"
        private const val KEY_FAVORITES_SHOW_KEYS = "favorites_show_keys"
        private const val KEY_MODIFIER_KEY_LEFT = "soft_key_left"
        private const val KEY_MODIFIER_KEY_RIGHT = "soft_key_right"
        private const val KEY_MODIFIER_KEY_CENTER = "soft_key_center"
        private const val NO_KEY = -1
        private const val KEY_WALLPAPER_INTERVAL_MINUTES = "wallpaper_interval_minutes"
        private const val KEY_WALLPAPER_ORDER = "wallpaper_order"
        private const val KEY_WALLPAPER_FIT = "wallpaper_fit"
        private const val KEY_WALLPAPER_DIM = "wallpaper_dim_v2"
        private const val KEY_WALLPAPER_MODE = "wallpaper_mode"
        private const val KEY_WALLPAPER_URI = "wallpaper_uri"
        private const val KEY_WALLPAPER_FOLDER_DOCUMENT = "wallpaper_folder_document"
        private const val KEY_WALLPAPER_CURRENT_URI = "wallpaper_current_uri"
        private const val KEY_WALLPAPER_APPLIED = "wallpaper_applied"
        private const val KEY_WALLPAPER_LAST_CHANGE_MS = "wallpaper_last_change_ms"
        private const val KEY_WALLPAPER_UPCOMING_URI = "wallpaper_upcoming_uri"
    }
}
