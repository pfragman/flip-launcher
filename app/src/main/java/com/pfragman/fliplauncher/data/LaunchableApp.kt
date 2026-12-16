package com.pfragman.fliplauncher.data

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val className: String
) {
    /** Identifies this exact entry; one package can have several (Clock: Alarm, Timer, Stopwatch). */
    val componentKey: String get() = "$packageName/$className"
}
