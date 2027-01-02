package io.github.patrikstar.plaza.feature.tickets.ui.seats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.AreaUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SeatStatusUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.SectionPlanUi
import io.github.patrikstar.plaza.feature.tickets.presentation.seats.ShapeKindUi
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_screen
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_zoom_in
import io.github.patrikstar.plaza.feature.tickets.ui.resources.seats_zoom_out
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The plan of a carriage or a hall, as the server draws it (ADR-056). A seat's state has a shape besides its color: a cross for
 * a taken one and a check mark for mine. A screen reader gets [contentDescription], and the list of seats instead.
 *
 * A hall is wider than a phone, so all of it is seen first, and a tap or two fingers bring it closer.
 *
 * @param isTurned the plan's left side is on top.
 */
@Composable
internal fun SeatPlanCanvas(
    plan: SectionPlanUi,
    isTurned: Boolean,
    contentDescription: String,
    onSeatClick: (seatId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val width = if (isTurned) plan.height else plan.width
    val height = if (isTurned) plan.width else plan.height

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val unit = min(MaxUnit, maxWidth / width)
        val size = DpSize(unit * width, unit * height)
        val zoom = rememberPlanZoom(
            planId = plan.id,
            size = with(LocalDensity.current) { size.toSize() },
            max = if (unit < MinUnit) MaxUnit / unit else 1f,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            if (zoom.isPossible) ZoomButton(zoom)
            Plan(plan, isTurned, unit, zoom, contentDescription, onSeatClick, Modifier.size(size))
        }
    }
}

/** What two fingers do, for those who can't or don't know. */
@Composable
private fun ZoomButton(zoom: PlanZoom) {
    val scope = rememberCoroutineScope()
    PlazaButton(
        text = stringResource(if (zoom.isAll) Res.string.seats_zoom_in else Res.string.seats_zoom_out),
        onClick = { scope.launch { if (zoom.isAll) zoom.zoomIn() else zoom.showAll() } },
        modifier = Modifier.fillMaxWidth(),
        style = PlazaButtonStyle.Secondary,
    )
}

@Composable
private fun Plan(
    plan: SectionPlanUi,
    isTurned: Boolean,
    unit: Dp,
    zoom: PlanZoom,
    contentDescription: String,
    onSeatClick: (seatId: String) -> Unit,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = plan.seats.size * 2)
    val colors = planColors()
    val textStyle = PlazaTheme.typography.label
    val screenText = stringResource(Res.string.seats_screen)
    val scope = rememberCoroutineScope()
    val currentPlan by rememberUpdatedState(plan)
    val currentOnSeatClick by rememberUpdatedState(onSeatClick)
    val gestures = rememberTransformableState { centroid, zoomChange, pan, _ ->
        zoom.change(zoomChange, if (centroid.isSpecified) centroid else Offset.Zero, pan)
    }

    Canvas(
        modifier
            // A wall at the end would otherwise square off the corner.
            .clip(RoundedCornerShape(SeatCorner * 2))
            .semantics { this.contentDescription = contentDescription }
            .transformable(gestures, canPan = zoom::canPan, enabled = zoom.isPossible)
            .pointerInput(isTurned, unit, zoom) {
                detectTapGestures { tap ->
                    if (!zoom.isBigEnough) {
                        scope.launch { zoom.zoomIn(tap) }
                        return@detectTapGestures
                    }
                    val point = zoom.toPlan(tap)
                    currentPlan.seats
                        .firstOrNull { it.area.toRect(unit.toPx(), isTurned).inflate(unit.toPx()).contains(point) }
                        ?.let { currentOnSeatClick(it.id) }
                }
            },
    ) {
        val pixels = unit.toPx() * zoom.zoom
        fun AreaUi.onScreen() = toRect(pixels, isTurned).translate(zoom.corner)
        // Lines and corners are as thick as the seats are big.
        val scale = (pixels / MaxUnit.toPx()).coerceAtMost(1f)
        val window = Rect(Offset.Zero, size)

        drawRect(colors.floor)
        plan.shapes.forEach { shape ->
            val rect = shape.area.onScreen()
            when (shape.kind) {
                ShapeKindUi.Wall -> drawRect(colors.wall, rect.topLeft, rect.size)
                ShapeKindUi.Table -> drawRect(colors.table, rect.topLeft, rect.size)
                ShapeKindUi.Screen -> drawScreen(rect, colors, measurer.measure(screenText, textStyle))
            }
        }
        plan.seats.forEach { seat ->
            val rect = seat.area.onScreen()
            if (!rect.overlaps(window)) return@forEach
            val number = if (pixels >= NumberUnit.toPx()) measurer.measure(seat.number, textStyle) else null
            drawSeat(rect, seat.status, seat.seatClass, colors, number, scale)
        }
        val rows = plan.seats.filter { it.row != null }.groupBy { it.row }.map { (row, seats) ->
            measurer.measure(row.orEmpty(), textStyle) to seats.minBy { it.area.x }.area.onScreen()
        }
        if (rows.isNotEmpty()) drawRowNumbers(rows, colors)
    }
}

/** Left of each row, and at the edge when that place is out of sight. @param rows the first seat of each, by its number. */
private fun DrawScope.drawRowNumbers(rows: List<Pair<TextLayoutResult, Rect>>, colors: PlanColors) {
    val padding = RowNumberPadding.toPx()
    val width = rows.maxOf { (number, _) -> number.size.width } + 2 * padding
    // With a large font of the system they would cover each other while the hall is small.
    if (rows.any { (number, seat) -> number.size.height > seat.height * MAX_ROW_NUMBER }) return
    val left = rows.minOf { (_, seat) -> seat.left } - width
    if (left < 0f) drawRect(colors.floor, size = Size(width, size.height))
    rows.forEach { (number, seat) ->
        val x = left.coerceAtLeast(0f) + width - padding - number.size.width
        drawText(number, colors.takenContent, Offset(x, seat.center.y - number.size.height / 2))
    }
}

private fun DrawScope.drawScreen(area: Rect, colors: PlanColors, name: TextLayoutResult) {
    drawRoundRect(colors.wall, area.topLeft, area.size, CornerRadius(area.height / 2))
    drawText(name, colors.takenContent, Offset(area.center.x - name.size.width / 2, area.bottom))
}

/** A seat of the legend, drawn as in the plan. */
@Composable
internal fun SeatSample(status: SeatStatusUi, seatClass: SeatClassUi, modifier: Modifier = Modifier) {
    val colors = planColors()
    Canvas(modifier.size(SampleSize)) {
        drawSeat(Rect(Offset.Zero, size), status, seatClass, colors, number = null, scale = 1f)
    }
}

private class PlanColors(
    val floor: Color,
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
    floor = PlazaTheme.colors.surfaceDefault,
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
    scale: Float,
) {
    val corner = CornerRadius(SeatCorner.toPx() * scale)
    val line =
        Stroke((SeatLine.toPx() * scale).coerceAtLeast(1.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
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
    if (seatClass == SeatClassUi.First || seatClass == SeatClassUi.Comfort) {
        val inner = rect.deflate(line.width * 2)
        drawRoundRect(content, inner.topLeft, inner.size, corner, style = Stroke(line.width / 2))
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
        SeatClassUi.First, SeatClassUi.Second, SeatClassUi.Standard, SeatClassUi.Comfort, SeatClassUi.Other ->
            return null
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

/** A plan with smaller seats than this can be brought closer. */
private val MinUnit = 4.dp

/** From here on a seat has room for its number. */
private val NumberUnit = 3.dp
private val RowNumberPadding = 3.dp

/** As many times as high as a seat: the rows have a gap between them. */
private const val MAX_ROW_NUMBER = 1.4f
private val SeatCorner = 8.dp
private val SeatLine = 1.5.dp
private val SampleSize = 24.dp
