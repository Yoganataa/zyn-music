package me.yoganata.zyn

import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.remote.InnerTubeParser
import org.json.JSONArray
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
    fun parseArtistBrowsePage_readsHeaderSongsAndShelves() {
        val page = InnerTubeParser.parseArtistBrowsePage(artistBrowseFixture(), "UCartist")

        requireNotNull(page)
        assertEquals("UCartist", page.browseId)
        assertEquals("Yovie Widianto", page.name)
        assertEquals("13.5M monthly audience", page.subtitle)
        assertEquals("https://example.com/artist.jpg", page.thumbnailUrl)
        assertEquals("Pianis dan penulis lagu Indonesia.", page.description)
        assertEquals(listOf("song1", "song2"), page.topSongs.map { it.videoId })
        assertEquals(211L, page.topSongs[0].durationSec)
        assertEquals("VLOLAK5uy_test", page.songsBrowseId)
        assertEquals("ggMCCAI%3D", page.songsParams)
        assertEquals(listOf("MPREb_album"), page.albums.map { it.browseId })
        assertEquals(listOf("MPREb_single"), page.singles.map { it.browseId })
        assertEquals(listOf("UCsimilar"), page.similarArtists.map { it.browseId })
    }

    @Test
    fun parseArtistBrowsePage_withoutSectionsKeepsHeader() {
        val sampleJson = JSONObject(
            """
            {
              "header": {
                "musicImmersiveHeaderRenderer": {
                  "title": { "runs": [ { "text": "Tulus" } ] }
                }
              }
            }
            """
        )

        val page = InnerTubeParser.parseArtistBrowsePage(sampleJson, "UCtulus")
        requireNotNull(page)
        assertEquals("Tulus", page.name)
        assertEquals(0, page.topSongs.size)
        assertEquals(0, page.albums.size)
        assertEquals(0, page.similarArtists.size)
        assertNull(page.songsBrowseId)
    }

    @Test
    fun selectPreferredAudioUrl_returnsNullWhenMissing() {
        assertNull(InnerTubeParser.selectPreferredAudioUrl(JSONObject("{}")))
    }

    @Test
    fun parseSongsFromJsonTree_readsCreditsBrowseIdFromRowMenu() {
        val sampleJson = JSONObject(
            """
            {
              "contents": {
                "items": [
                  {
                    "musicResponsiveListItemRenderer": {
                      "playlistItemData": { "videoId": "u2ah9tWTkmk" },
                      "flexColumns": [
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": { "runs": [ { "text": "Ordinary" } ] }
                          }
                        },
                        {
                          "musicResponsiveListItemFlexColumnRenderer": {
                            "text": {
                              "runs": [
                                { "text": "Alex Warren" },
                                { "text": " • " },
                                { "text": "3:06" }
                              ]
                            }
                          }
                        }
                      ],
                      "menu": {
                        "menuRenderer": {
                          "items": [
                            {
                              "menuNavigationItemRenderer": {
                                "navigationEndpoint": {
                                  "browseEndpoint": {
                                    "browseId": "MPTC2vlDbPsF-to"
                                  }
                                }
                              }
                            }
                          ]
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
        assertEquals("MPTC2vlDbPsF-to", songs[0].creditsBrowseId)
    }

    @Test
    fun parseTrackCredits_readsRoleSectionsAndNames() {
        val sampleJson = JSONObject(
            """
            {
              "onResponseReceivedActions": [
                {
                  "openPopupAction": {
                    "popup": {
                      "dismissableDialogRenderer": {
                        "sections": [
                          {
                            "dismissableDialogContentSectionRenderer": {
                              "title": { "runs": [ { "text": "Performed by" } ] },
                              "subtitle": {
                                "runs": [ { "text": "Alex Warren" } ]
                              }
                            }
                          },
                          {
                            "dismissableDialogContentSectionRenderer": {
                              "title": { "runs": [ { "text": "Written by" } ] },
                              "subtitle": {
                                "runs": [ { "text": "Alex Warren\nAdam Yaron" } ]
                              }
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
            """
        )

        val credits = InnerTubeParser.parseTrackCredits(sampleJson)
        assertEquals(2, credits.size)
        assertEquals("Performed by", credits[0].role)
        assertEquals(listOf("Alex Warren"), credits[0].names)
        assertEquals("Written by", credits[1].role)
        assertEquals(listOf("Alex Warren", "Adam Yaron"), credits[1].names)
    }

    @Test
    fun parseSearchSuggestions_readsTextInOrder() {
        val sampleJson = JSONObject(
            """
            {
              "contents": [
                {
                  "searchSuggestionsSectionRenderer": {
                    "contents": [
                      {
                        "searchSuggestionRenderer": {
                          "suggestion": { "runs": [ { "text": "tulus" } ] }
                        }
                      },
                      {
                        "searchSuggestionRenderer": {
                          "suggestion": {
                            "runs": [ { "text": "tulus" }, { "text": " teh hijau" } ]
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

        val suggestions = InnerTubeParser.parseSearchSuggestions(sampleJson)
        assertEquals(listOf("tulus", "tulus teh hijau"), suggestions)
    }

    @Test
    fun parseNewReleases_readsAlbumsAndVideos() {
        val sampleJson = JSONObject(
            """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "musicCarouselShelfRenderer": {
                                  "header": {
                                    "musicCarouselShelfBasicHeaderRenderer": {
                                      "title": { "runs": [ { "text": "Album & single" } ] }
                                    }
                                  },
                                  "contents": [
                                    {
                                      "musicTwoRowItemRenderer": {
                                        "thumbnailRenderer": {
                                          "musicThumbnailRenderer": {
                                            "thumbnail": {
                                              "thumbnails": [
                                                { "url": "https://example.com/album.jpg" }
                                              ]
                                            }
                                          }
                                        },
                                        "title": { "runs": [ { "text": "Pundhutna Rembulan" } ] },
                                        "subtitle": {
                                          "runs": [
                                            { "text": "Single" },
                                            { "text": " • " },
                                            { "text": "Denny Caknan" }
                                          ]
                                        },
                                        "navigationEndpoint": {
                                          "browseEndpoint": { "browseId": "MPREb_new" }
                                        }
                                      }
                                    }
                                  ]
                                }
                              },
                              {
                                "musicCarouselShelfRenderer": {
                                  "header": {
                                    "musicCarouselShelfBasicHeaderRenderer": {
                                      "title": { "runs": [ { "text": "Video musik" } ] }
                                    }
                                  },
                                  "contents": [
                                    {
                                      "musicTwoRowItemRenderer": {
                                        "thumbnailRenderer": {
                                          "musicThumbnailRenderer": {
                                            "thumbnail": {
                                              "thumbnails": [
                                                { "url": "https://example.com/video.jpg" }
                                              ]
                                            }
                                          }
                                        },
                                        "title": { "runs": [ { "text": "Noel" } ] },
                                        "subtitle": {
                                          "runs": [
                                            { "text": "Artist" },
                                            { "text": " • " },
                                            { "text": "1M views" }
                                          ]
                                        },
                                        "navigationEndpoint": {
                                          "watchEndpoint": { "videoId": "video123" }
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
                    }
                  ]
                }
              }
            }
            """
        )

        val releases = InnerTubeParser.parseNewReleases(sampleJson)
        assertEquals(listOf("MPREb_new"), releases.albums.map { it.browseId })
        assertEquals("https://example.com/album.jpg", releases.albums[0].thumbnailUrl)
        assertEquals(listOf("video123"), releases.videos.map { it.videoId })
        assertEquals("Artist", releases.videos[0].artist)
    }

    @Test
    fun parseChartsPage_readsCountriesAndShelves() {
        val page = InnerTubeParser.parseChartsPage(chartsFixture())
        requireNotNull(page)
        assertEquals("ID", page.selectedCountryCode)
        assertEquals("Indonesia", page.selectedCountryLabel)
        assertEquals(listOf("ID", "ZZ"), page.countries.map { it.code })
        assertEquals(2, page.shelves.size)
        assertEquals(listOf("VLOLAK5uy_chart"), page.shelves[0].playlists.map { it.browseId })
        assertEquals(listOf("UCartist"), page.shelves[1].artists.map { it.browseId })
    }

    private fun chartsFixture(): JSONObject = JSONObject()
        .put("frameworkUpdates", chartsFrameworkFixture())
        .put("contents", chartsContentsFixture())

    private fun chartsFrameworkFixture(): JSONObject {
        fun choice(id: String, token: String, selected: Boolean) = JSONObject().put(
            "payload",
            JSONObject().put(
                "musicFormBooleanChoice",
                JSONObject()
                    .put("id", id)
                    .put("selected", selected)
                    .put("opaqueToken", token)
            )
        )
        return JSONObject().put(
            "entityBatchUpdate",
            JSONObject().put(
                "mutations",
                JSONArray(listOf(choice("key-id", "ID", true), choice("key-zz", "ZZ", false)))
            )
        )
    }

    private fun chartsContentsFixture(): JSONObject {
        val menu = JSONObject().put(
            "musicMultiSelectMenuRenderer",
            JSONObject().put(
                "options",
                JSONArray(
                    listOf(
                        JSONObject().put(
                            "musicMultiSelectMenuItemRenderer",
                            JSONObject()
                                .put("title", runsNode("Indonesia"))
                                .put("formItemEntityKey", "key-id")
                        ),
                        JSONObject().put(
                            "musicMultiSelectMenuItemRenderer",
                            JSONObject()
                                .put("title", runsNode("Global"))
                                .put("formItemEntityKey", "key-zz")
                        )
                    )
                )
            )
        )
        val filter = JSONObject().put(
            "title", runsNode("Indonesia")
        ).put("menu", menu)
        val menuSection = JSONObject().put(
            "musicShelfRenderer",
            JSONObject().put(
                "subheaders",
                JSONArray(
                    listOf(
                        JSONObject().put(
                            "musicSideAlignedItemRenderer",
                            JSONObject().put(
                                "startItems",
                                JSONArray(
                                    listOf(
                                        JSONObject().put("musicSortFilterButtonRenderer", filter)
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )
        val playlistShelf = JSONObject().put(
            "musicCarouselShelfRenderer",
            JSONObject()
                .put("header", carouselHeader("Video charts"))
                .put(
                    "contents",
                    JSONArray(
                        listOf(
                            JSONObject().put(
                                "musicTwoRowItemRenderer",
                                twoRow(
                                    "VLOLAK5uy_chart",
                                    "Trending 20 Indonesia",
                                    "Video charts • YouTube Charts",
                                    "MUSIC_PAGE_TYPE_PLAYLIST"
                                )
                            )
                        )
                    )
                )
        )
        val artistShelf = JSONObject().put(
            "musicCarouselShelfRenderer",
            JSONObject()
                .put("header", carouselHeader("Top artists"))
                .put(
                    "contents",
                    JSONArray(
                        listOf(
                            JSONObject().put(
                                "musicResponsiveListItemRenderer",
                                JSONObject()
                                    .put("navigationEndpoint", browseEndpoint("UCartist", "MUSIC_PAGE_TYPE_ARTIST"))
                                    .put(
                                        "flexColumns",
                                        JSONArray(
                                            listOf(
                                                JSONObject().put(
                                                    "musicResponsiveListItemFlexColumnRenderer",
                                                    JSONObject().put("text", runsNode("Denny Caknan"))
                                                ),
                                                JSONObject().put(
                                                    "musicResponsiveListItemFlexColumnRenderer",
                                                    JSONObject().put("text", runsNode("7,15 jt subscriber"))
                                                )
                                            )
                                        )
                                    )
                            )
                        )
                    )
                )
        )
        val sectionList = JSONObject().put(
            "contents",
            JSONArray(listOf(menuSection, playlistShelf, artistShelf))
        )
        return JSONObject().put(
            "singleColumnBrowseResultsRenderer",
            JSONObject().put(
                "tabs",
                JSONArray(
                    listOf(
                        JSONObject().put(
                            "tabRenderer",
                            JSONObject().put("content", JSONObject().put("sectionListRenderer", sectionList))
                        )
                    )
                )
            )
        )
    }

    private fun carouselHeader(title: String): JSONObject = JSONObject().put(
        "musicCarouselShelfBasicHeaderRenderer",
        JSONObject().put("title", runsNode(title))
    )

    private fun browseEndpoint(browseId: String, pageType: String): JSONObject = JSONObject().put(
        "browseEndpoint",
        JSONObject()
            .put("browseId", browseId)
            .put(
                "browseEndpointContextSupportedConfigs",
                JSONObject().put(
                    "browseEndpointContextMusicConfig",
                    JSONObject().put("pageType", pageType)
                )
            )
    )

    private fun artistBrowseFixture(): JSONObject {
        val topSongs = JSONObject().put(
            "musicShelfRenderer",
            JSONObject()
                .put(
                    "contents",
                    JSONArray(
                        listOf(
                            songRow("song1", "Kasih Putih", "3:31"),
                            songRow("song2", "Adu Rayu", "3:50")
                        )
                    )
                )
                .put(
                    "bottomEndpoint",
                    JSONObject().put(
                        "browseEndpoint",
                        JSONObject()
                            .put("browseId", "VLOLAK5uy_test")
                            .put("params", "ggMCCAI%3D")
                    )
                )
        )
        val description = JSONObject().put(
            "musicDescriptionShelfRenderer",
            JSONObject().put("description", runsNode("Pianis dan penulis lagu Indonesia."))
        )
        val sections = JSONArray(
            listOf(
                topSongs,
                carousel(
                    twoRow(
                        "MPREb_album",
                        "A Portrait Of Yovie",
                        "2022",
                        "MUSIC_PAGE_TYPE_ALBUM"
                    )
                ),
                carousel(
                    twoRow(
                        "MPREb_single",
                        "Relung Hati",
                        "Single • 2026",
                        "MUSIC_PAGE_TYPE_ALBUM"
                    )
                ),
                carousel(
                    twoRow(
                        "UCsimilar",
                        "Yovie & Nuno",
                        "14.8M monthly audience",
                        "MUSIC_PAGE_TYPE_ARTIST"
                    )
                ),
                description
            )
        )
        val tab = JSONObject().put(
            "tabRenderer",
            JSONObject().put(
                "content",
                JSONObject().put(
                    "sectionListRenderer",
                    JSONObject().put("contents", sections)
                )
            )
        )
        val header = JSONObject().put(
            "musicImmersiveHeaderRenderer",
            JSONObject()
                .put("title", runsNode("Yovie Widianto"))
                .put(
                    "thumbnail",
                    JSONObject().put(
                        "musicThumbnailRenderer",
                        JSONObject().put(
                            "thumbnail",
                            JSONObject().put(
                                "thumbnails",
                                JSONArray(
                                    listOf(
                                        JSONObject().put("url", "https://example.com/artist.jpg")
                                    )
                                )
                            )
                        )
                    )
                )
                .put("monthlyListenerCount", runsNode("13.5M monthly audience"))
        )
        return JSONObject()
            .put("header", header)
            .put(
                "contents",
                JSONObject().put(
                    "singleColumnBrowseResultsRenderer",
                    JSONObject().put("tabs", JSONArray(listOf(tab)))
                )
            )
    }

    private fun songRow(videoId: String, title: String, duration: String): JSONObject {
        fun column(text: JSONObject): JSONObject = JSONObject().put(
            "musicResponsiveListItemFlexColumnRenderer",
            JSONObject().put("text", text)
        )
        return JSONObject().put(
            "musicResponsiveListItemRenderer",
            JSONObject()
                .put("playlistItemData", JSONObject().put("videoId", videoId))
                .put(
                    "flexColumns",
                    JSONArray(
                        listOf(
                            column(runsNode(title)),
                            column(runsNode("Yovie Widianto", " • ", duration))
                        )
                    )
                )
        )
    }

    private fun carousel(item: JSONObject): JSONObject = JSONObject().put(
        "musicCarouselShelfRenderer",
        JSONObject().put(
            "contents",
            JSONArray(listOf(JSONObject().put("musicTwoRowItemRenderer", item)))
        )
    )

    private fun twoRow(
        browseId: String,
        title: String,
        subtitle: String,
        pageType: String
    ): JSONObject = JSONObject()
        .put("title", runsNode(title))
        .put("subtitle", runsNode(subtitle))
        .put(
            "navigationEndpoint",
            JSONObject().put(
                "browseEndpoint",
                JSONObject()
                    .put("browseId", browseId)
                    .put(
                        "browseEndpointContextSupportedConfigs",
                        JSONObject().put(
                            "browseEndpointContextMusicConfig",
                            JSONObject().put("pageType", pageType)
                        )
                    )
            )
        )

    private fun runsNode(vararg parts: String): JSONObject = JSONObject().put(
        "runs",
        JSONArray(parts.map { JSONObject().put("text", it) })
    )
}
