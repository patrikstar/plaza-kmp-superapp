package io.github.patrikstar.plaza.feature.tickets.presentation

import io.github.patrikstar.plaza.feature.tickets.domain.Film
import io.github.patrikstar.plaza.feature.tickets.domain.FilmGenre
import io.github.patrikstar.plaza.feature.tickets.domain.Poster
import io.github.patrikstar.plaza.feature.tickets.domain.PosterMotif

/**
 * @property title in English, like [description].
 * @property localTitles by language, ISO 639, like [localDescriptions]; the UI knows which one is shown.
 * @property genre `null` for one this app doesn't know.
 * @property minAge in years; `0` is for everybody.
 */
public data class FilmUi(
    val id: String,
    val title: String,
    val localTitles: Map<String, String>,
    val description: String,
    val localDescriptions: Map<String, String>,
    val genre: FilmGenreUi?,
    val minutes: Int,
    val minAge: Int,
    val poster: PosterUi,
)

public enum class FilmGenreUi { Adventure, Comedy, Drama, Family, Horror, Mystery, ScienceFiction, Thriller }

/** @property motif `null` leaves only the colors. @property topColor RGB, like [bottomColor]. */
public data class PosterUi(val motif: PosterMotifUi?, val topColor: Int, val bottomColor: Int)

public enum class PosterMotifUi { Balloon, City, Clock, Forest, Lighthouse, Mask, Mountains, Planet }

internal fun Film.toUi() = FilmUi(
    id = id,
    title = title,
    localTitles = localTitles,
    description = description,
    localDescriptions = localDescriptions,
    genre = genre.toUi(),
    minutes = minutes,
    minAge = minAge,
    poster = poster.toUi(),
)

private fun FilmGenre.toUi(): FilmGenreUi? = when (this) {
    FilmGenre.Adventure -> FilmGenreUi.Adventure
    FilmGenre.Comedy -> FilmGenreUi.Comedy
    FilmGenre.Drama -> FilmGenreUi.Drama
    FilmGenre.Family -> FilmGenreUi.Family
    FilmGenre.Horror -> FilmGenreUi.Horror
    FilmGenre.Mystery -> FilmGenreUi.Mystery
    FilmGenre.ScienceFiction -> FilmGenreUi.ScienceFiction
    FilmGenre.Thriller -> FilmGenreUi.Thriller
    FilmGenre.Other -> null
}

private fun Poster.toUi() = PosterUi(
    motif = when (motif) {
        PosterMotif.Balloon -> PosterMotifUi.Balloon
        PosterMotif.City -> PosterMotifUi.City
        PosterMotif.Clock -> PosterMotifUi.Clock
        PosterMotif.Forest -> PosterMotifUi.Forest
        PosterMotif.Lighthouse -> PosterMotifUi.Lighthouse
        PosterMotif.Mask -> PosterMotifUi.Mask
        PosterMotif.Mountains -> PosterMotifUi.Mountains
        PosterMotif.Planet -> PosterMotifUi.Planet
        PosterMotif.None -> null
    },
    topColor = topColor,
    bottomColor = bottomColor,
)
