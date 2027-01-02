package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.tickets.contract.CityResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.TicketResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TrainResponse
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

/**
 * What happens every day at the same time: a train or a showing.
 *
 * @param ordinaryMinor the price of an ordinary seat, in [TICKETS_CURRENCY].
 */
internal abstract class DemoEventSeries(val plan: DemoSeatPlan, private val ordinaryMinor: Long) {
    /** Unique, and without a dash. */
    abstract val key: String

    /** The one of a [day], where it begins. */
    abstract fun on(day: LocalDate): EventResponse

    protected fun idOn(day: LocalDate): String = "$key-$day"

    /** Whole hryvnias, by the server's rule. */
    fun priceMinor(seatClass: String): Long {
        val percent = when (seatClass) {
            SeatClasses.FIRST -> 160
            SeatClasses.COMFORT -> 150
            SeatClasses.UPPER_BERTH -> 85
            else -> 100
        }
        return ordinaryMinor * percent / 100 / MINOR_IN_HRYVNIA * MINOR_IN_HRYVNIA
    }

    fun ticket(seat: DemoSeat) = TicketResponse(
        seatId = seat.id,
        section = seat.section,
        number = seat.number,
        seatClass = seat.seatClass,
        priceMinor = priceMinor(seat.seatClass),
        row = seat.row,
    )

    companion object {
        private const val MINOR_IN_HRYVNIA = 100

        /** By an id of [EventResponse]. */
        fun find(eventId: String): Pair<DemoEventSeries, EventResponse>? {
            val key = eventId.substringBefore('-')
            val series = (demoTrains + demoShowings).firstOrNull { it.key == key } ?: return null
            return series to series.on(LocalDate.parse(eventId.substringAfter('-')))
        }
    }
}

/** A train that leaves every day. */
internal class DemoTrain(
    val number: String,
    val from: CityResponse,
    val to: CityResponse,
    private val departsAt: LocalTime,
    private val minutes: Int,
    plan: DemoSeatPlan,
    priceMinor: Long,
) : DemoEventSeries(plan, priceMinor) {
    override val key: String get() = number

    override fun on(day: LocalDate): EventResponse {
        val startsAt = day.momentOf(departsAt, TimeZoneContext.System.get(from.timeZone))
        return EventResponse(
            id = idOn(day),
            kind = EventKinds.TRAIN,
            title = "Train $number ${from.name} – ${to.name}",
            startsAt = startsAt.toEpochMilliseconds(),
            timeZone = from.timeZone,
            planId = plan.drawing.id,
            train = TrainResponse(number, from.id, to.id, (startsAt + minutes.minutes).toEpochMilliseconds()),
        )
    }
}

internal fun LocalDate.momentOf(time: LocalTime, timeZone: TimeZone): Instant =
    atTime(time).toInstant(timeZone, TransitionHandler.USE_OFFSET_BEFORE)

internal fun EventResponse.hasStarted(now: Instant): Boolean = startsAt <= now.toEpochMilliseconds()

internal const val TICKETS_CURRENCY = "UAH"

/** Where the demo's trains are at home, and its cinema. */
internal val TicketsTimeZone: TimeZone get() = TimeZoneContext.System.get(KYIV_TIME)

internal const val KYIV_TIME = "Europe/Kyiv"
private const val WARSAW_TIME = "Europe/Warsaw"

internal val demoCities: List<CityResponse> = listOf(
    city("CHE", "Chernivtsi", "Чернівці"),
    city("DNI", "Dnipro", "Дніпро"),
    city("IVF", "Ivano-Frankivsk", "Івано-Франківськ"),
    city("KHA", "Kharkiv", "Харків"),
    city("KYI", "Kyiv", "Київ"),
    city("LVI", "Lviv", "Львів"),
    city("ODE", "Odesa", "Одеса"),
    city("POL", "Poltava", "Полтава"),
    city("PRZ", "Przemyśl", "Перемишль", WARSAW_TIME),
    city("TER", "Ternopil", "Тернопіль"),
    city("UZH", "Uzhhorod", "Ужгород"),
    city("VIN", "Vinnytsia", "Вінниця"),
    city("WAW", "Warsaw", "Варшава", WARSAW_TIME),
    city("ZAP", "Zaporizhzhia", "Запоріжжя"),
)

private fun city(id: String, name: String, ukrainian: String, timeZone: String = KYIV_TIME) =
    CityResponse(id, name, mapOf("uk" to ukrainian), timeZone)

/** Each goes there and, as the next number, back. */
internal val demoTrains: List<DemoTrain> = listOf(
    both(101, "KYI", "LVI", "06:45", "06:10", 355, DemoSeatPlan.Day, 649_00),
    both(103, "KYI", "LVI", "12:20", "11:50", 355, DemoSeatPlan.Day, 649_00),
    both(105, "KYI", "LVI", "17:35", "17:05", 355, DemoSeatPlan.Day, 649_00),
    both(107, "KYI", "KHA", "07:10", "07:25", 280, DemoSeatPlan.Day, 549_00),
    both(111, "KYI", "KHA", "18:20", "18:05", 280, DemoSeatPlan.Day, 549_00),
    both(113, "KYI", "ODE", "06:30", "06:05", 425, DemoSeatPlan.Day, 699_00),
    both(117, "KYI", "DNI", "07:35", "06:40", 345, DemoSeatPlan.Day, 599_00),
    both(121, "KYI", "POL", "08:05", "07:50", 185, DemoSeatPlan.Day, 399_00),
    both(125, "KYI", "VIN", "09:15", "06:55", 150, DemoSeatPlan.Day, 299_00),
    both(129, "KYI", "PRZ", "06:20", "13:25", 520, DemoSeatPlan.Day, 1_199_00),
    both(131, "KYI", "WAW", "05:50", "06:15", 930, DemoSeatPlan.Day, 1_899_00),
    both(133, "LVI", "PRZ", "08:30", "11:40", 170, DemoSeatPlan.Day, 599_00),
    both(137, "LVI", "TER", "09:40", "07:15", 105, DemoSeatPlan.Day, 219_00),
    both(141, "LVI", "IVF", "10:10", "06:35", 135, DemoSeatPlan.Day, 239_00),
    both(145, "DNI", "ZAP", "08:55", "06:25", 100, DemoSeatPlan.Day, 189_00),
    both(201, "KYI", "LVI", "22:25", "22:50", 500, DemoSeatPlan.Night, 749_00),
    both(205, "KYI", "UZH", "18:10", "17:20", 860, DemoSeatPlan.Night, 949_00),
    both(207, "KYI", "ODE", "21:55", "22:15", 560, DemoSeatPlan.Night, 779_00),
    both(209, "KYI", "CHE", "20:30", "19:05", 720, DemoSeatPlan.Night, 849_00),
    both(213, "LVI", "ODE", "20:55", "19:35", 690, DemoSeatPlan.Night, 869_00),
).flatten()

private fun both(
    number: Int,
    there: String,
    back: String,
    departsThere: String,
    departsBack: String,
    minutes: Int,
    plan: DemoSeatPlan,
    priceMinor: Long,
): List<DemoTrain> {
    val (from, to) = listOf(there, back).map { id -> demoCities.first { it.id == id } }
    return listOf(
        DemoTrain("$number", from, to, LocalTime.parse(departsThere), minutes, plan, priceMinor),
        DemoTrain("${number + 1}", to, from, LocalTime.parse(departsBack), minutes, plan, priceMinor),
    )
}
