package io.github.patrikstar.plaza.feature.tickets.ui

import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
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
