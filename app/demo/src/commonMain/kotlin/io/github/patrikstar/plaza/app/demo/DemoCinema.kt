package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.FilmGenres
import io.github.patrikstar.plaza.feature.tickets.contract.FilmResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PosterMotifs
import io.github.patrikstar.plaza.feature.tickets.contract.PosterResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingResponse
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** A film in a hall, at the same time every day. */
internal class DemoShowing(
    val film: FilmResponse,
    private val hall: String,
    private val startsAt: LocalTime,
    priceMinor: Long,
) : DemoEventSeries(DemoSeatPlan.ofHall(hall), priceMinor) {
    override val key: String = "film$hall" + "$startsAt".replace(":", "")

    override fun on(day: LocalDate): EventResponse {
        val moment = day.momentOf(startsAt, TicketsTimeZone)
        return EventResponse(
            id = idOn(day),
            kind = EventKinds.FILM,
            title = film.title,
            startsAt = moment.toEpochMilliseconds(),
            timeZone = KYIV_TIME,
            planId = plan.drawing.id,
            film = ShowingResponse(
                filmId = film.id,
                localTitles = film.localTitles,
                hall = hall,
                endsAt = (moment + film.minutes.minutes).toEpochMilliseconds(),
            ),
        )
    }
}

/** The same as in `server/tickets`. */
internal val demoFilms: List<FilmResponse> = listOf(
    FilmResponse(
        id = "quiet-orbit",
        title = "Quiet Orbit",
        localTitles = mapOf("uk" to "Тиха орбіта"),
        description =
            "The last engineer on an old station hears a voice on a channel that was closed thirty years ago.",
        localDescriptions = mapOf(
            "uk" to "Остання інженерка старої станції чує голос на каналі, який закрили тридцять років тому.",
        ),
        genre = FilmGenres.SCIENCE_FICTION,
        minutes = 124,
        minAge = 12,
        poster = PosterResponse(PosterMotifs.PLANET, "#1B1F4B", "#6C4AB6"),
    ),
    FilmResponse(
        id = "snow-above-clouds",
        title = "Snow Above the Clouds",
        localTitles = mapOf("uk" to "Сніг над хмарами"),
        description =
            "Two sisters who haven’t spoken for years climb the mountain their father never came back from.",
        localDescriptions = mapOf(
            "uk" to "Дві сестри, які роками не розмовляли, підіймаються на гору, з якої не повернувся їхній батько.",
        ),
        genre = FilmGenres.ADVENTURE,
        minutes = 116,
        minAge = 12,
        poster = PosterResponse(PosterMotifs.MOUNTAINS, "#2E6F9E", "#BFD9E8"),
    ),
    FilmResponse(
        id = "ninth-lighthouse",
        title = "The Ninth Lighthouse",
        localTitles = mapOf("uk" to "Дев’ятий маяк"),
        description = "A keeper counts eight lights along the coast every night. One evening there are nine.",
        localDescriptions = mapOf(
            "uk" to "Доглядач щоночі рахує вісім вогнів уздовж берега. Одного вечора їх стає дев’ять.",
        ),
        genre = FilmGenres.DRAMA,
        minutes = 108,
        minAge = 12,
        poster = PosterResponse(PosterMotifs.LIGHTHOUSE, "#123C4A", "#E08E45"),
    ),
    FilmResponse(
        id = "night-tram",
        title = "Night Tram No. 6",
        localTitles = mapOf("uk" to "Нічний трамвай № 6"),
        description = "The driver of the last tram finds that one passenger has not left it for a week.",
        localDescriptions = mapOf(
            "uk" to "Водійка останнього трамвая помічає, що один пасажир не виходить із нього вже тиждень.",
        ),
        genre = FilmGenres.THRILLER,
        minutes = 102,
        minAge = 16,
        poster = PosterResponse(PosterMotifs.CITY, "#16161F", "#8C2F39"),
    ),
    FilmResponse(
        id = "fox-who-counted",
        title = "The Fox Who Counted Trees",
        localTitles = mapOf("uk" to "Лисиця, що рахувала дерева"),
        description = "A little fox learns to count so that nobody can take the forest away unnoticed.",
        localDescriptions = mapOf(
            "uk" to "Маленька лисиця вчиться рахувати, щоб ніхто не зміг непомітно забрати ліс.",
        ),
        genre = FilmGenres.FAMILY,
        minutes = 84,
        minAge = 0,
        poster = PosterResponse(PosterMotifs.FOREST, "#F2B950", "#3B7A57"),
    ),
    FilmResponse(
        id = "balloon-for-grandma",
        title = "A Balloon for Grandma",
        localTitles = mapOf("uk" to "Куля для бабусі"),
        description = "For her eightieth birthday Grandma wants to fly to the sea, and she won’t take a plane.",
        localDescriptions = mapOf(
            "uk" to "На вісімдесятиріччя бабуся хоче полетіти до моря, але тільки не літаком.",
        ),
        genre = FilmGenres.COMEDY,
        minutes = 95,
        minAge = 6,
        poster = PosterResponse(PosterMotifs.BALLOON, "#5BB5D6", "#F7D9A3"),
    ),
    FilmResponse(
        id = "yesterday-at-noon",
        title = "Yesterday at Noon",
        localTitles = mapOf("uk" to "Учора опівдні"),
        description = "Every clock in a small town stops at the same minute, and nobody remembers what happened then.",
        localDescriptions = mapOf(
            "uk" to "Усі годинники містечка зупиняються на тій самій хвилині, і ніхто не пам’ятає, що тоді сталося.",
        ),
        genre = FilmGenres.MYSTERY,
        minutes = 119,
        minAge = 16,
        poster = PosterResponse(PosterMotifs.CLOCK, "#4A3B2A", "#C9A227"),
    ),
    FilmResponse(
        id = "mask-maker",
        title = "The Mask Maker",
        localTitles = mapOf("uk" to "Майстер масок"),
        description = "He makes faces for the theatre. Lately they have begun to look back.",
        localDescriptions = mapOf(
            "uk" to "Він робить обличчя для театру. Останнім часом вони почали дивитися у відповідь.",
        ),
        genre = FilmGenres.HORROR,
        minutes = 111,
        minAge = 18,
        poster = PosterResponse(PosterMotifs.MASK, "#0E0B16", "#5E1742"),
    ),
)

internal val demoShowings: List<DemoShowing> = listOf(
    showing("1", "10:00", "fox-who-counted", 130_00),
    showing("1", "12:00", "snow-above-clouds", 130_00),
    showing("1", "14:30", "quiet-orbit", 160_00),
    showing("1", "17:10", "snow-above-clouds", 180_00),
    showing("1", "19:40", "quiet-orbit", 200_00),
    showing("2", "10:30", "balloon-for-grandma", 130_00),
    showing("2", "12:40", "fox-who-counted", 130_00),
    showing("2", "14:40", "ninth-lighthouse", 160_00),
    showing("2", "17:00", "night-tram", 180_00),
    showing("2", "19:15", "yesterday-at-noon", 200_00),
    showing("2", "21:45", "night-tram", 180_00),
    showing("3", "11:00", "ninth-lighthouse", 150_00),
    showing("3", "13:20", "balloon-for-grandma", 150_00),
    showing("3", "15:30", "yesterday-at-noon", 180_00),
    showing("3", "18:00", "ninth-lighthouse", 220_00),
    showing("3", "20:20", "mask-maker", 220_00),
    showing("3", "22:40", "mask-maker", 200_00),
)

private fun showing(hall: String, startsAt: String, filmId: String, priceMinor: Long) =
    DemoShowing(demoFilms.first { it.id == filmId }, hall, LocalTime.parse(startsAt), priceMinor)
