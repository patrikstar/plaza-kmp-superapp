package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.tickets.contract.LayoutResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.SeatResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SectionResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeKinds
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeResponse

/** A seat of a plan and where it is. */
internal class DemoSeat(
    val id: String,
    val section: String,
    val row: String?,
    val number: String,
    val seatClass: String,
)

/** The carriages of a train or a hall, drawn as in `server/tickets`. */
internal class DemoSeatPlan private constructor(val drawing: PlanResponse) {
    /** In the order of the plan, by id. */
    val seats: Map<String, DemoSeat> = drawing.sections.flatMap { section ->
        drawing.layouts.single { it.id == section.layoutId }.seats.map {
            DemoSeat(section.seatId(it), section.name, it.row, it.number, it.seatClass)
        }
    }.associateBy { it.id }

    companion object {
        val Day = train("demo-day", listOf(firstClass()) + List(4) { secondClass() })
        val Night = train("demo-night", List(6) { compartments() })

        private val halls = listOf(
            hall("1", rows = 12, seatsAcross = listOf(4, 8, 4)),
            hall("2", rows = 10, seatsAcross = listOf(7, 7)),
            hall("3", rows = 7, seatsAcross = listOf(5, 5)),
        )

        fun ofHall(hall: String): DemoSeatPlan = halls.single { it.drawing.sections.single().name == hall }

        fun find(id: String): DemoSeatPlan? = (halls + Day + Night).firstOrNull { it.drawing.id == id }

        private fun train(id: String, carriages: List<LayoutResponse>) = DemoSeatPlan(
            PlanResponse(
                id = id,
                sections = carriages.mapIndexed { index, layout ->
                    "${index + 1}".let { SectionResponse(it, it, layout.id) }
                },
                layouts = carriages.distinctBy { it.id },
            ),
        )

        private fun hall(number: String, rows: Int, seatsAcross: List<Int>): DemoSeatPlan {
            val layout = rowsInFrontOfAScreen(rows, seatsAcross)
            val section = SectionResponse(number, number, layout.id)
            return DemoSeatPlan(PlanResponse("demo-hall-$number", listOf(section), listOf(layout)))
        }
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

/** Blocks of seats with aisles between them. The last rows are the best. */
private fun rowsInFrontOfAScreen(rows: Int, seatsAcross: List<Int>): LayoutResponse {
    val across = seatsAcross.sum()
    // How many aisles are to the left of each place in a row.
    val aislesBefore = seatsAcross.flatMapIndexed { block, seats -> List(seats) { block } }
    fun left(place: Int) = ROW_NUMBER + place * (SEAT + GAP) + aislesBefore[place] * AISLE
    val width = left(across - 1) + SEAT + ROW_NUMBER
    val firstRowTop = MARGIN + SCREEN + SCREEN_DISTANCE
    return LayoutResponse(
        id = "hall",
        width = width,
        height = firstRowTop + rows * (SEAT + ROW_GAP) - ROW_GAP + MARGIN,
        seats = List(rows * across) { index ->
            val row = index / across
            SeatResponse(
                number = "${index % across + 1}",
                seatClass = if (row >= rows - COMFORT_ROWS) SeatClasses.COMFORT else SeatClasses.STANDARD,
                x = left(index % across),
                y = firstRowTop + row * (SEAT + ROW_GAP),
                width = SEAT,
                height = SEAT,
                row = "${row + 1}",
            )
        },
        shapes = listOf(ShapeResponse(ShapeKinds.SCREEN, width / 8, MARGIN, width - 2 * (width / 8), SCREEN)),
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
private const val ROW_NUMBER = 12
private const val ROW_GAP = 4
private const val SCREEN = 4
private const val SCREEN_DISTANCE = 12
private const val COMFORT_ROWS = 2
