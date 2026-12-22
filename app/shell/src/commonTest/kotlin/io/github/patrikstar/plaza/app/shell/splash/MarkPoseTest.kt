package io.github.patrikstar.plaza.app.shell.splash

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkPoseTest {

    private val frames = (0..100).map { markPoseAt(it / 100f) }

    @Test
    fun startsAsTheMarkOfTheSystemSplash() {
        assertEquals(MarkPose.AtRest, markPoseAt(0f))
    }

    @Test
    fun endsAsTheMark() {
        val end = markPoseAt(1f)
        assertEquals(MarkPose.AtRest.orbit, end.orbit, absoluteTolerance = 0.001f)
        assertEquals(0f, end.rotationDegrees % 90f, absoluteTolerance = 0.001f)
    }

    @Test
    fun dotsComeCloseToTheCenterAndSwingPastTheirPlace() {
        assertTrue(frames.minOf { it.orbit } < MarkPose.AtRest.orbit / 2)
        assertTrue(frames.maxOf { it.orbit } > MarkPose.AtRest.orbit)
    }

    @Test
    fun dotsStayInsideTheCircle() {
        assertTrue(frames.all { it.orbit + MarkGeometry.DOT_RADIUS < MarkGeometry.CIRCLE_RADIUS })
    }

    @Test
    fun dotsOnlyTurnForward() {
        frames.zipWithNext { a, b -> assertTrue(b.rotationDegrees >= a.rotationDegrees) }
    }

    @Test
    fun motionHasNoJumps() {
        frames.zipWithNext { a, b -> assertTrue(abs(b.orbit - a.orbit) < 3f, "from $a to $b") }
    }
}
