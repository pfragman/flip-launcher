package com.pfragman.fliplauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlphabetSectionsTest {

    @Test
    fun sectionsFor_listsOnlyLettersInUse_inOrder() {
        val sections = AlphabetSections.sectionsFor(listOf("maps", "Camera", "Calendar", "Zoom"))
        assertEquals(
            listOf(AppSection.All, AppSection.Letter('C'), AppSection.Letter('M'), AppSection.Letter('Z')),
            sections
        )
    }

    @Test
    fun sectionsFor_addsRestOnlyWhenSomeAppDoesNotStartWithALetter() {
        assertEquals(AppSection.Rest, AlphabetSections.sectionsFor(listOf("2048", "Clock")).last())
        assertEquals(listOf(AppSection.All), AlphabetSections.sectionsFor(emptyList()))
    }

    @Test
    fun matches_followsTheSection() {
        assertTrue(AlphabetSections.matches("camera", AppSection.Letter('C')))
        assertFalse(AlphabetSections.matches("Drive", AppSection.Letter('C')))
        assertTrue(AlphabetSections.matches("1Weather", AppSection.Rest))
        assertTrue(AlphabetSections.matches("Éclair", AppSection.Rest))
        assertTrue(AlphabetSections.matches("Anything", AppSection.All))
    }
}
