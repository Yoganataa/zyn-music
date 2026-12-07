package me.yoganata.zyn.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GenreCatalogTest {

    @Test
    fun `queries follow the content language`() {
        assertEquals("lagu pop populer", GenreCatalog.byId("pop")?.query("id"))
        assertEquals("popular pop songs", GenreCatalog.byId("pop")?.query("en"))
        assertEquals("kpop", GenreCatalog.byId("kpop")?.query("id"))
        assertEquals("popular kpop songs", GenreCatalog.byId("kpop")?.query("en"))
        assertEquals("lagu pop populer", GenreCatalog.byId("pop")?.query("id-ID"))
        assertEquals("popular pop songs", GenreCatalog.byId("pop")?.query("de"))
    }

    @Test
    fun `unknown ids are rejected`() {
        assertNull(GenreCatalog.byId("tidak-ada"))
        assertNull(GenreCatalog.byId(""))
    }

    @Test
    fun `sanitize removes duplicates and limits the selection`() {
        val result = GenreCatalog.sanitize(
            listOf("pop", "pop", "rock", "unknown", "jazz", "indie", "lofi")
        )

        assertEquals(listOf("pop", "rock", "jazz"), result)
    }

    @Test
    fun `android genre ids stay stable`() {
        assertEquals(GenreCatalog.all.size, GenreCatalog.all.map { it.id }.distinct().size)
    }
}
