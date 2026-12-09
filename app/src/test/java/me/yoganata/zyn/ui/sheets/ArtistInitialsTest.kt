package me.yoganata.zyn.ui.sheets

import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for the monogram helper used by the setup artist rows. */
class ArtistInitialsTest {

    @Test
    fun initials_useTheFirstTwoLettersOfASingleWord() {
        assertEquals("JE", artistInitials("JENNIE"))
        assertEquals("BT", artistInitials("BTS"))
        assertEquals("HU", artistInitials("HUNTR/X"))
    }

    @Test
    fun initials_useTheFirstLetterOfTheFirstTwoWords() {
        assertEquals("KD", artistInitials("KPop Demon Hunters Cast"))
        assertEquals("BP", artistInitials("  Black   Pink "))
    }

    @Test
    fun initials_fallBackWhenTheNameHasNoLetters() {
        assertEquals("?", artistInitials(""))
        assertEquals("?", artistInitials("  "))
        assertEquals("A", artistInitials("A"))
    }
}
