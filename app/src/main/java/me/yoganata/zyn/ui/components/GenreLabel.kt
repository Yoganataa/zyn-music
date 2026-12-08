package me.yoganata.zyn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.yoganata.zyn.R
import me.yoganata.zyn.data.model.Genre
import me.yoganata.zyn.data.model.GenreCatalog

/** Localized display name for a stable [Genre] id. */
@Composable
internal fun genreLabel(genre: Genre): String = stringResource(
    when (genre) {
        Genre.POP -> R.string.genre_pop
        Genre.POP_INDONESIA -> R.string.genre_pop_indonesia
        Genre.DANGDUT -> R.string.genre_dangdut
        Genre.ROCK -> R.string.genre_rock
        Genre.INDIE -> R.string.genre_indie
        Genre.HIP_HOP -> R.string.genre_hip_hop
        Genre.RNB -> R.string.genre_rnb
        Genre.JAZZ -> R.string.genre_jazz
        Genre.KPOP -> R.string.genre_kpop
        Genre.JPOP -> R.string.genre_jpop
        Genre.EDM -> R.string.genre_edm
        Genre.ACOUSTIC -> R.string.genre_acoustic
        Genre.LOFI -> R.string.genre_lofi
    }
)

/** Localized label for a stored genre id, or `null` when the id is unknown. */
@Composable
internal fun genreLabelOrNull(genreId: String?): String? =
    GenreCatalog.byId(genreId.orEmpty())?.let { genreLabel(it) }
