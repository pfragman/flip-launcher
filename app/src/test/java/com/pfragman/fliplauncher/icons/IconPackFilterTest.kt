package com.pfragman.fliplauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconPackFilterTest {

    private fun item(component: String, drawable: String) = "item" to mapOf("component" to component, "drawable" to drawable)

    private fun filterOf(vararg elements: Pair<String, Map<String, String>>, wants: (String) -> Boolean = { true }): IconPackFilter {
        val builder = IconPackFilter.Builder(wants)
        elements.forEach { (tag, attributes) -> builder.add(tag, attributes) }
        return builder.build()
    }

    @Test
    fun componentKey_matchesTheLauncherForm() {
        assertEquals("com.a/com.a.Main", ComponentKeys.parse("ComponentInfo{com.a/com.a.Main}"))
        assertEquals("com.a/com.a.Main", ComponentKeys.parse(" ComponentInfo{com.a/.Main} "))
        assertEquals("com.a/other.Main", ComponentKeys.parse("com.a/other.Main"))
    }

    @Test
    fun componentKey_rejectsPlaceholdersAndBrokenEntries() {
        assertNull(ComponentKeys.parse(null))
        assertNull(ComponentKeys.parse(":BROWSER"))
        assertNull(ComponentKeys.parse("ComponentInfo{:CALENDAR/x}"))
        assertNull(ComponentKeys.parse("ComponentInfo{com.a}"))
        assertNull(ComponentKeys.parse("ComponentInfo{com.a/}"))
    }

    @Test
    fun items_mapComponentsToDrawables_firstEntryWins() {
        val filter = filterOf(
            item("ComponentInfo{com.a/com.a.Main}", "a_icon"),
            item("ComponentInfo{com.a/com.a.Main}", "a_other"),
            item("ComponentInfo{com.b/.Start}", "b_icon"),
            item("ComponentInfo{com.c/com.c.Main}", " ")
        )
        assertEquals("a_icon", filter.drawableFor("com.a/com.a.Main"))
        assertEquals("b_icon", filter.drawableFor("com.b/com.b.Start"))
        assertNull(filter.drawableFor("com.c/com.c.Main"))
        assertEquals(listOf("a_icon", "b_icon"), filter.allDrawables().sorted())
    }

    @Test
    fun items_ofAppsThatAreNotWanted_areDropped() {
        val filter = filterOf(
            item("ComponentInfo{com.a/com.a.Main}", "a_icon"),
            item("ComponentInfo{com.gone/com.gone.Main}", "gone_icon"),
            wants = { it == "com.a" }
        )
        assertEquals("a_icon", filter.drawableFor("com.a/com.a.Main"))
        assertNull(filter.drawableFor("com.gone/com.gone.Main"))
    }

    @Test
    fun calendar_putsTodaysIconAheadOfThePlainOne() {
        val filter = filterOf(
            item("ComponentInfo{com.cal/com.cal.Main}", "calendar"),
            "calendar" to mapOf("component" to "ComponentInfo{com.cal/com.cal.Main}", "prefix" to "calendar_")
        )
        assertEquals(listOf("calendar_16", "calendar"), filter.drawablesFor("com.cal/com.cal.Main") { 16 })
    }

    @Test
    fun otherApps_areNotAskedForTheDay() {
        val filter = filterOf(item("ComponentInfo{com.a/com.a.Main}", "a_icon"))
        assertEquals(listOf("a_icon"), filter.drawablesFor("com.a/com.a.Main") { error("not a calendar") })
        assertEquals(emptyList<String>(), filter.drawablesFor("com.none/com.none.Main") { error("not a calendar") })
    }

    @Test
    fun shaping_readsBackMaskUponAndScale() {
        val filter = filterOf(
            "iconback" to mapOf("img2" to "back_b", "img1" to "back_a"),
            "iconmask" to mapOf("img1" to "mask"),
            "iconupon" to mapOf("img1" to "upon"),
            "scale" to mapOf("factor" to "0.75")
        )
        assertTrue(filter.shapesOtherIcons)
        assertEquals("mask", filter.mask)
        assertEquals("upon", filter.upon)
        assertEquals(0.75f, filter.scale, 0f)
        val back = filter.backFor("com.a/com.a.Main")
        assertTrue(back in listOf("back_a", "back_b"))
        assertEquals(back, filter.backFor("com.a/com.a.Main"))
    }

    @Test
    fun packWithoutShaping_leavesOtherIconsAlone() {
        val filter = filterOf(item("ComponentInfo{com.a/com.a.Main}", "a_icon"), "scale" to mapOf("factor" to "abc"))
        assertFalse(filter.shapesOtherIcons)
        assertNull(filter.backFor("com.a/com.a.Main"))
        assertEquals(1f, filter.scale, 0f)
    }

    @Test
    fun scale_isKeptWithinSaneLimits() {
        assertEquals(1.5f, filterOf("scale" to mapOf("factor" to "9")).scale, 0f)
        assertEquals(0.3f, filterOf("scale" to mapOf("factor" to "0.01")).scale, 0f)
    }

    @Test
    fun pickedIcon_survivesStoring() {
        val picked = IconOverride("com.pack", "ic_maps")
        assertEquals(picked, IconOverride.decode(picked.encode()))
        assertNull(IconOverride.decode(null))
        assertNull(IconOverride.decode("nopack"))
        assertNull(IconOverride.decode("com.pack/"))
    }

    @Test
    fun density_isTheSmallestWhoseIconCoversTheSize() {
        assertEquals(160, IconDensity.forSize(48))
        assertEquals(240, IconDensity.forSize(54))
        assertEquals(320, IconDensity.forSize(84))
        assertEquals(640, IconDensity.forSize(500))
    }

    @Test
    fun wholeAppEntry_coversEveryActivity_butAnExactEntryWins() {
        val filter = filterOf(
            item("ComponentInfo{com.clock/*}", "alarm"),
            item("ComponentInfo{com.clock/com.clock.Timer}", "timer"),
            "calendar" to mapOf("component" to "ComponentInfo{com.cal/*}", "prefix" to "day_")
        )
        assertEquals("alarm", filter.drawableFor("com.clock/com.clock.Alarm"))
        assertEquals("timer", filter.drawableFor("com.clock/com.clock.Timer"))
        assertNull(filter.drawableFor("com.other/com.other.Main"))
        assertEquals(listOf("day_7"), filter.drawablesFor("com.cal/com.cal.Month") { 7 })
    }

    @Test
    fun framingPackIcons_isOffUnlessAsked() {
        assertFalse(filterOf().framesPackIcons)
        val builder = IconPackFilter.Builder()
        builder.framePackIcons()
        assertTrue(builder.build().framesPackIcons)
    }
}
