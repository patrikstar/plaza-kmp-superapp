package io.github.patrikstar.plaza.feature.tickets.ui.seats

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.abs

/**
 * Which part of a plan is seen, and how big. At first all of it.
 *
 * @property size of the window the plan is seen through, in pixels; all of the plan fits in it at a [zoom] of 1.
 * @property max makes a seat big enough for a finger; 1 when it already is.
 */
@Stable
internal class PlanZoom(private val size: Size, private val max: Float) {
    var zoom by mutableFloatStateOf(1f)
        private set

    /** Where the plan's corner is in the window. */
    var corner by mutableStateOf(Offset.Zero)
        private set

    val isPossible: Boolean get() = max > 1f
    val isAll: Boolean get() = zoom == 1f

    /** Seats are chosen only then: in a smaller plan the finger would cover several. */
    val isBigEnough: Boolean get() = zoom >= max * ENOUGH

    /** From the window to the plan at a [zoom] of 1. */
    fun toPlan(point: Offset): Offset = (point - corner) / zoom

    /** [focus] is a point of the window that stays where it is. */
    fun change(factor: Float, focus: Offset, pan: Offset = Offset.Zero) {
        val point = toPlan(focus)
        zoom = (zoom * factor).coerceIn(1f, max)
        corner = inside(focus - point * zoom + pan)
    }

    /** Whether there is more of the plan in that direction; if not, the finger scrolls the screen. */
    fun canPan(pan: Offset): Boolean {
        val moved = inside(corner + pan) - corner
        return if (abs(pan.x) > abs(pan.y)) moved.x != 0f else moved.y != 0f
    }

    suspend fun animateTo(target: Float, focus: Offset) {
        animate(initialValue = zoom, targetValue = target) { value, _ -> change(value / zoom, focus) }
    }

    suspend fun zoomIn(focus: Offset = Offset(size.width / 2, size.height / 2)) = animateTo(max, focus)

    suspend fun showAll() = animateTo(1f, Offset(size.width / 2, size.height / 2))

    private fun inside(corner: Offset) = Offset(
        x = corner.x.coerceIn(size.width * (1 - zoom), 0f),
        y = corner.y.coerceIn(size.height * (1 - zoom), 0f),
    )

    private companion object {
        const val ENOUGH = 0.8f
    }
}

@Composable
internal fun rememberPlanZoom(planId: String, size: Size, max: Float): PlanZoom =
    remember(planId, size, max) { PlanZoom(size, max) }
