package com.pfragman.fliplauncher.wallpaper

import kotlin.math.roundToInt

/** Folds two translucent overlays into one, so the screen blends one full-screen layer instead of two. */
object ScrimColors {

    /** [top] drawn over [bottom], as one ARGB color that gives the same result over any picture. */
    fun over(top: Int?, bottom: Int?): Int? {
        if (top == null) {
            return bottom
        }
        if (bottom == null) {
            return top
        }
        val topAlpha = alpha(top) / 255f
        val bottomAlpha = alpha(bottom) / 255f
        val alpha = topAlpha + bottomAlpha * (1 - topAlpha)
        if (alpha <= 0f) {
            return 0
        }
        fun channel(shift: Int): Int {
            val mixed = ((top shr shift) and 0xFF) * topAlpha + ((bottom shr shift) and 0xFF) * bottomAlpha * (1 - topAlpha)
            return (mixed / alpha).roundToInt().coerceIn(0, 255)
        }
        return ((alpha * 255).roundToInt() shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private fun alpha(color: Int): Int = (color ushr 24) and 0xFF
}
