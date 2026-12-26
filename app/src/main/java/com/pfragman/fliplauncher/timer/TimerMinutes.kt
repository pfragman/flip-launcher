package com.pfragman.fliplauncher.timer

/**
 * The minutes chosen in the timer picker. Up/Down step by one, Left/Right jump to the previous or
 * next multiple of five, and number keys type a value: the first digit replaces it, later ones append.
 */
class TimerMinutes(initial: Int) {
    var value: Int = initial.coerceIn(MIN, MAX)
        private set

    private var typed = ""

    /** Typing can pass through 0 (e.g. "0", "5"), which is not a timer yet. */
    val canStart: Boolean get() = value >= MIN

    fun type(digit: Int) {
        require(digit in 0..9)
        if (typed.length >= MAX_DIGITS) {
            return
        }
        typed += digit
        value = typed.toInt()
    }

    fun step(delta: Int) {
        endTyping()
        value = (value + delta).coerceIn(MIN, MAX)
    }

    fun nextFive() {
        endTyping()
        value = ((value / FIVE + 1) * FIVE).coerceAtMost(MAX)
    }

    fun previousFive() {
        endTyping()
        value = (((value - 1) / FIVE) * FIVE).coerceAtLeast(MIN)
    }

    private fun endTyping() {
        typed = ""
    }

    companion object {
        const val MIN = 1
        /** Four digits, almost a week. */
        const val MAX = 9999

        /** From here on the picker wonders what the user is up to. */
        const val LONG = 1000
        const val DEFAULT = 5

        /** The lengths offered at once, in the order of the number keys. */
        val PRESETS = listOf(2, 5, 10, 15, 30, 60)
        private const val MAX_DIGITS = 4
        private const val FIVE = 5
    }
}
