package me.yoganata.zyn.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class UpdateCheckerTest {

    private val sha = "a".repeat(64)

    @Test
    fun `newer version is parsed fully`() {
        val info = UpdateChecker.parseVersionJson(
            """
            {
              "versionCode": 2,
              "versionName": "0.1.1",
              "apk": "zyn-music.apk",
              "sha256": "$sha",
              "notes": "Playback fix"
            }
            """.trimIndent(),
            currentVersionCode = 1
        )

        requireNotNull(info)
        assertEquals(2, info.versionCode)
        assertEquals("0.1.1", info.versionName)
        assertEquals("zyn-music.apk", info.apkName)
        assertEquals(sha, info.sha256)
        assertEquals("Playback fix", info.notes)
    }

    @Test
    fun `same or older version is ignored`() {
        val json = """
            {"versionCode": 1, "versionName": "0.1.0", "sha256": "$sha"}
        """.trimIndent()

        assertNull(UpdateChecker.parseVersionJson(json, currentVersionCode = 1))
        assertNull(UpdateChecker.parseVersionJson(json, currentVersionCode = 2))
    }

    @Test
    fun `default apk name is used when absent`() {
        val info = UpdateChecker.parseVersionJson(
            """{"versionCode": 3, "versionName": "0.2.0", "sha256": "$sha"}""",
            currentVersionCode = 1
        )

        assertEquals("zyn-music.apk", info?.apkName)
    }

    @Test
    fun `invalid sha is rejected`() {
        val json = """{"versionCode": 2, "versionName": "0.1.1", "sha256": "abc"}"""

        assertThrows(IOException::class.java) {
            UpdateChecker.parseVersionJson(json, currentVersionCode = 1)
        }
    }

    @Test
    fun `invalid versionCode is rejected`() {
        val json = """{"versionName": "0.1.1", "sha256": "$sha"}"""

        assertThrows(IOException::class.java) {
            UpdateChecker.parseVersionJson(json, currentVersionCode = 1)
        }
    }

    @Test
    fun `apk name with a path is rejected`() {
        val json = """
            {"versionCode": 2, "versionName": "0.1.1", "apk": "../evil.apk", "sha256": "$sha"}
        """.trimIndent()

        assertThrows(IOException::class.java) {
            UpdateChecker.parseVersionJson(json, currentVersionCode = 1)
        }
    }

    @Test
    fun `empty versionName is rejected`() {
        val json = """{"versionCode": 2, "versionName": " ", "sha256": "$sha"}"""

        assertThrows(IOException::class.java) {
            UpdateChecker.parseVersionJson(json, currentVersionCode = 1)
        }
    }
}
