package me.yoganata.zyn.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplicitFilterTest {

    @Test
    fun allShowsEverything() {
        assertTrue(ExplicitFilter.ALL.allows(isExplicit = true))
        assertTrue(ExplicitFilter.ALL.allows(isExplicit = false))
    }

    @Test
    fun hideExplicitDropsOnlyExplicit() {
        assertFalse(ExplicitFilter.HIDE_EXPLICIT.allows(isExplicit = true))
        assertTrue(ExplicitFilter.HIDE_EXPLICIT.allows(isExplicit = false))
    }

    @Test
    fun explicitOnlyDropsCleanTracks() {
        assertTrue(ExplicitFilter.EXPLICIT_ONLY.allows(isExplicit = true))
        assertFalse(ExplicitFilter.EXPLICIT_ONLY.allows(isExplicit = false))
    }

    @Test
    fun explicitOnlyWinsOverHide() {
        assertEquals(
            ExplicitFilter.EXPLICIT_ONLY,
            ExplicitFilter.fromPreferences(hideExplicit = true, explicitOnly = true),
        )
    }

    @Test
    fun hideWinsOverAll() {
        assertEquals(
            ExplicitFilter.HIDE_EXPLICIT,
            ExplicitFilter.fromPreferences(hideExplicit = true, explicitOnly = false),
        )
    }

}
