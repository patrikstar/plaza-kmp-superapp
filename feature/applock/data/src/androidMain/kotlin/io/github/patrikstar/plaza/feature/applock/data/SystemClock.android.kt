package io.github.patrikstar.plaza.feature.applock.data

import android.os.SystemClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal actual fun deviceUptime(): Duration = SystemClock.elapsedRealtime().milliseconds
