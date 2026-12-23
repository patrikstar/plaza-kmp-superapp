package io.github.patrikstar.plaza.feature.applock.presentation

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.applock.domain.ActionMark
import io.github.patrikstar.plaza.feature.applock.domain.AppLock
import io.github.patrikstar.plaza.feature.applock.domain.AppLockRepository
import io.github.patrikstar.plaza.feature.applock.domain.DeviceClock
import io.github.patrikstar.plaza.feature.applock.domain.LockProtection
import io.github.patrikstar.plaza.feature.applock.domain.PinCheck
import io.github.patrikstar.plaza.feature.applock.domain.ProtectedSession
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A real [AppLock] on a fake file. Its clock stands still: time is tested in the domain. */
internal class AppLockFixture(scope: CoroutineScope, pin: String? = null) {
    val repository = FakeRepository(pin)
    val session = FakeSession()
    val appLock = AppLock(repository, session, StoppedClock, scope)

    class FakeSession : ProtectedSession {
        override val isActive = MutableStateFlow(true)

        override suspend fun end() {
            isActive.value = false
        }
    }

    class FakeRepository(var pin: String?) : AppLockRepository {
        override val protection = MutableStateFlow(LockProtection(hasPin = pin != null))

        override suspend fun setPin(pin: String): Outcome<Unit> {
            this.pin = pin
            protection.update { it.copy(hasPin = true) }
            return Outcome.Success(Unit)
        }

        override suspend fun checkPin(pin: String): Outcome<PinCheck> {
            if (pin == this.pin) return Outcome.Success(PinCheck.Accepted)
            protection.update { it.copy(attemptsLeft = it.attemptsLeft - 1) }
            val left = protection.value.attemptsLeft
            return Outcome.Success(if (left == 0) PinCheck.NoAttemptsLeft else PinCheck.Wrong(left))
        }

        override suspend fun removePin(): Outcome<Unit> {
            clear()
            return Outcome.Success(Unit)
        }

        override suspend fun setBiometrics(isOn: Boolean): Outcome<Unit> {
            protection.update { it.copy(isBiometricsOn = isOn) }
            return Outcome.Success(Unit)
        }

        override suspend fun lastAction(): ActionMark? = null

        override suspend fun saveLastAction(mark: ActionMark) = Unit

        override suspend fun clear() {
            pin = null
            protection.value = LockProtection()
        }
    }

    private object StoppedClock : DeviceClock {
        override fun uptime(): Duration = Duration.ZERO

        override fun now(): Instant = Instant.fromEpochSeconds(0)
    }
}
