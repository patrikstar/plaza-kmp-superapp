package io.github.patrikstar.plaza.feature.tickets.presentation

import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.common.time.inWholeSecondsRoundedUp
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.core.presentation.format.toUi
import io.github.patrikstar.plaza.feature.tickets.domain.City
import io.github.patrikstar.plaza.feature.tickets.domain.SeatClass
import io.github.patrikstar.plaza.feature.tickets.domain.Ticket
import io.github.patrikstar.plaza.feature.tickets.domain.TicketEvent
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TrainTrip
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** @property name in English. @property localNames by language, ISO 639; the UI knows which one is shown. */
public data class CityUi(val id: String, val name: String, val localNames: Map<String, String>)

/** What the clock on the wall shows there. */
public data class WallTimeUi(val date: DateUi, val hour: Int, val minute: Int)

/**
 * @property title for an event of a kind this app doesn't know.
 * @property train `null` for such an event.
 */
public data class EventUi(val title: String, val startsAt: WallTimeUi, val train: TrainUi?)

/** @property arrivesAt by the clock where it arrives. */
public data class TrainUi(
    val number: String,
    val from: CityUi,
    val to: CityUi,
    val arrivesAt: WallTimeUi,
    val minutesOnTheWay: Int,
)

public enum class SeatClassUi { First, Second, LowerBerth, UpperBerth, Other }

/** @property price formatted. @property qrText what its QR code says; `null` when it isn't valid. */
public data class TicketUi(
    val seatId: String,
    val section: String,
    val number: String,
    val seatClass: SeatClassUi,
    val price: String,
    val qrText: String?,
)

internal fun City.toUi() = CityUi(id, name, localNames)

internal fun TicketEvent.toUi() = EventUi(title, startsAt.onTheWall(timeZone), train?.toUi(startsAt))

private fun TrainTrip.toUi(startsAt: Instant) = TrainUi(
    number = number,
    from = from.toUi(),
    to = to.toUi(),
    arrivesAt = arrivesAt.onTheWall(to.timeZone),
    minutesOnTheWay = (arrivesAt - startsAt).inWholeMinutes.toInt(),
)

private fun Instant.onTheWall(timeZone: TimeZone): WallTimeUi =
    toLocalDateTime(timeZone).let { WallTimeUi(it.date.toUi(), it.hour, it.minute) }

internal fun SeatClass.toUi(): SeatClassUi = when (this) {
    SeatClass.First -> SeatClassUi.First
    SeatClass.Second -> SeatClassUi.Second
    SeatClass.LowerBerth -> SeatClassUi.LowerBerth
    SeatClass.UpperBerth -> SeatClassUi.UpperBerth
    SeatClass.Other -> SeatClassUi.Other
}

internal fun Ticket.toUi(formatter: MoneyFormatter) =
    TicketUi(seatId, section, number, seatClass.toUi(), formatter.formatAbsolute(price), qrText)

/** A ticket is needed until the end of the way. */
internal fun TicketOrder.isComing(now: Instant): Boolean = (event.train?.arrivesAt ?: event.startsAt) > now

/** The seconds left until [moment], every second; the last one is `0`. */
internal fun secondsUntil(moment: Instant, now: Now): Flow<Int> = flow {
    do {
        val left = (moment - now()).inWholeSecondsRoundedUp().coerceAtLeast(0)
        emit(left)
        delay(1.seconds)
    } while (left > 0)
}
