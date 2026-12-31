package com.pfragman.fliplauncher.data

/**
 * Which apps the app list leaves out. An entry is hidden, not its package: Clock's Timer can go
 * while its Alarm stays. Favorites and keys keep opening a hidden app.
 */
object HiddenApps {
    fun visible(apps: List<LaunchableApp>, hiddenKeys: Set<String>): List<LaunchableApp> {
        return if (hiddenKeys.isEmpty()) apps else apps.filterNot { it.componentKey in hiddenKeys }
    }

    /** Only apps that are still installed, so a removed one never shows as a dead line. */
    fun hidden(apps: List<LaunchableApp>, hiddenKeys: Set<String>): List<LaunchableApp> {
        return if (hiddenKeys.isEmpty()) emptyList() else apps.filter { it.componentKey in hiddenKeys }
    }
}
