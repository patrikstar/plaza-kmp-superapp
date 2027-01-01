package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.tickets.contract.LayoutResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.SeatResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SectionResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeKinds
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeResponse

/** A seat of a plan and where it is. */
internal class DemoSeat(val id: String, val section: String, val number: String, val seatClass: String)

/** The carriages of a train, drawn as in `server/tickets`. */
internal class DemoSeatPlan(id: String, carriages: List<LayoutResponse>) {
    val drawing = PlanResponse(
        id = id,
        sections = carriages.mapIndexed { index, layout -> "${index + 1}".let { SectionResponse(it, it, layout.id) } },
        layouts = carriages.distinctBy { it.id },
    )

    /** In the order of the plan, by id. */
    val seats: Map<String, DemoSeat> = drawing.sections.zip(carriages).flatMap { (section, layout) ->
        layout.seats.map { DemoSeat(section.seatId(it), section.name, it.number, it.seatClass) }
    }.associateBy { it.id }

    companion object {
        val Day = DemoSeatPlan("demo-day", listOf(firstClass()) + List(4) { secondClass() })
        val Night = DemoSeatPlan("demo-night", List(6) { compartments() })

        fun find(id: String): DemoSeatPlan? = listOf(Day, Night).firstOrNull { it.drawing.id == id }
    }
}

private fun firstClass() = openCarriage("first", SeatClasses.FIRST, rows = 12, above = 2, below = 1)

private fun secondClass() = openCarriage("second", SeatClasses.SECOND, rows = 18, above = 2, below = 2)

/** Rows with [above] and [below] seats on the sides of an aisle, and tables in the middle of the carriage. */
private fun openCarriage(id: String, seatClass: String, rows: Int, above: Int, below: Int): LayoutResponse {
    val across = above + below
    fun left(row: Int) = MARGIN + row * (SEAT + GAP) + if (row >= rows / 2) TABLE + GAP else 0
    fun top(place: Int) = MARGIN + place * (SEAT + GAP) + if (place >= above) AISLE else 0
    fun table(top: Int, seats: Int) =
        ShapeResponse(ShapeKinds.TABLE, left(rows / 2) - TABLE - GAP, top, TABLE, seats * (SEAT + GAP) - GAP)
    return LayoutResponse(
        id = id,
        width = left(rows - 1) + SEAT + MARGIN,
        height = top(across - 1) + SEAT + MARGIN,
        seats = List(rows * across) { index ->
            SeatResponse("${index + 1}", seatClass, left(index / across), top(index % across), SEAT, SEAT)
        },
        shapes = listOf(table(top(0), above), table(top(above), below)),
    )
}

/** The upper berths are drawn above the lower ones, and the corridor is below. */
private fun compartments(): LayoutResponse {
    val compartmentWidth = WALL + 2 * (GAP + BERTH) + GAP
    val wallHeight = 2 * (MARGIN + BERTH) + GAP
    return LayoutResponse(
        id = "compartments",
        width = COMPARTMENTS * compartmentWidth + WALL,
        height = wallHeight + AISLE,
        seats = List(COMPARTMENTS * BERTHS) { index ->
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
        },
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
