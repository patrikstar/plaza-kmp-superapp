package io.github.patrikstar.plaza.feature.applock.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.applock.domain.ActionMark
import io.github.patrikstar.plaza.feature.applock.domain.LockProtection
import io.github.patrikstar.plaza.feature.applock.domain.PinCheck
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class DataStoreAppLockRepositoryTest {

    private val repository = DataStoreAppLockRepository(InMemoryDataStore(StoredLock.Empty))
    private val mark = ActionMark(5.hours, Instant.fromEpochSeconds(1_800_000_000))

    private suspend fun protection() = repository.protection.first()

    @Test
    fun startsWithoutAPin() = runTest {
        assertEquals(LockProtection(), protection())
        assertNull(repository.lastAction())
    }

    @Test
    fun theRightPinIsAccepted() = runTest {
        repository.setPin("0379")

        assertEquals(Outcome.Success(PinCheck.Accepted), repository.checkPin("0379"))
    }

    @Test
    fun wrongPinsAreCountedAndARightOneStartsOver() = runTest {
        repository.setPin("0379")

        assertEquals(Outcome.Success(PinCheck.Wrong(4)), repository.checkPin("1111"))
        assertEquals(Outcome.Success(PinCheck.Wrong(3)), repository.checkPin("2222"))
        assertEquals(3, protection().attemptsLeft)

        repository.checkPin("0379")
        assertEquals(LockProtection.MAX_ATTEMPTS, protection().attemptsLeft)
    }

    @Test
    fun afterTheLastAttemptTheRightPinIsWorthNothing() = runTest {
        repository.setPin("0379")
        repeat(4) { repository.checkPin("1111") }

        assertEquals(Outcome.Success(PinCheck.NoAttemptsLeft), repository.checkPin("1111"))
        assertEquals(Outcome.Success(PinCheck.NoAttemptsLeft), repository.checkPin("0379"))
        assertEquals(0, protection().attemptsLeft)
    }

    @Test
    fun withoutAPinNothingIsAccepted() = runTest {
        assertEquals(Outcome.Success(PinCheck.Wrong(4)), repository.checkPin(""))
    }

    @Test
    fun aNewPinKeepsBiometricsAndNoPinTurnsThemOff() = runTest {
        repository.setPin("0379")
        repository.setBiometrics(isOn = true)
        repository.setPin("4826")
        assertEquals(LockProtection(hasPin = true, isBiometricsOn = true), protection())

        repository.saveLastAction(mark)
        repository.removePin()
        assertEquals(LockProtection(), protection())
        assertEquals(mark, repository.lastAction())
    }

    @Test
    fun onlyFourDigitsAreAPin() = runTest {
        for (wrong in listOf("", "123", "12345", "12a4")) {
            assertFailsWith<IllegalArgumentException> { repository.setPin(wrong) }
        }
    }

    @Test
    fun clearForgetsEverything() = runTest {
        repository.setPin("0379")
        repository.saveLastAction(mark)

        repository.clear()

        assertFalse(protection().hasPin)
        assertNull(repository.lastAction())
    }

    @Test
    fun thePinIsNotInTheText() {
        assertFalse("0379" in StoredLock(pin = "0379").toString())
    }
}
