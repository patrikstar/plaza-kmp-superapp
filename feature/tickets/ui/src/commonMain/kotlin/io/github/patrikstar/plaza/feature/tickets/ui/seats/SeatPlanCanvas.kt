package io.github.patrikstar.plaza.feature.tickets.ui.seats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.AreaUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatStatusUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SectionPlanUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.ShapeKindUi

/**
 * The plan of a carriage, as the server draws it (ADR-056). A seat's state has a shape besides its color: a cross for a taken
 * one and a check mark for mine. A screen reader gets [contentDescription], and the list of seats instead.
 */
@Composable
internal fun SeatPlanCanvas(
    plan: SectionPlanUi,
    contentDescription: String,
    onSeatClick: (seatId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A carriage is longer than a phone is wide, so it stands.
    val isTurned = plan.width > plan.height
    val width = if (isTurned) plan.height else plan.width
    val height = if (isTurned) plan.width else plan.height
    val measurer = rememberTextMeasurer(cacheSize = plan.seats.size * 2)
    val colors = planColors()
    val numberStyle = PlazaTheme.typography.label
    val currentPlan by rememberUpdatedState(plan)
    val currentOnSeatClick by rememberUpdatedState(onSeatClick)

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val unit = min(MaxUnit, maxWidth / width)
        Canvas(
            Modifier
                .size(unit * width, unit * height)
                // A wall at the end would otherwise square off the corner.
                .clip(RoundedCornerShape(SeatCorner * 2))
                .semantics { this.contentDescription = contentDescription }
                .pointerInput(isTurned, unit) {
                    detectTapGestures { tap ->
                        currentPlan.seats.firstOrNull {
                            it.area.toRect(unit.toPx(), isTurned).inflate(TapMargin.toPx()).contains(tap)
                        }
                            ?.let { currentOnSeatClick(it.id) }
                    }
                },
        ) {
            val pixels = unit.toPx()
            drawRect(colors.carriage)
            plan.shapes.forEach { shape ->
                val rect = shape.area.toRect(pixels, isTurned)
                drawRect(if (shape.kind == ShapeKindUi.Wall) colors.wall else colors.table, rect.topLeft, rect.size)
            }
            plan.seats.forEach { seat ->
                val number = measurer.measure(seat.number, numberStyle)
                drawSeat(seat.area.toRect(pixels, isTurned), seat.status, seat.seatClass, colors, number)
            }
        }
    }
}

/** A seat of the legend, drawn as in the plan. */
@Composable
internal fun SeatSample(status: SeatStatusUi, seatClass: SeatClassUi, modifier: Modifier = Modifier) {
    val colors = planColors()
    Canvas(modifier.size(SampleSize)) { drawSeat(Rect(Offset.Zero, size), status, seatClass, colors, number = null) }
}

private class PlanColors(
    val carriage: Color,
    val wall: Color,
    val table: Color,
    val free: Color,
    val freeContent: Color,
    val taken: Color,
    val takenContent: Color,
    val chosen: Color,
    val chosenContent: Color,
)

@Composable
private fun planColors() = PlanColors(
    carriage = PlazaTheme.colors.surfaceDefault,
    wall = PlazaTheme.colors.textSecondary,
    table = PlazaTheme.colors.borderSubtle,
    free = PlazaTheme.colors.bgCanvas,
    freeContent = PlazaTheme.colors.textPrimary,
    taken = PlazaTheme.colors.surfaceMuted,
    takenContent = PlazaTheme.colors.textSecondary,
    chosen = PlazaTheme.colors.brandPrimary,
    chosenContent = PlazaTheme.colors.onBrand,
)

private fun DrawScope.drawSeat(
    rect: Rect,
    status: SeatStatusUi,
    seatClass: SeatClassUi,
    colors: PlanColors,
    number: TextLayoutResult?,
) {
    val corner = CornerRadius(SeatCorner.toPx())
    val line = Stroke(SeatLine.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val content = when (status) {
        SeatStatusUi.Free -> colors.freeContent
        SeatStatusUi.Taken -> colors.takenContent
        SeatStatusUi.Chosen -> colors.chosenContent
    }
    val fill = when (status) {
        SeatStatusUi.Free -> colors.free
        SeatStatusUi.Taken -> colors.taken
        SeatStatusUi.Chosen -> colors.chosen
    }
    drawRoundRect(fill, rect.topLeft, rect.size, corner)
    if (status == SeatStatusUi.Taken) {
        val cross = rect.center.square(rect.minDimension * 0.18f)
        drawLine(content, cross.topLeft, cross.bottomRight, line.width, StrokeCap.Round)
        drawLine(content, cross.topRight, cross.bottomLeft, line.width, StrokeCap.Round)
        return
    }
    if (status == SeatStatusUi.Free) drawRoundRect(content, rect.topLeft, rect.size, corner, style = line)
    if (seatClass == SeatClassUi.First) {
        val inner = rect.deflate(SeatLine.toPx() * 2)
        drawRoundRect(content, inner.topLeft, inner.size, corner, style = Stroke(SeatLine.toPx() / 2))
    }
    val markCenter = if (number == null) rect.center else Offset(rect.center.x, rect.top + rect.height * 0.74f)
    val mark = markCenter.square(rect.minDimension * if (number == null) 0.2f else 0.11f)
    val path = if (status == SeatStatusUi.Chosen) checkMark(mark) else berthMark(mark, seatClass)
    if (path != null) drawPath(path, content, style = line)
    if (number != null) {
        val middle = rect.top + rect.height * if (path == null) 0.5f else 0.36f
        drawText(number, content, Offset(rect.center.x - number.size.width / 2, middle - number.size.height / 2))
    }
}

private fun checkMark(area: Rect) = Path().apply {
    moveTo(area.left, area.center.y)
    lineTo(area.left + area.width * 0.4f, area.bottom)
    lineTo(area.right, area.top)
}

/** An arrow up or down; `null` for a seat. */
private fun berthMark(area: Rect, seatClass: SeatClassUi): Path? {
    val (tip, base) = when (seatClass) {
        SeatClassUi.UpperBerth -> area.top to area.bottom
        SeatClassUi.LowerBerth -> area.bottom to area.top
        SeatClassUi.First, SeatClassUi.Second, SeatClassUi.Other -> return null
    }
    return Path().apply {
        moveTo(area.left, base)
        lineTo(area.center.x, tip)
        lineTo(area.right, base)
    }
}

private fun Offset.square(half: Float) = Rect(x - half, y - half, x + half, y + half)

private fun AreaUi.toRect(unit: Float, isTurned: Boolean): Rect = if (isTurned) {
    Rect(Offset(y * unit, x * unit), Size(height * unit, width * unit))
} else {
    Rect(Offset(x * unit, y * unit), Size(width * unit, height * unit))
}

/** A seat is 10 units wide, which makes it 48 dp: big enough for a finger (ADR-010). */
private val MaxUnit = 4.8.dp

/** Half of the gap between two seats, so that a tap there isn't lost. */
private val TapMargin = 4.8.dp
private val SeatCorner = 8.dp
private val SeatLine = 1.5.dp
private val SampleSize = 24.dp
