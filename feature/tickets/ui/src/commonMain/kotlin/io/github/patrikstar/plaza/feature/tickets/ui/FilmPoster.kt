package io.github.patrikstar.plaza.feature.tickets.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.feature.tickets.presentation.PosterMotifUi
import io.github.patrikstar.plaza.feature.tickets.presentation.PosterUi

/**
 * A poster drawn from two colors and a motif (ADR-056, Amendment 1). Only a decoration: the title is always next to it.
 * The same in both themes, as a printed one would be.
 */
@Composable
internal fun FilmPoster(poster: PosterUi, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(2f / 3f).clip(RoundedCornerShape(PlazaRadius.lg))) {
        drawRect(Brush.verticalGradient(listOf(rgb(poster.topColor), rgb(poster.bottomColor))))
        when (poster.motif) {
            PosterMotifUi.Balloon -> drawBalloon()
            PosterMotifUi.City -> drawCity()
            PosterMotifUi.Clock -> drawClock()
            PosterMotifUi.Forest -> drawForest()
            PosterMotifUi.Lighthouse -> drawLighthouse()
            PosterMotifUi.Mask -> drawMask()
            PosterMotifUi.Mountains -> drawMountains()
            PosterMotifUi.Planet -> drawPlanet()
            null -> Unit
        }
    }
}

private fun rgb(color: Int) = Color(0xFF000000 or color.toLong())

private val Light = Color.White.copy(alpha = 0.88f)
private val Haze = Color.White.copy(alpha = 0.3f)
private val Shade = Color.Black.copy(alpha = 0.28f)
private val Dark = Color.Black.copy(alpha = 0.55f)

/** A point in parts of the width and the height. */
private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

/** In parts of the width and the height. */
private fun DrawScope.polygon(color: Color, vararg points: Pair<Float, Float>) {
    val path = Path()
    points.forEachIndexed { index, (x, y) ->
        val point = at(x, y)
        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawStars() {
    listOf(0.14f to 0.1f, 0.38f to 0.17f, 0.62f to 0.07f, 0.86f to 0.15f, 0.22f to 0.3f, 0.9f to 0.34f, 0.1f to 0.62f)
        .forEachIndexed { index, (x, y) ->
            drawCircle(Light, radius = size.width * if (index % 2 == 0) 0.008f else 0.013f, center = at(x, y))
        }
}

private fun DrawScope.drawPlanet() {
    drawStars()
    val center = at(0.5f, 0.48f)
    val radius = size.width * 0.24f
    val ring = Size(radius * 3.3f, radius * 0.9f)
    val ringCorner = center - Offset(ring.width / 2, ring.height / 2)
    val line = Stroke(size.width * 0.03f, cap = StrokeCap.Round)
    rotate(-18f, center) {
        // The far half of the ring is behind the planet.
        drawArc(Haze, 180f, 180f, useCenter = false, topLeft = ringCorner, size = ring, style = line)
        drawCircle(Light, radius, center)
        drawArc(Shade, 20f, 140f, useCenter = false, Rect(center, radius).topLeft, Rect(center, radius).size)
        drawArc(Light, 0f, 180f, useCenter = false, topLeft = ringCorner, size = ring, style = line)
    }
    drawCircle(Haze, size.width * 0.06f, at(0.8f, 0.78f))
}

private fun DrawScope.drawMountains() {
    drawCircle(Light, size.width * 0.1f, at(0.74f, 0.2f))
    polygon(Haze, -0.1f to 1f, 0.3f to 0.42f, 0.72f to 1f)
    polygon(Shade, 0.2f to 1f, 0.66f to 0.34f, 1.15f to 1f)
    polygon(Light, 0.66f to 0.34f, 0.563f to 0.48f, 0.62f to 0.46f, 0.67f to 0.5f, 0.72f to 0.455f, 0.763f to 0.48f)
    polygon(Dark, -0.1f to 1f, 0.16f to 0.72f, 0.5f to 1f)
    listOf(0.22f to 0.62f, 0.86f to 0.68f).forEach { (x, y) ->
        val cloud = Size(size.width * 0.5f, size.height * 0.05f)
        drawRoundRect(Light, at(x, y) - Offset(cloud.width / 2, 0f), cloud, CornerRadius(cloud.height / 2))
    }
}

private fun DrawScope.drawLighthouse() {
    polygon(Haze, 0.5f to 0.3f, -0.1f to 0.16f, -0.1f to 0.4f)
    polygon(Haze, 0.5f to 0.3f, 1.1f to 0.2f, 1.1f to 0.44f)
    polygon(Light, 0.43f to 0.36f, 0.57f to 0.36f, 0.63f to 0.84f, 0.37f to 0.84f)
    polygon(Dark, 0.416f to 0.47f, 0.584f to 0.47f, 0.597f to 0.57f, 0.403f to 0.57f)
    polygon(Dark, 0.391f to 0.67f, 0.609f to 0.67f, 0.621f to 0.77f, 0.379f to 0.77f)
    polygon(Dark, 0.41f to 0.34f, 0.59f to 0.34f, 0.59f to 0.36f, 0.41f to 0.36f)
    polygon(Light, 0.45f to 0.27f, 0.55f to 0.27f, 0.55f to 0.34f, 0.45f to 0.34f)
    polygon(Dark, 0.42f to 0.27f, 0.5f to 0.21f, 0.58f to 0.27f)
    polygon(Dark, 0f to 0.9f, 0.3f to 0.82f, 0.72f to 0.82f, 1f to 0.88f, 1f to 1f, 0f to 1f)
}

private fun DrawScope.drawCity() {
    drawCircle(Light, size.width * 0.13f, at(0.72f, 0.22f))
    val roofs = listOf(0.5f, 0.38f, 0.58f, 0.44f, 0.64f)
    val house = 1f / roofs.size
    roofs.forEachIndexed { index, roof ->
        val left = index * house
        polygon(Dark, left to roof, left + house to roof, left + house to 1f, left to 1f)
        var floor = roof + 0.04f
        while (floor < 0.78f) {
            listOf(0.25f, 0.6f).forEachIndexed { window, x ->
                val isLit = (index * 3 + window + (floor * 100).toInt()) % 3 != 0
                val corner = at(left + house * x, floor)
                drawRect(if (isLit) Light else Shade, corner, Size(size.width * 0.032f, size.height * 0.022f))
            }
            floor += 0.055f
        }
    }
    val tram = Rect(at(0.2f, 0.82f), at(0.8f, 0.93f))
    drawRoundRect(Light, tram.topLeft, tram.size, CornerRadius(size.width * 0.03f))
    repeat(4) { drawRect(Dark, at(0.25f + it * 0.13f, 0.84f), Size(size.width * 0.1f, size.height * 0.04f)) }
    listOf(0.32f, 0.68f).forEach { drawCircle(Light, size.width * 0.03f, at(it, 0.94f)) }
}

private fun DrawScope.drawForest() {
    drawCircle(Light, size.width * 0.14f, at(0.5f, 0.26f))
    fun tree(x: Float, top: Float, width: Float, bottom: Float, color: Color) {
        val height = bottom - top
        polygon(color, x to top, x - width * 0.34f to top + height * 0.42f, x + width * 0.34f to top + height * 0.42f)
        polygon(color, x to top + height * 0.24f, x - width / 2 to bottom, x + width / 2 to bottom)
    }
    listOf(0.12f to 0.44f, 0.38f to 0.4f, 0.64f to 0.45f, 0.9f to 0.38f).forEach { (x, top) ->
        tree(x, top, width = 0.34f, bottom = 0.86f, color = Shade)
    }
    listOf(0f to 0.58f, 0.27f to 0.62f, 0.76f to 0.6f, 1f to 0.56f).forEach { (x, top) ->
        tree(x, top, width = 0.36f, bottom = 0.93f, color = Dark)
    }
    polygon(Dark, 0f to 0.91f, 1f to 0.91f, 1f to 1f, 0f to 1f)
    // The fox looks at us.
    polygon(
        Light,
        0.42f to 0.76f,
        0.47f to 0.8f,
        0.57f to 0.8f,
        0.62f to 0.76f,
        0.61f to 0.845f,
        0.52f to 0.91f,
        0.43f to 0.845f,
    )
    listOf(0.485f, 0.555f).forEach { drawCircle(Dark, size.width * 0.012f, at(it, 0.84f)) }
}

private fun DrawScope.drawBalloon() {
    listOf(Triple(0.2f, 0.2f, 0.34f), Triple(0.82f, 0.4f, 0.4f), Triple(0.16f, 0.72f, 0.44f)).forEach { (x, y, width) ->
        val cloud = Size(size.width * width, size.height * 0.05f)
        drawRoundRect(Haze, at(x, y) - Offset(cloud.width / 2, 0f), cloud, CornerRadius(cloud.height / 2))
    }
    val center = at(0.5f, 0.38f)
    val radius = size.width * 0.26f
    polygon(Light, 0.265f to 0.455f, 0.735f to 0.455f, 0.56f to 0.64f, 0.44f to 0.64f)
    drawCircle(Light, radius, center)
    drawOval(Shade, center - Offset(radius * 0.42f, radius), Size(radius * 0.84f, radius * 2.55f))
    val rope = size.width * 0.01f
    drawLine(Dark, at(0.45f, 0.64f), at(0.46f, 0.71f), rope)
    drawLine(Dark, at(0.55f, 0.64f), at(0.54f, 0.71f), rope)
    drawRoundRect(
        Dark,
        at(0.44f, 0.71f),
        Size(size.width * 0.12f, size.height * 0.06f),
        CornerRadius(size.width * 0.02f),
    )
}

private fun DrawScope.drawClock() {
    val center = at(0.5f, 0.46f)
    val radius = size.width * 0.34f
    drawCircle(Shade, radius * 1.16f, center)
    drawCircle(Light, radius, center)
    repeat(12) { hour ->
        rotate(hour * 30f, center) {
            val length = radius * if (hour % 3 == 0) 0.2f else 0.1f
            val edge = center - Offset(0f, radius * 0.9f)
            drawLine(Dark, edge, edge + Offset(0f, length), size.width * 0.014f)
        }
    }
    // Almost noon.
    rotate(-2f, center) {
        drawLine(Dark, center, center - Offset(0f, radius * 0.5f), size.width * 0.03f, StrokeCap.Round)
    }
    rotate(-24f, center) {
        drawLine(Dark, center, center - Offset(0f, radius * 0.72f), size.width * 0.02f, StrokeCap.Round)
    }
    drawCircle(Dark, size.width * 0.03f, center)
}

private fun DrawScope.drawMask() {
    drawCircle(Shade, size.width * 0.46f, at(0.5f, 0.48f))
    val face = Path().apply {
        val top = at(0.22f, 0.3f)
        moveTo(top.x, top.y)
        quadraticTo(size.width * 0.5f, size.height * 0.22f, size.width * 0.78f, size.height * 0.3f)
        cubicTo(
            size.width * 0.8f,
            size.height * 0.56f,
            size.width * 0.66f,
            size.height * 0.7f,
            size.width * 0.5f,
            size.height * 0.74f,
        )
        cubicTo(
            size.width * 0.34f,
            size.height * 0.7f,
            size.width * 0.2f,
            size.height * 0.56f,
            top.x,
            top.y,
        )
    }
    drawPath(face, Light)
    polygon(Dark, 0.29f to 0.4f, 0.45f to 0.45f, 0.36f to 0.475f)
    polygon(Dark, 0.71f to 0.4f, 0.55f to 0.45f, 0.64f to 0.475f)
    val mouth = Rect(at(0.37f, 0.52f), at(0.63f, 0.64f))
    drawArc(Dark, 0f, 180f, useCenter = true, topLeft = mouth.topLeft, size = mouth.size)
}

@Preview
@Composable
private fun FilmPostersPreview() {
    PlazaTheme(darkTheme = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewTickets.films.chunked(4).forEach { films ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    films.forEach { FilmPoster(it.poster, Modifier.width(84.dp)) }
                }
            }
        }
    }
}
