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

/** A train that leaves every day. @property priceMinor of an ordinary seat, in [TICKETS_CURRENCY]. */
internal class DemoTrain(
    val number: String,
    val from: CityResponse,
    val to: CityResponse,
    private val departsAt: LocalTime,
    private val minutes: Int,
    val plan: DemoSeatPlan,
    private val priceMinor: Long,
) {
    /** The train of one [day], where it leaves. */
    fun on(day: LocalDate): EventResponse {
        val startsAt = day.atTime(departsAt)
            .toInstant(TimeZoneContext.System.get(from.timeZone), TransitionHandler.USE_OFFSET_BEFORE)
        return EventResponse(
            id = "$number-$day",
            kind = EventKinds.TRAIN,
            title = "Train $number ${from.name} – ${to.name}",
            startsAt = startsAt.toEpochMilliseconds(),
            timeZone = from.timeZone,
            planId = plan.drawing.id,
            train = TrainResponse(number, from.id, to.id, (startsAt + minutes.minutes).toEpochMilliseconds()),
        )
    }

    /** Whole hryvnias, by the server's rule. */
    fun priceMinor(seatClass: String): Long {
        val percent = when (seatClass) {
            SeatClasses.FIRST -> 160
            SeatClasses.UPPER_BERTH -> 85
            else -> 100
        }
        return priceMinor * percent / 100 / MINOR_IN_HRYVNIA * MINOR_IN_HRYVNIA
    }

    fun ticket(seat: DemoSeat) =
        TicketResponse(seat.id, seat.section, seat.number, seat.seatClass, priceMinor(seat.seatClass))

    private companion object {
        const val MINOR_IN_HRYVNIA = 100
    }
}

internal fun EventResponse.hasStarted(now: Instant): Boolean = startsAt <= now.toEpochMilliseconds()

internal const val TICKETS_CURRENCY = "UAH"

/** Where the demo's trains are at home. */
internal val TicketsTimeZone: TimeZone get() = TimeZoneContext.System.get(KYIV_TIME)

private const val KYIV_TIME = "Europe/Kyiv"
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
