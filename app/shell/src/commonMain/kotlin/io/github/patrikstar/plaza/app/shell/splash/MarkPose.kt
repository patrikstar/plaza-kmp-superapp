package io.github.patrikstar.plaza.app.shell.splash

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/**
 * The Plaza mark in the units of its spec, a tile 120 units wide (`design/brand/README.md`). The circle is what the
 * system splash screen shows of that tile.
 */
internal object MarkGeometry {
    const val CIRCLE_RADIUS = 60f
    const val CENTER_RADIUS = 12f
    const val DOT_RADIUS = 10f
    const val DOT_COUNT = 4
}

/**
 * Where the mark's dots are: [orbit] is their distance from the center in [MarkGeometry] units, [rotationDegrees] is
 * how far they have turned clockwise.
 */
internal data class MarkPose(val orbit: Float, val rotationDegrees: Float) {
    companion object {
        /** The mark as it is on the app icon. */
        val AtRest = MarkPose(orbit = 28f, rotationDegrees = 0f)
    }
}

/**
 * The dots spin towards the center and back out to their places. Both ends are the mark at rest, so the animation
 * continues the system splash screen without a jump.
 *
 * @param progress from 0 (start) to 1 (end), linear in time.
 */
internal fun markPoseAt(progress: Float): MarkPose {
    val orbit = if (progress < GATHERED_AT) {
        lerp(MarkPose.AtRest.orbit, GATHERED_ORBIT, GatherEasing.transform(progress / GATHERED_AT))
    } else {
        val spread = (progress - GATHERED_AT) / (1f - GATHERED_AT)
        lerp(GATHERED_ORBIT, MarkPose.AtRest.orbit, SpreadEasing.transform(spread))
    }
    return MarkPose(orbit = orbit, rotationDegrees = FULL_TURN * SpinEasing.transform(progress))
}

private fun lerp(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction

private const val FULL_TURN = 360f
private const val GATHERED_AT = 0.45f

/** Close enough to look like one shape, far enough for the dots to show around the center and be seen turning. */
private const val GATHERED_ORBIT = 9f

private val GatherEasing: Easing = CubicBezierEasing(0.5f, 0f, 0.5f, 1f)
private val SpinEasing: Easing = CubicBezierEasing(0.45f, 0f, 0.3f, 1f)

/** Goes past 1 and settles: the dots swing slightly beyond their places. */
private val SpreadEasing: Easing = CubicBezierEasing(0.4f, 0f, 0.3f, 1.5f)
