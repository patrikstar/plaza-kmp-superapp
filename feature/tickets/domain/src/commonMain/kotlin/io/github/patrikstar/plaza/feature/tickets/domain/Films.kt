package io.github.patrikstar.plaza.feature.tickets.domain

import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/**
 * A film that is on (ADR-056, Amendment 1).
 *
 * @property title in English, like [description].
 * @property localTitles by language, ISO 639, like [localDescriptions].
 * @property minAge in years; `0` is for everybody.
 * @property timeZone where the cinema is: its days begin at midnight there.
 */
public data class Film(
    val id: String,
    val title: String,
    val localTitles: Map<String, String>,
    val description: String,
    val localDescriptions: Map<String, String>,
    val genre: FilmGenre,
    val minutes: Int,
    val minAge: Int,
    val poster: Poster,
    val timeZone: TimeZone,
)

/** [Other] is one of a newer server. */
public enum class FilmGenre { Adventure, Comedy, Drama, Family, Horror, Mystery, ScienceFiction, Thriller, Other }

/** What the app draws a poster from. @property topColor RGB, like [bottomColor]. */
public data class Poster(val motif: PosterMotif, val topColor: Int, val bottomColor: Int)

/** [None] is one of a newer server: only the colors are left. */
public enum class PosterMotif { Balloon, City, Clock, Forest, Lighthouse, Mask, Mountains, Planet, None }

/** A film in a hall. @property hall its number. */
public data class FilmShowing(
    val filmId: String,
    val localTitles: Map<String, String>,
    val hall: String,
    val endsAt: Instant,
)
