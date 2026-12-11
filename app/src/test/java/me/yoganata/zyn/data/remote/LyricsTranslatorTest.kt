package me.yoganata.zyn.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsTranslatorTest {

    @Test
    fun parsesOpenAiChatContent() {
        val body = """
            {"choices":[{"message":{"role":"assistant","content":"{\"lines\":[\"satu\",\"dua\"]}"}}]}
        """.trimIndent()
        assertEquals(listOf("satu", "dua"), LyricsTranslator.parseTranslatedLines(body))
    }

    @Test
    fun parsesBareLinesObject() {
        assertEquals(
            listOf("a", "b"),
            LyricsTranslator.parseTranslatedLines("""{"lines":["a","b"]}""")
        )
    }

    @Test
    fun parsesBareArray() {
        assertEquals(
            listOf("a", "b"),
            LyricsTranslator.parseTranslatedLines("""["a","b"]""")
        )
    }

    @Test
    fun parsesCodeFencedJson() {
        val body = """
            {"choices":[{"message":{"content":"```json\n{\"lines\":[\"x\"]}\n```"}}]}
        """.trimIndent()
        assertEquals(listOf("x"), LyricsTranslator.parseTranslatedLines(body))
    }

    @Test
    fun returnsNullForUnrelatedText() {
        assertNull(LyricsTranslator.parseTranslatedLines("not json at all"))
        assertNull(LyricsTranslator.parseTranslatedLines("""{"other":[]}"""))
        assertNull(LyricsTranslator.parseTranslatedLines("""{"lines":[]}"""))
    }
}
