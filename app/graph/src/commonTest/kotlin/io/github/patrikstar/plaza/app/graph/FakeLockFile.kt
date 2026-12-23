package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.applock.domain.ActionMark
import io.github.patrikstar.plaza.feature.applock.domain.AppLockRepository
import io.github.patrikstar.plaza.feature.applock.domain.DeviceClock
import io.github.patrikstar.plaza.feature.applock.domain.LockProtection
import io.github.patrikstar.plaza.feature.applock.domain.PinCheck
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow

/** No PIN; only [mark] matters at the start. */
internal class FakeLockFile : AppLockRepository {
    var mark: ActionMark? = null

    override val protection = MutableStateFlow(LockProtection())

    override suspend fun setPin(pin: String): Outcome<Unit> = error("unused")

    override suspend fun checkPin(pin: String): Outcome<PinCheck> = error("unused")

    override suspend fun removePin(): Outcome<Unit> = error("unused")

    override suspend fun setBiometrics(isOn: Boolean): Outcome<Unit> = error("unused")

    override suspend fun lastAction(): ActionMark? = mark

    override suspend fun saveLastAction(mark: ActionMark) {
        this.mark = mark
    }

    override suspend fun clear() {
        mark = null
    }
}

internal object FakeClock : DeviceClock {
    override fun uptime(): Duration = 1.days

    override fun now(): Instant = Instant.fromEpochSeconds(1_800_000_000)
}
