package io.github.patrikstar.plaza.feature.tickets.ui

import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmGenreUi
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmShowingUi
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmUi
import io.github.patrikstar.plaza.feature.tickets.presentation.PosterMotifUi
import io.github.patrikstar.plaza.feature.tickets.presentation.PosterUi
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TicketUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TrainUi
import io.github.patrikstar.plaza.feature.tickets.presentation.WallTimeUi

/** What the previews of several screens show. */
internal object PreviewTickets {
    val kyiv = CityUi("KYI", "Kyiv", mapOf("uk" to "Київ"))
    val lviv = CityUi("LVI", "Lviv", mapOf("uk" to "Львів"))
    private val january3 = DateUi(year = 2027, month = 1, day = 3)
    private val january4 = DateUi(year = 2027, month = 1, day = 4)

    val dayTrain = EventUi(
        title = "Train 101 Kyiv – Lviv",
        startsAt = WallTimeUi(january3, hour = 6, minute = 45),
        train = TrainUi("101", kyiv, lviv, WallTimeUi(january3, hour = 12, minute = 40), minutesOnTheWay = 355),
    )
    val nightTrain = EventUi(
        title = "Train 201 Kyiv – Lviv",
        startsAt = WallTimeUi(january3, hour = 22, minute = 25),
        train = TrainUi("201", kyiv, lviv, WallTimeUi(january4, hour = 6, minute = 45), minutesOnTheWay = 500),
    )

    val films = listOf(
        film("Quiet Orbit", FilmGenreUi.ScienceFiction, PosterMotifUi.Planet, 0x1B1F4B, 0x6C4AB6),
        film("Snow Above the Clouds", FilmGenreUi.Adventure, PosterMotifUi.Mountains, 0x2E6F9E, 0xBFD9E8),
        film("The Ninth Lighthouse", FilmGenreUi.Drama, PosterMotifUi.Lighthouse, 0x123C4A, 0xE08E45),
        film("Night Tram No. 6", FilmGenreUi.Thriller, PosterMotifUi.City, 0x16161F, 0x8C2F39),
        film("The Fox Who Counted Trees", FilmGenreUi.Family, PosterMotifUi.Forest, 0xF2B950, 0x3B7A57),
        film("A Balloon for Grandma", FilmGenreUi.Comedy, PosterMotifUi.Balloon, 0x5BB5D6, 0xF7D9A3),
        film("Yesterday at Noon", FilmGenreUi.Mystery, PosterMotifUi.Clock, 0x4A3B2A, 0xC9A227),
        film("The Mask Maker", FilmGenreUi.Horror, PosterMotifUi.Mask, 0x0E0B16, 0x5E1742),
    )

    private fun film(title: String, genre: FilmGenreUi, motif: PosterMotifUi, topColor: Int, bottomColor: Int) = FilmUi(
        id = title,
        title = title,
        localTitles = emptyMap(),
        description = "The last engineer on an old station hears a voice on a channel that was closed long ago.",
        localDescriptions = emptyMap(),
        genre = genre,
        minutes = 124,
        minAge = 12,
        poster = PosterUi(motif, topColor, bottomColor),
    )

    val showing = EventUi(
        title = "Quiet Orbit",
        startsAt = WallTimeUi(january3, hour = 19, minute = 40),
        film = FilmShowingUi(emptyMap(), hall = "1", endsAt = WallTimeUi(january3, hour = 21, minute = 44)),
    )
    val filmTickets = listOf("7", "8").map { number ->
        TicketUi(
            seatId = "1-5-$number",
            section = "1",
            number = number,
            seatClass = SeatClassUi.Standard,
            price = "₴ 200,00",
            qrText = "plaza://tickets/kJ3x9fQ2LmN8vR5tYw1Zb$number",
            row = "5",
        )
    }

    val tickets = listOf("13", "14").map { number ->
        TicketUi(
            seatId = "2-$number",
            section = "2",
            number = number,
            seatClass = SeatClassUi.Second,
            price = "₴ 649,00",
            qrText = "plaza://tickets/kJ3x9fQ2LmN8vR5tYw1Zb$number",
        )
    }
}
