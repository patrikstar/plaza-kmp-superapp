package io.github.patrikstar.plaza.feature.tickets.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.presentation.format.clockTime
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmGenreUi
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmUi
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi
import io.github.patrikstar.plaza.feature.tickets.presentation.WallTimeUi
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.city_language
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_comfort
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_first
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_lower_berth
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_other
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_second
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_standard
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_upper_berth
import io.github.patrikstar.plaza.feature.tickets.ui.resources.duration_hours
import io.github.patrikstar.plaza.feature.tickets.ui.resources.duration_hours_minutes
import io.github.patrikstar.plaza.feature.tickets.ui.resources.duration_minutes
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_age
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_adventure
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_comedy
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_drama
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_family
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_horror
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_mystery
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_science_fiction
import io.github.patrikstar.plaza.feature.tickets.ui.resources.genre_thriller
import io.github.patrikstar.plaza.feature.tickets.ui.resources.route
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seat_in_row
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seat_place
import io.github.patrikstar.plaza.feature.tickets.ui.resources.time_and_day
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** In the app's language, which the system's locale doesn't tell. */
@Composable
private fun localText(byLanguage: Map<String, String>, english: String): String =
    byLanguage[stringResource(Res.string.city_language)] ?: english

@Composable
internal fun cityName(city: CityUi): String = localText(city.localNames, city.name)

@Composable
internal fun filmTitle(film: FilmUi): String = localText(film.localTitles, film.title)

@Composable
internal fun filmDescription(film: FilmUi): String = localText(film.localDescriptions, film.description)

/** "Drama · 1 h 48 min · 12+" */
@Composable
internal fun filmFacts(film: FilmUi): String = listOfNotNull(
    film.genre?.let { genreText(it) },
    durationText(film.minutes),
    if (film.minAge > 0) stringResource(Res.string.film_age, film.minAge) else null,
).joinToString(" · ")

@Composable
private fun genreText(genre: FilmGenreUi): String = stringResource(
    when (genre) {
        FilmGenreUi.Adventure -> Res.string.genre_adventure
        FilmGenreUi.Comedy -> Res.string.genre_comedy
        FilmGenreUi.Drama -> Res.string.genre_drama
        FilmGenreUi.Family -> Res.string.genre_family
        FilmGenreUi.Horror -> Res.string.genre_horror
        FilmGenreUi.Mystery -> Res.string.genre_mystery
        FilmGenreUi.ScienceFiction -> Res.string.genre_science_fiction
        FilmGenreUi.Thriller -> Res.string.genre_thriller
    },
)

@Composable
internal fun routeText(from: CityUi, to: CityUi): String =
    stringResource(Res.string.route, cityName(from), cityName(to))

/** What the event is called in a list. */
@Composable
internal fun eventTitle(event: EventUi): String = event.train?.let { routeText(it.from, it.to) }
    ?: event.film?.let { localText(it.localTitles, event.title) }
    ?: event.title

/** What is said of a [film] in other words than of a [train]. */
@Composable
internal fun textByKind(event: EventUi?, train: StringResource, film: StringResource): String =
    stringResource(if (event?.film != null) film else train)

/** "Car 2, seat 13", or "Row 5, seat 12" in a hall. */
@Composable
internal fun seatPlaceText(section: String, row: String?, number: String): String =
    if (row == null) {
        stringResource(Res.string.seat_place, section, number)
    } else {
        stringResource(Res.string.seat_in_row, row, number)
    }

internal fun timeText(time: WallTimeUi): String = clockTime(time.hour, time.minute)

@Composable
internal fun timeAndDayText(time: WallTimeUi): String =
    stringResource(Res.string.time_and_day, timeText(time), PlazaStrings.shortDate(time.date))

@Composable
internal fun durationText(minutes: Int): String {
    val hours = minutes / MINUTES_IN_HOUR
    val rest = minutes % MINUTES_IN_HOUR
    return when {
        hours == 0 -> stringResource(Res.string.duration_minutes, rest)
        rest == 0 -> stringResource(Res.string.duration_hours, hours)
        else -> stringResource(Res.string.duration_hours_minutes, hours, rest)
    }
}

/** "9:41" */
internal fun countdownText(seconds: Int): String =
    "${seconds / SECONDS_IN_MINUTE}:${(seconds % SECONDS_IN_MINUTE).toString().padStart(2, '0')}"

@Composable
internal fun seatClassText(seatClass: SeatClassUi): String = stringResource(
    when (seatClass) {
        SeatClassUi.First -> Res.string.class_first
        SeatClassUi.Second -> Res.string.class_second
        SeatClassUi.LowerBerth -> Res.string.class_lower_berth
        SeatClassUi.UpperBerth -> Res.string.class_upper_berth
        SeatClassUi.Standard -> Res.string.class_standard
        SeatClassUi.Comfort -> Res.string.class_comfort
        SeatClassUi.Other -> Res.string.class_other
    },
)

private const val MINUTES_IN_HOUR = 60
private const val SECONDS_IN_MINUTE = 60
