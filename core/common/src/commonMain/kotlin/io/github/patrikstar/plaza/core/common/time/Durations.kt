package io.github.patrikstar.plaza.core.common.time

import kotlin.time.Duration

/** For a countdown: shows 1 until the last moment, and 0 only when the time is up. */
public fun Duration.inWholeSecondsRoundedUp(): Int = ((inWholeMilliseconds + 999) / 1000).toInt()
