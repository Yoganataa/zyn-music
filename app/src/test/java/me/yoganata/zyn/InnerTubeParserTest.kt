package me.yoganata.zyn

import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.remote.InnerTubeParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for InnerTube JSON extraction and audio bitrate selection in [InnerTubeParser]. */
class InnerTubeParserTest {

    @Test
    fun parseSongsFromJsonTree_extractsSongMetadata() {
        val sampleJson = JSONObject(
            """
            {
              "contents": {
                "items": [
                  {
                    "musicResponsiveListItemRenderer": {
                      "playlistItemData": { "videoId": "abc123" },
                      "flexColumns": [
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": { "runs": [ { "text": "Yoru ni Kakeru" } ] }
                          }
                        },
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": {
                              "runs": [
                                { "text": "YOASOBI" },
                                { "text": " • " },
                                { "text": "4:21" }
                              ]
                            }
                          }
                        }
                      ],
                      "thumbnail": {
                        "musicThumbnailRenderer": {
                          "thumbnail": {
                            "thumbnails": [ { "url": "https://example.com/thumb.jpg" } ]
                          }
                        }
                      }
                    }
                  }
                ]
              }
            }
            """
        )

        val songs = InnerTubeParser.parseSongsFromJsonTree(sampleJson)
        assertEquals(1, songs.size)
        assertEquals("abc123", songs[0].videoId)
        assertEquals("Yoru ni Kakeru", songs[0].title)
        assertEquals("YOASOBI", songs[0].artist)
        assertEquals(261L, songs[0].durationSec)
    }

    @Test
    fun parseSongsFromJsonTree_prefersThumbnailNear120px() {
        val sampleJson = JSONObject(
            """
            {
              "contents": {
                "items": [
                  {
                    "musicResponsiveListItemRenderer": {
                      "playlistItemData": { "videoId": "abc123" },
                      "flexColumns": [
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": { "runs": [ { "text": "Judul" } ] }
                          }
                        },
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": {
                              "runs": [
                                { "text": "Artist" },
                                { "text": "4:00" }
                              ]
                            }
                          }
                        }
                      ],
                      "thumbnail": {
                        "musicThumbnailRenderer": {
                          "thumbnail": {
                            "thumbnails": [
                              { "url": "https://example.com/thumb=w60-h60-l90-rj" },
                              { "url": "https://example.com/thumb=w120-h120-l90-rj" },
                              { "url": "https://example.com/thumb=w544-h544-l90-rj" }
                            ]
                          }
                        }
                      }
                    }
                  }
                ]
              }
            }
            """
        )

        val songs = InnerTubeParser.parseSongsFromJsonTree(sampleJson)
        assertEquals("https://example.com/thumb=w120-h120-l90-rj", songs[0].thumbnailUrl)
    }

    @Test
    fun parseSongsFromJsonTree_readsDurationFromFixedColumn() {
        val sampleJson = JSONObject(
            """
            {
              "musicPlaylistShelfRenderer": {
                "contents": [
                  {
                    "musicResponsiveListItemRenderer": {
                      "playlistItemData": { "videoId": "abc123" },
                      "flexColumns": [
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": { "runs": [ { "text": "Teh Hijau" } ] }
                          }
                        },
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": { "runs": [ { "text": "Tulus" } ] }
                          }
                        }
                      ],
                      "fixedColumns": [
                        {
                          "musicResponsiveListItemFixedColumnRenderer": {
                            "text": { "runs": [ { "text": "3.31" } ] }
                          }
                        }
                      ]
                    }
                  }
                ]
              }
            }
            """
        )

        val songs = InnerTubeParser.parseSongsFromJsonTree(sampleJson)
        assertEquals(1, songs.size)
        assertEquals("Tulus", songs[0].artist)
        assertEquals(211L, songs[0].durationSec)
    }

    @Test
    fun parsePlaylistSummariesFromJsonTree_extractsCommunityPlaylist() {
        val sampleJson = JSONObject(
            """
            {
              "musicShelfRenderer": {
                "contents": [
                  {
                    "musicResponsiveListItemRenderer": {
                      "flexColumns": [
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": { "runs": [ { "text": "playlist galau 2026" } ] }
                          }
                        },
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": {
                              "runs": [
                                { "text": "yaaa" },
                                { "text": " • " },
                                { "text": "55 rb x ditonton" }
                              ]
                            }
                          }
                        }
                      ],
                      "thumbnail": {
                        "musicThumbnailRenderer": {
                          "thumbnail": {
                            "thumbnails": [
                              { "url": "https://example.com/p=w60-h60" },
                              { "url": "https://example.com/p=w120-h120" },
                              { "url": "https://example.com/p=w226-h226" }
                            ]
                          }
                        }
                      },
                      "navigationEndpoint": {
                        "browseEndpoint": {
                          "browseId": "VLPLY-maNaDE0RmnipPrl9f4JDp9lrxeCnxL",
                          "browseEndpointContextSupportedConfigs": {
                            "browseEndpointContextMusicConfig": {
                              "pageType": "MUSIC_PAGE_TYPE_PLAYLIST"
                            }
                          }
                        }
                      }
                    }
                  }
                ]
              }
            }
            """
        )

        val playlists = InnerTubeParser.parsePlaylistSummariesFromJsonTree(sampleJson)
        assertEquals(1, playlists.size)
        assertEquals("VLPLY-maNaDE0RmnipPrl9f4JDp9lrxeCnxL", playlists[0].browseId)
        assertEquals("playlist galau 2026", playlists[0].title)
        assertEquals("yaaa", playlists[0].author)
        assertEquals("yaaa • 55 rb x ditonton", playlists[0].subtitle)
        assertEquals("https://example.com/p=w120-h120", playlists[0].thumbnailUrl)
    }

    @Test
    fun parsePlaylistSummariesFromJsonTree_skipsRowsWithoutPlaylistId() {
        val sampleJson = JSONObject(
            """
            {
              "musicResponsiveListItemRenderer": {
                "flexColumns": [
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": { "runs": [ { "text": "Sebuah lagu" } ] }
                    }
                  }
                ],
                "navigationEndpoint": {
                  "browseEndpoint": { "browseId": "UCsomeartist" }
                }
              }
            }
            """
        )

        assertEquals(0, InnerTubeParser.parsePlaylistSummariesFromJsonTree(sampleJson).size)
    }

    @Test
    fun parsePlaylistContinuationToken_readsShelfAndAppendPages() {
        val firstPage = JSONObject(
            """
            {
              "contents": {
                "sectionListRenderer": {
                  "continuations": [ { "nextContinuationData": { "continuation": "SECTION_TOKEN" } } ],
                  "contents": [
                    {
                      "musicPlaylistShelfRenderer": {
                        "contents": [
                          {
                            "continuationItemRenderer": {
                              "continuationEndpoint": {
                                "continuationCommand": { "token": "SHELF_TOKEN" }
                              }
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
              }
            }
            """
        )
        val nextPage = JSONObject(
            """
            {
              "onResponseReceivedActions": [
                {
                  "appendContinuationItemsAction": {
                    "continuationItems": [
                      {
                        "continuationItemRenderer": {
                          "continuationEndpoint": {
                            "continuationCommand": { "token": "APPEND_TOKEN" }
                          }
                        }
                      }
                    ]
                  }
                }
              ]
            }
            """
        )
        val shortPlaylist = JSONObject(
            """
            {
              "contents": {
                "sectionListRenderer": {
                  "continuations": [ { "nextContinuationData": { "continuation": "SECTION_TOKEN" } } ]
                }
              }
            }
            """
        )

        assertEquals("SHELF_TOKEN", InnerTubeParser.parsePlaylistContinuationToken(firstPage))
        assertEquals("APPEND_TOKEN", InnerTubeParser.parsePlaylistContinuationToken(nextPage))
        assertNull(InnerTubeParser.parsePlaylistContinuationToken(shortPlaylist))
    }

    @Test
    fun parsePlaylistPanelSongs_extractsRadioItems() {
        val sampleJson = JSONObject(
            """
            {
              "contents": {
                "musicQueueRenderer": {
                  "content": {
                    "playlistPanelRenderer": {
                      "contents": [
                        {
                          "playlistPanelVideoRenderer": {
                            "title": { "runs": [ { "text": "Teh Hijau" } ] },
                            "longBylineText": {
                              "runs": [
                                { "text": "Tulus" },
                                { "text": " • " },
                                { "text": "Teh Hijau" }
                              ]
                            },
                            "thumbnail": {
                              "thumbnails": [
                                { "url": "https://example.com/t=w60-h60" },
                                { "url": "https://example.com/t=w120-h120" },
                                { "url": "https://example.com/t=w544-h544" }
                              ]
                            },
                            "lengthText": { "runs": [ { "text": "3.33" } ] },
                            "navigationEndpoint": {
                              "watchEndpoint": { "videoId": "5F28ye50-Kc" }
                            }
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
            """
        )

        val songs = InnerTubeParser.parsePlaylistPanelSongs(sampleJson)
        assertEquals(1, songs.size)
        assertEquals("5F28ye50-Kc", songs[0].videoId)
        assertEquals("Teh Hijau", songs[0].title)
        assertEquals("Tulus", songs[0].artist)
        assertEquals(213L, songs[0].durationSec)
        assertEquals("https://example.com/t=w120-h120", songs[0].thumbnailUrl)
    }

    @Test
    fun parseRadioContinuationToken_readsInitialAndContinuationResponses() {
        val initial = JSONObject(
            """
            {
              "contents": {
                "musicQueueRenderer": {
                  "content": {
                    "playlistPanelRenderer": {
                      "continuations": [
                        { "nextRadioContinuationData": { "continuation": "TOKEN_A" } }
                      ]
                    }
                  }
                }
              }
            }
            """
        )
        val continuation = JSONObject(
            """
            {
              "continuationContents": {
                "playlistPanelContinuation": {
                  "continuations": [
                    { "nextRadioContinuationData": { "continuation": "TOKEN_B" } }
                  ]
                }
              }
            }
            """
        )

        assertEquals("TOKEN_A", InnerTubeParser.parseRadioContinuationToken(initial))
        assertEquals("TOKEN_B", InnerTubeParser.parseRadioContinuationToken(continuation))
        assertNull(InnerTubeParser.parseRadioContinuationToken(JSONObject("{}")))
    }

    @Test
    fun selectPreferredAudioUrl_picksOpusNearTargetBitrate() {
        val playerJson = JSONObject(
            """
            {
              "streamingData": {
                "adaptiveFormats": [
                  { "mimeType": "video/mp4", "bitrate": 500000, "url": "https://video.example/1" },
                  { "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "bitrate": 128000, "url": "https://audio.example/m4a128" },
                  { "mimeType": "audio/webm; codecs=\"opus\"", "bitrate": 128000, "url": "https://audio.example/opus128" },
                  { "mimeType": "audio/webm; codecs=\"opus\"", "bitrate": 64000, "url": "https://audio.example/opus64" }
                ]
              }
            }
            """
        )

        assertEquals(
            "https://audio.example/opus128",
            InnerTubeParser.selectPreferredAudioUrl(playerJson, targetBitrateBps = 128_000)
        )
        assertEquals(
            "https://audio.example/opus64",
            InnerTubeParser.selectPreferredAudioUrl(playerJson, targetBitrateBps = 64_000)
        )
    }

    @Test
    fun parseCollectionsFromJsonTree_readsAlbumCarouselCards() {
        val sampleJson = JSONObject(
            """
            {
              "musicCarouselShelfRenderer": {
                "contents": [
                  {
                    "musicTwoRowItemRenderer": {
                      "title": { "runs": [ { "text": "Manusia" } ] },
                      "subtitle": { "runs": [ { "text": "Album · Tulus" } ] },
                      "thumbnail": {
                        "musicThumbnailRenderer": {
                          "thumbnail": {
                            "thumbnails": [
                              { "url": "https://example.com/p=w120-h120" },
                              { "url": "https://example.com/p=w226-h226" }
                            ]
                          }
                        }
                      },
                      "navigationEndpoint": {
                        "browseEndpoint": { "browseId": "MPREb_manusia" }
                      }
                    }
                  }
                ]
              }
            }
            """
        )

        val albums = InnerTubeParser.parseCollectionsFromJsonTree(
            sampleJson,
            CollectionSummary.Kind.ALBUM
        )
        assertEquals(1, albums.size)
        assertEquals("MPREb_manusia", albums[0].browseId)
        assertEquals("Manusia", albums[0].title)
        assertEquals("Album · Tulus", albums[0].subtitle)
        assertEquals("https://example.com/p=w120-h120", albums[0].thumbnailUrl)
    }

    @Test
    fun parseCollectionsFromJsonTree_readsArtistRowsAndSkipsOtherKinds() {
        fun row(browseId: String, title: String): String =
            """
            {
              "musicResponsiveListItemRenderer": {
                "flexColumns": [
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": { "runs": [ { "text": "$title" } ] }
                    }
                  },
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": { "runs": [ { "text": "Artis" } ] }
                    }
                  }
                ],
                "navigationEndpoint": {
                  "browseEndpoint": { "browseId": "$browseId" }
                }
              }
            }
            """

        val sampleJson = JSONObject(
            """{ "contents": [ ${row("UCtulus", "Tulus")}, ${row("MPREb_manusia", "Manusia")} ] }"""
        )

        val artists = InnerTubeParser.parseCollectionsFromJsonTree(
            sampleJson,
            CollectionSummary.Kind.ARTIST
        )
        assertEquals(1, artists.size)
        assertEquals("UCtulus", artists[0].browseId)
        assertEquals("Tulus", artists[0].title)
    }

    @Test
    fun selectPreferredAudioUrl_returnsNullWhenMissing() {
        assertNull(InnerTubeParser.selectPreferredAudioUrl(JSONObject("{}")))
    }
}
