package io.github.patrikstar.plaza.feature.budget.ui.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaMotion

/** One arc of [DonutChart]: [fraction] of the whole, `0..1`. */
internal data class DonutSegment(val fraction: Float, val color: Color)

/**
 * A ring of [segments] drawn on Canvas (ADR-026), clockwise from 12 o'clock, over a muted track. The segments grow in
 * when they change. Screen readers hear only [contentDescription]: arcs mean nothing to them, the category list below
 * the chart carries the same numbers. [center] sits in the hole (e.g. the month's total).
 */
@Composable
internal fun DonutChart(
    segments: List<DonutSegment>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = DefaultSize,
    thickness: Dp = DefaultThickness,
    center: @Composable BoxScope.() -> Unit = {},
) {
    // Previews are static: draw the final state there instead of the first frame of the animation.
    val isPreview = LocalInspectionMode.current
    val reveal = remember { Animatable(if (isPreview) 1f else 0f) }
    LaunchedEffect(segments) {
        if (isPreview) return@LaunchedEffect
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(durationMillis = PlazaMotion.slowMillis, easing = PlazaMotion.easingStandard))
    }
    val track = PlazaTheme.colors.surfaceMuted
    Box(
        modifier = modifier.size(size).clearAndSetSemantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(track, 0f, FULL_CIRCLE, useCenter = false, topLeft, arcSize, style = Stroke(stroke))
            drawSegments(segments, reveal.value, topLeft, arcSize, Stroke(stroke))
        }
        Box(Modifier.padding(thickness + 8.dp), contentAlignment = Alignment.Center, content = center)
    }
}

private fun DrawScope.drawSegments(
    segments: List<DonutSegment>,
    reveal: Float,
    topLeft: Offset,
    arcSize: Size,
    stroke: Stroke,
) {
    val visible = segments.filter { it.fraction > 0f }
    // A lone segment is a full ring: a gap would read as "something is missing".
    val gap = if (visible.size > 1) GAP_DEGREES else 0f
    var start = START_ANGLE
    visible.forEach { segment ->
        val sweep = segment.fraction * FULL_CIRCLE * reveal
        val drawn = (sweep - gap).coerceAtLeast(MIN_SWEEP_DEGREES.coerceAtMost(sweep))
        drawArc(segment.color, start + gap / 2, drawn, useCenter = false, topLeft, arcSize, style = stroke)
        start += sweep
    }
}

private const val FULL_CIRCLE = 360f
private const val START_ANGLE = -90f
private const val GAP_DEGREES = 2f

/** A tiny category stays visible as a sliver instead of vanishing into the gap. */
private const val MIN_SWEEP_DEGREES = 1f

private val DefaultSize = 200.dp
private val DefaultThickness = 22.dp

@Preview
@Composable
private fun DonutChartPreview() {
    PlazaTheme(darkTheme = true) {
        val colors = PlazaTheme.colors
        DonutChart(
            segments = listOf(
                DonutSegment(0.45f, colors.chartSeries1),
                DonutSegment(0.3f, colors.chartSeries2),
                DonutSegment(0.2f, colors.chartSeries3),
                DonutSegment(0.05f, colors.chartSeries4),
            ),
            contentDescription = "Spent ₴ 12 400,00",
        )
    }
}
