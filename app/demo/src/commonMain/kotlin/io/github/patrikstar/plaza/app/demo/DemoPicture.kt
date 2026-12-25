package io.github.patrikstar.plaza.app.demo

import kotlin.math.hypot

/**
 * A photo for a made-up listing, drawn here so the app carries no picture files. Coordinates go from 0 to 1, from the top
 * left; a later shape covers an earlier one. Colors are `0xRRGGBB`.
 */
internal class DemoPicture(private val background: Int, private val shapes: List<Shape>) {

    /** A square PNG with a side of [side] pixels. */
    fun toPng(side: Int): ByteArray {
        val rows = ByteArray(side * (1 + side * CHANNELS))
        var at = 0
        for (row in 0 until side) {
            rows[at++] = 0 // This row isn't filtered.
            for (column in 0 until side) {
                val color = colorAt(column, row, side)
                for (shift in CHANNEL_SHIFTS) rows[at++] = (color shr shift).toByte()
            }
        }
        return encodePng(side, side, rows)
    }

    /** The average of a few points inside the pixel, so edges are smooth. */
    private fun colorAt(column: Int, row: Int, side: Int): Int {
        val points = SAMPLES.flatMap { dy -> SAMPLES.map { dx -> colorAt((column + dx) / side, (row + dy) / side) } }
        return CHANNEL_SHIFTS.fold(0) { color, shift ->
            color or (points.sumOf { (it shr shift) and 0xFF } / points.size shl shift)
        }
    }

    private fun colorAt(x: Double, y: Double): Int = shapes.lastOrNull { it.contains(x, y) }?.color ?: background

    sealed class Shape(val color: Int) {
        abstract fun contains(x: Double, y: Double): Boolean
    }

    class Box(color: Int, private val xs: ClosedRange<Double>, private val ys: ClosedRange<Double>) : Shape(color) {
        override fun contains(x: Double, y: Double) = x in xs && y in ys
    }

    /** A disc, or a ring with a hole of the radius [inner]. */
    class Circle(
        color: Int,
        private val x: Double,
        private val y: Double,
        private val radius: Double,
        private val inner: Double = 0.0,
    ) : Shape(color) {
        override fun contains(x: Double, y: Double) = hypot(x - this.x, y - this.y) in inner..radius
    }

    /** A line with round ends. */
    class Line(
        color: Int,
        private val x1: Double,
        private val y1: Double,
        private val x2: Double,
        private val y2: Double,
        private val width: Double,
    ) : Shape(color) {
        override fun contains(x: Double, y: Double): Boolean {
            val (dx, dy) = x2 - x1 to y2 - y1
            val along = (((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            return hypot(x - x1 - along * dx, y - y1 - along * dy) <= width / 2
        }
    }

    private companion object {
        const val CHANNELS = 3
        val CHANNEL_SHIFTS = listOf(16, 8, 0)
        val SAMPLES = listOf(0.25, 0.75)
    }
}
