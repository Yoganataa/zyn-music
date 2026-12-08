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

    @Test
    fun `search continuation reads the next page token`() {
        val token = InnerTubeParser.parseContinuationToken(
            JSONObject(
                """
                {"contents":{"musicShelfRenderer":{"continuations":[
                  {"nextContinuationData":{"continuation":"page-2","clickTrackingParams":"x"}}
                ]}}}
                """.trimIndent()
            )
        )

        assertEquals("page-2", token)
    }

    @Test
    fun `browse playlist prefers the first VL playlist`() {
        val playlist = InnerTubeParser.parseBrowsePlaylist(
            JSONObject(
                """
                {"contents":[{"musicCarouselShelfRenderer":{"contents":[
                  {"musicTwoRowItemRenderer":{
                    "title":{"runs":[{"text":"Top artists"}]},
                    "navigationEndpoint":{"browseEndpoint":{"browseId":"UC123"}}
                  }},
                  {"musicTwoRowItemRenderer":{
                    "title":{"runs":[{"text":"Trending 20 Indonesia"}]},
                    "navigationEndpoint":{"browseEndpoint":{"browseId":"VLPL123"}}
                  }}
                ]}}]}
                """.trimIndent()
            )
        )

        assertEquals("Trending 20 Indonesia", playlist?.title)
        assertEquals("VLPL123", playlist?.playlistId)
    }

    @Test
    fun `mood genres keep the label and browse params`() {
        val genres = InnerTubeParser.parseMoodGenres(
            JSONObject(
                """
                {"contents":[{"musicNavigationButtonRenderer":{
                  "buttonText":{"runs":[{"text":"K-Pop"}]},
                  "clickCommand":{"browseEndpoint":{
                    "browseId":"FEmusic_moods_and_genres_category",
                    "params":"kpop-params"
                  }}
                }}]}
                """.trimIndent()
            )
        )

        assertEquals(1, genres.size)
        assertEquals("K-Pop", genres.first().label)
        assertEquals("kpop-params", genres.first().params)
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
