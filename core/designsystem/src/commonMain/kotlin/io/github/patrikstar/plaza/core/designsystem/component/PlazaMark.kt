package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme

/**
 * The Plaza mark in its circle, as on the splash screen. Decorative: screen readers skip it, so the name belongs next
 * to it. Geometry and colors are the brand's (`design/brand/README.md`), the same in light and dark.
 */
@Composable
public fun PlazaMark(modifier: Modifier = Modifier) {
    Canvas(modifier.size(MarkSize)) {
        drawCircle(CircleColor)
        drawDots(DotColor, unit = size.minDimension / TILE)
    }
}

/**
 * The dots of the [PlazaMark] without its circle, for a small one next to text. White dots need the circle, so these are
 * in the brand color. Decorative as well.
 */
@Composable
internal fun PlazaMarkDots(modifier: Modifier = Modifier) {
    val color = PlazaTheme.colors.brandPrimary
    Canvas(modifier) {
        drawDots(color, unit = size.minDimension / (2 * (DOT_DISTANCE + DOT_RADIUS)))
    }
}

private fun DrawScope.drawDots(color: Color, unit: Float) {
    repeat(DOTS) { index ->
        rotate(index * 360f / DOTS) {
            drawCircle(color, DOT_RADIUS * unit, center - Offset(x = 0f, y = DOT_DISTANCE * unit))
        }
    }
    drawCircle(CenterColor, CENTER_RADIUS * unit)
}

/** The size of the circle on the system splash screen. */
private val MarkSize = 160.dp

private val CircleColor = Color(0xFF4B4BE0)
private val DotColor = Color(0xFFFFFFFF)
private val CenterColor = Color(0xFF2EE6A6)

private const val TILE = 120f
private const val DOTS = 4
private const val DOT_RADIUS = 10f
private const val DOT_DISTANCE = 28f
private const val CENTER_RADIUS = 12f

@Preview
@Composable
private fun PlazaMarkPreview() {
    PlazaTheme(darkTheme = true) { PlazaMark() }
}
