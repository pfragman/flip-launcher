package com.pfragman.fliplauncher.ui

/** Lets a page take BACK or an edge key before the activity switches pages. */
interface PageNavigationHandler {
    /** True when the page handled BACK itself, for example by closing a sub-menu. */
    fun handleBack(): Boolean

    /** False while the page shows something an edge key must not leave, such as a sub-menu. */
    fun allowsEdgeExit(): Boolean = true
}
