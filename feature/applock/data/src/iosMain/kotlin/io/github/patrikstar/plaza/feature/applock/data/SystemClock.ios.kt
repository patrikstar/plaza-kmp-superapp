package io.github.patrikstar.plaza.feature.applock.data

import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.CLOCK_MONOTONIC_RAW
import platform.posix.clock_gettime_nsec_np

/** Darwin's monotonic clock keeps running while the device sleeps. */
@OptIn(ExperimentalForeignApi::class)
internal actual fun deviceUptime(): Duration =
    clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW.toUInt()).toLong().nanoseconds
