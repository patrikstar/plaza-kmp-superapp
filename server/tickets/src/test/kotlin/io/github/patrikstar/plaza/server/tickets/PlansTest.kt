package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.LayoutResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeKinds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlansTest {

    private val plans = listOf("day-5", "night-6").map(Plans::get)
    private val halls = listOf("1", "2", "3").map(Plans::ofHall)

    @Test
    fun everySeatIsThereOnce() {
        assertEquals(listOf(36 + 4 * 72, 6 * 36), plans.map { it.seats.size })
        plans.forEach { plan ->
            assertEquals(
                plan.drawing.sections.sumOf { section ->
                    plan.layout(section.layoutId).seats.size
                },
                plan.seats.size,
            )
        }
        assertEquals(setOf(SeatClasses.FIRST, SeatClasses.SECOND), plans[0].seatClasses)
        assertEquals(setOf(SeatClasses.LOWER_BERTH, SeatClasses.UPPER_BERTH), plans[1].seatClasses)
    }

    @Test
    fun nothingLiesOnAnythingElseOrOutside() {
        (plans + halls).flatMap { it.drawing.layouts }.forEach { layout ->
            val boxes = layout.seats.map { Box(it.x, it.y, it.width, it.height) } +
                layout.shapes.map { Box(it.x, it.y, it.width, it.height) }
            boxes.forEachIndexed { index, box ->
                assertTrue(box.isInside(layout), "$box is outside ${layout.id}")
                val other = boxes.drop(index + 1).find(box::touches)
                assertEquals(null, other, "$box in ${layout.id}")
            }
        }
    }

    @Test
    fun aHallHasRowsInFrontOfTheScreen() {
        assertEquals(listOf(12 * 16, 10 * 14, 7 * 10), halls.map { it.seats.size })
        halls.forEach { hall ->
            assertEquals(setOf(SeatClasses.STANDARD, SeatClasses.COMFORT), hall.seatClasses)
            val rows = hall.seats.values.groupBy { it.row }.values
            assertEquals(1, rows.map { it.size }.toSet().size, "All rows are equal")
            rows.forEach { row -> assertEquals(List(row.size) { "${it + 1}" }, row.map { it.number }) }
            assertTrue(rows.last().all { it.seatClass == SeatClasses.COMFORT })
            val layout = hall.drawing.layouts.single()
            val screen = layout.shapes.single { it.kind == ShapeKinds.SCREEN }
            assertTrue(layout.seats.all { it.y > screen.y + screen.height })
        }
        assertEquals("1-5-12", halls[0].seats.values.single { it.row == "5" && it.number == "12" }.id)
    }

    private fun Plan.layout(id: String) = drawing.layouts.single { it.id == id }

    private data class Box(val x: Int, val y: Int, val width: Int, val height: Int) {
        fun isInside(layout: LayoutResponse) =
            x >= 0 && y >= 0 && x + width <= layout.width && y + height <= layout.height

        fun touches(other: Box) =
            x < other.x + other.width && other.x < x + width && y < other.y + other.height && other.y < y + height
    }
}
