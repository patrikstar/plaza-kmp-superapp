package io.github.patrikstar.plaza.app.shell.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaMotion
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import kotlinx.coroutines.delay

/**
 * Continues the system splash screen (ADR-013 Amendment 1): its mark comes alive, takes its shape again, and the name
 * appears below. The first frame equals the system splash, so the hand-over is invisible.
 *
 * With animations turned off on the device, the mark and the name are shown at once, for a moment.
 *
 * @param onFinished called once, when the name has been readable for a moment.
 */
@Composable
internal fun AnimatedSplash(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val spin = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        // The app's first frame is slow. Without this the animation's clock would start before it and skip ahead.
        repeat(SETTLE_FRAMES) { withFrameNanos { } }
        spin.animateTo(1f, tween(SPIN_MILLIS, easing = LinearEasing))
        name.animateTo(1f, tween(PlazaMotion.slowMillis, easing = PlazaMotion.easingStandard))
        delay(HOLD_MILLIS)
        currentOnFinished()
    }

    SplashFrame(spin = { spin.value }, name = { name.value }, modifier = modifier)
}

/** Both values are read while drawing, so a frame of the animation doesn't recompose anything. */
@Composable
private fun SplashFrame(spin: () -> Float, name: () -> Float, modifier: Modifier = Modifier) {
    val colors = PlazaTheme.colors
    Box(
        modifier = modifier.fillMaxSize().background(colors.bgCanvas),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(MarkSize)) { drawMark(markPoseAt(spin())) }
        Text(
            text = APP_NAME,
            style = PlazaTheme.typography.display,
            color = colors.textPrimary,
            modifier = Modifier
                .offset(y = NameOffset)
                .graphicsLayer {
                    alpha = name()
                    translationY = NameRise.toPx() * (1f - name())
                },
        )
    }
}

private fun DrawScope.drawMark(pose: MarkPose) {
    val unit = size.minDimension / (2 * MarkGeometry.CIRCLE_RADIUS)
    drawCircle(SplashColors.Circle, radius = MarkGeometry.CIRCLE_RADIUS * unit)
    repeat(MarkGeometry.DOT_COUNT) { index ->
        rotate(pose.rotationDegrees + index * 360f / MarkGeometry.DOT_COUNT) {
            drawCircle(
                color = SplashColors.Dot,
                radius = MarkGeometry.DOT_RADIUS * unit,
                center = center - Offset(x = 0f, y = pose.orbit * unit),
            )
        }
    }
    drawCircle(SplashColors.Center, radius = MarkGeometry.CENTER_RADIUS * unit)
}

/** The size of the circle on the system splash screen, on Android and iOS alike. */
private val MarkSize = 160.dp
private val NameOffset = MarkSize / 2 + PlazaSpacing.xxl
private val NameRise = PlazaSpacing.md

private const val SETTLE_FRAMES = 2
private const val SPIN_MILLIS = 900
private const val HOLD_MILLIS = 300L

/** The brand name, the same in every language. */
private const val APP_NAME = "Plaza"

@Preview
@Composable
private fun AnimatedSplashStartPreview() {
    PlazaTheme(darkTheme = false) { SplashFrame(spin = { 0f }, name = { 0f }) }
}

@Preview
@Composable
private fun AnimatedSplashEndPreview() {
    PlazaTheme(darkTheme = true) { SplashFrame(spin = { 1f }, name = { 1f }) }
}
