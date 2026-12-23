package io.github.patrikstar.plaza.feature.applock.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime

/** Follows the test's virtual time. [asleep] is time in which the device slept, so no timer of the app ran. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class TestClock(private val test: TestScope) : DeviceClock {
    var asleep = Duration.ZERO

    override fun uptime(): Duration = 1.days + test.currentTime.milliseconds + asleep

    override fun now(): Instant = Instant.fromEpochSeconds(1_800_000_000) + test.currentTime.milliseconds + asleep
}

internal class FakeSession(isActive: Boolean = true) : ProtectedSession {
    override val isActive = MutableStateFlow(isActive)
    var endCount = 0

    override suspend fun end() {
        endCount++
        isActive.value = false
    }
}

internal class FakeLockRepository(private val pin: String = "") : AppLockRepository {
    override val protection = MutableStateFlow(LockProtection(hasPin = pin.isNotEmpty()))
    var mark: ActionMark? = null
    var clearCount = 0

    override suspend fun setPin(pin: String): Outcome<Unit> = error("unused")

    override suspend fun checkPin(pin: String): Outcome<PinCheck> {
        if (pin == this.pin) return Outcome.Success(PinCheck.Accepted)
        protection.update { it.copy(attemptsLeft = it.attemptsLeft - 1) }
        val left = protection.value.attemptsLeft
        return Outcome.Success(if (left == 0) PinCheck.NoAttemptsLeft else PinCheck.Wrong(left))
    }

    override suspend fun removePin(): Outcome<Unit> = error("unused")

    override suspend fun setBiometrics(isOn: Boolean): Outcome<Unit> = error("unused")

    override suspend fun lastAction(): ActionMark? = mark

    override suspend fun saveLastAction(mark: ActionMark) {
        this.mark = mark
    }

    override suspend fun clear() {
        clearCount++
        mark = null
        protection.value = LockProtection()
    }
}
