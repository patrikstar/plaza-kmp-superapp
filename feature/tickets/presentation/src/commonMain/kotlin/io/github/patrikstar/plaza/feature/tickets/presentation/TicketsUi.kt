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
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** @property name in English. @property localNames by language, ISO 639; the UI knows which one is shown. */
public data class CityUi(val id: String, val name: String, val localNames: Map<String, String>)

/** What the clock on the wall shows there. */
public data class WallTimeUi(val date: DateUi, val hour: Int, val minute: Int)

/**
 * @property title for an event of a kind this app doesn't know.
 * @property train `null` for such an event, like [film].
 */
public data class EventUi(
    val title: String,
    val startsAt: WallTimeUi,
    val train: TrainUi? = null,
    val film: FilmShowingUi? = null,
)

/** @property arrivesAt by the clock where it arrives. */
public data class TrainUi(
    val number: String,
    val from: CityUi,
    val to: CityUi,
    val arrivesAt: WallTimeUi,
    val minutesOnTheWay: Int,
)

/** @property localTitles by language, ISO 639. @property hall its number. */
public data class FilmShowingUi(val localTitles: Map<String, String>, val hall: String, val endsAt: WallTimeUi)

public enum class SeatClassUi { First, Second, LowerBerth, UpperBerth, Standard, Comfort, Other }

/** @property price formatted. @property row in a hall. @property qrText what its QR code says; `null` when it isn't valid. */
public data class TicketUi(
    val seatId: String,
    val section: String,
    val number: String,
    val seatClass: SeatClassUi,
    val price: String,
    val qrText: String?,
    val row: String? = null,
)

internal fun City.toUi() = CityUi(id, name, localNames)

internal fun TicketEvent.toUi() = EventUi(
    title = title,
    startsAt = startsAt.onTheWall(timeZone),
    train = train?.toUi(startsAt),
    film = film?.let { FilmShowingUi(it.localTitles, it.hall, it.endsAt.onTheWall(timeZone)) },
)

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
    SeatClass.Standard -> SeatClassUi.Standard
    SeatClass.Comfort -> SeatClassUi.Comfort
    SeatClass.Other -> SeatClassUi.Other
}

internal fun Ticket.toUi(formatter: MoneyFormatter) =
    TicketUi(seatId, section, number, seatClass.toUi(), formatter.formatAbsolute(price), qrText, row)

/** A ticket is needed until the end. */
internal fun TicketOrder.isComing(now: Instant): Boolean = event.endsAt > now

/** @property daysLeft `0` is today. */
public data class DayItem(val epochDay: Long, val daysLeft: Int, val date: DateUi)

/** Today in [timeZone] and the days after it, [count] in all. */
internal fun daysFrom(now: Instant, timeZone: TimeZone, count: Int): List<DayItem> {
    val today = now.toLocalDateTime(timeZone).date
    return List(count) { left ->
        val day = today.plus(left, DateTimeUnit.DAY)
        DayItem(day.toEpochDays(), daysLeft = left, date = day.toUi())
    }
}

/** The seconds left until [moment], every second; the last one is `0`. */
internal fun secondsUntil(moment: Instant, now: Now): Flow<Int> = flow {
    do {
        val left = (moment - now()).inWholeSecondsRoundedUp().coerceAtLeast(0)
        emit(left)
        delay(1.seconds)
    } while (left > 0)
}
