package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.LayoutResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.SeatResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SectionResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeKinds
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeResponse

/** A seat and where it is. */
internal class PlannedSeat(val id: String, val section: String, val number: String, val seatClass: String)

internal class Plan(val drawing: PlanResponse) {
    /** In the order of the plan, by id. */
    val seats: Map<String, PlannedSeat> = drawing.sections.flatMap { section ->
        drawing.layouts.single { it.id == section.layoutId }.seats.map {
            PlannedSeat(section.seatId(it), section.name, it.number, it.seatClass)
        }
    }.associateBy { it.id }

    val seatClasses: Set<String> = seats.values.mapTo(mutableSetOf()) { it.seatClass }
}

/** The apps keep a plan forever: a changed one needs a new id, and the old one stays for the tickets that name it. */
internal object Plans {
    private val all: Map<String, Plan> = listOf(
        train("day-5", carriages = listOf(firstClass()) + List(4) { secondClass() }),
        train("night-6", carriages = List(6) { compartments() }),
    ).associateBy { it.drawing.id }

    fun find(id: String): Plan? = all[id]

    /** For an id of our own tables. */
    fun get(id: String): Plan = checkNotNull(find(id)) { "There is no plan $id" }
}

private fun train(id: String, carriages: List<LayoutResponse>) = Plan(
    PlanResponse(
        id = id,
        sections = carriages.mapIndexed { index, layout -> "${index + 1}".let { SectionResponse(it, it, layout.id) } },
        layouts = carriages.distinctBy { it.id },
    ),
)

private fun firstClass() = openCarriage("first", SeatClasses.FIRST, rows = 12, seatsAcross = listOf(2, 1))

private fun secondClass() = openCarriage("second", SeatClasses.SECOND, rows = 18, seatsAcross = listOf(2, 2))

/** Rows on both sides of an aisle, with tables in the middle of the carriage. */
private fun openCarriage(id: String, seatClass: String, rows: Int, seatsAcross: List<Int>): LayoutResponse {
    val (above, below) = seatsAcross
    val across = above + below
    fun left(row: Int) = MARGIN + row * (SEAT + GAP) + if (row >= rows / 2) TABLE + GAP else 0
    fun top(place: Int) = MARGIN + place * (SEAT + GAP) + if (place >= above) AISLE else 0
    val tableLeft = left(rows / 2) - TABLE - GAP
    val sides = listOf(top(0) to above, top(above) to below)
    return LayoutResponse(
        id = id,
        width = left(rows - 1) + SEAT + MARGIN,
        height = top(across - 1) + SEAT + MARGIN,
        seats = List(rows * across) { index ->
            SeatResponse("${index + 1}", seatClass, left(index / across), top(index % across), SEAT, SEAT)
        },
        shapes = sides.map { (top, seats) ->
            ShapeResponse(ShapeKinds.TABLE, tableLeft, top, TABLE, seats * (SEAT + GAP) - GAP)
        },
    )
}

/** Nine compartments with four berths each: the upper ones are drawn above the lower ones, the corridor is below. */
private fun compartments(): LayoutResponse {
    val compartmentWidth = WALL + 2 * (GAP + BERTH) + GAP
    val seats = List(COMPARTMENTS * BERTHS) { index ->
        val isUpper = index % 2 == 1
        val side = index % BERTHS / 2
        SeatResponse(
            number = "${index + 1}",
            seatClass = if (isUpper) SeatClasses.UPPER_BERTH else SeatClasses.LOWER_BERTH,
            x = index / BERTHS * compartmentWidth + WALL + GAP + side * (BERTH + GAP),
            y = if (isUpper) MARGIN else MARGIN + BERTH + GAP,
            width = BERTH,
            height = BERTH,
        )
    }
    val wallHeight = 2 * (MARGIN + BERTH) + GAP
    return LayoutResponse(
        id = "compartments",
        width = COMPARTMENTS * compartmentWidth + WALL,
        height = wallHeight + AISLE,
        seats = seats,
        shapes = List(COMPARTMENTS + 1) { ShapeResponse(ShapeKinds.WALL, it * compartmentWidth, 0, WALL, wallHeight) },
    )
}

private const val MARGIN = 4
private const val SEAT = 10
private const val GAP = 2
private const val AISLE = 10
private const val TABLE = 8
private const val WALL = 2
private const val BERTH = 14
private const val BERTHS = 4
private const val COMPARTMENTS = 9
