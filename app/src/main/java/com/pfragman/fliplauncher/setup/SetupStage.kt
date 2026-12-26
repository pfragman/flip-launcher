package com.pfragman.fliplauncher.setup

/** The screens of the first-start setup, in order. */
enum class SetupStage {
    /** Learns which key selects. */
    WELCOME,
    LEFT_KEY,
    RIGHT_KEY,

    /** The real pages open from a map of home, each with one thing to try. */
    LOOK_AROUND,

    /** Home screen and notification access. */
    ALLOW,
    ABOUT,
    CHEAT_SHEET;

    /** True while the next key pressed is the answer, whatever that key usually does. */
    val asksForKey: Boolean get() = this <= RIGHT_KEY

    fun next(): SetupStage? = entries.getOrNull(ordinal + 1)

    fun previous(): SetupStage? = entries.getOrNull(ordinal - 1)
}
