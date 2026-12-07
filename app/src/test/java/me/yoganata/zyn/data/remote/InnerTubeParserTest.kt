package me.yoganata.zyn.data.remote

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeParserTest {

    @Test
    fun `artist search keeps the name and the 120 px profile image`() {
        val result = InnerTubeParser.parseArtistsFromJsonTree(searchJson())

        assertEquals(listOf("IU", "ILLIT"), result.map { it.name })
        assertTrue(result[0].imageUrl.endsWith("=w120-h120"))
        assertEquals("", result[1].imageUrl)
    }

    @Test
    fun `artist rows without a name are skipped`() {
        val result = InnerTubeParser.parseArtistsFromJsonTree(
            searchJson(name = "   ")
        )

        assertEquals(listOf("ILLIT"), result.map { it.name })
    }

    private fun searchJson(name: String = " IU "): JSONObject = JSONObject(
        """
        {
          "contents": {
            "musicShelfRenderer": {
              "contents": [
                {
                  "musicResponsiveListItemRenderer": {
                    "thumbnail": {
                      "musicThumbnailRenderer": {
                        "thumbnail": {
                          "thumbnails": [
                            {"url": "https://example.com/iu=w60-h60", "width": 60},
                            {"url": "https://example.com/iu=w120-h120", "width": 120}
                          ]
                        }
                      }
                    },
                    "flexColumns": [
                      {
                        "musicResponsiveListItemFlexColumnRenderer": {
                          "text": {"runs": [{"text": "$name"}]}
                        }
                      }
                    ]
                  }
                },
                {
                  "musicResponsiveListItemRenderer": {
                    "flexColumns": [
                      {
                        "musicResponsiveListItemFlexColumnRenderer": {
                          "text": {"runs": [{"text": "ILLIT"}]}
                        }
                      }
                    ]
                  }
                }
              ]
            }
          }
        }
        """.trimIndent()
    )
}
