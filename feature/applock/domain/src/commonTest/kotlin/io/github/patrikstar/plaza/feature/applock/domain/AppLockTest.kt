package io.github.patrikstar.plaza.feature.applock.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class) // runCurrent and advanceTimeBy: the timer is what is tested.
class AppLockTest {

    private class Fixture(test: TestScope, pin: String = "", isActive: Boolean = true) {
        val clock = TestClock(test)
        val session = FakeSession(isActive)
        val repository = FakeLockRepository(pin)
        val lock = AppLock(repository, session, clock, test.backgroundScope)
        val status get() = lock.status.value
    }

    private fun TestScope.fixture(pin: String = "", isActive: Boolean = true) = Fixture(this, pin, isActive)

    /** Like the app: `run` is there first and waits for `start`. */
    private suspend fun TestScope.started(pin: String = "", isActive: Boolean = true): Fixture =
        fixture(pin, isActive).also { start(it) }

    private suspend fun TestScope.start(fixture: Fixture) {
        backgroundScope.launch { fixture.lock.run() }
        fixture.lock.start()
        runCurrent()
    }

    private fun TestScope.pass(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    @Test
    fun aNewProcessStartsLockedWhenThereIsAPin() = runTest {
        assertEquals(LockStatus.Locked, started(PIN).status)
    }

    @Test
    fun aNewProcessStartsOpenWithoutAPin() = runTest {
        assertEquals(LockStatus.Open, started().status)
    }

    @Test
    fun asksAfterTenMinutesAndCountsDown() = runTest {
        val fixture = started()

        pass(10.minutes - 1.seconds)
        assertEquals(LockStatus.Open, fixture.status)

        pass(1.seconds)
        assertEquals(LockStatus.Asking(60), fixture.status)

        pass(18.seconds)
        assertEquals(LockStatus.Asking(42), fixture.status)
    }

    @Test
    fun anActionStartsTheTimeOver() = runTest {
        val fixture = started()
        pass(9.minutes)
        fixture.lock.onUserAction()

        pass(9.minutes)
        assertEquals(LockStatus.Open, fixture.status)
        pass(1.minutes)
        assertEquals(LockStatus.Asking(60), fixture.status)
    }

    @Test
    fun whileAskingOnlyAnAnswerCounts() = runTest {
        val fixture = started()
        pass(10.minutes)

        fixture.lock.onUserAction()
        pass(1.seconds)
        assertEquals(LockStatus.Asking(59), fixture.status)

        fixture.lock.stay()
        assertEquals(LockStatus.Open, fixture.status)
        pass(10.minutes - 1.seconds)
        assertEquals(LockStatus.Open, fixture.status)
    }

    @Test
    fun noAnswerLocksWithAPin() = runTest {
        val fixture = started(PIN)
        fixture.lock.unlock()

        pass(11.minutes)

        assertEquals(LockStatus.Locked, fixture.status)
        assertEquals(0, fixture.session.endCount)
    }

    @Test
    fun noAnswerEndsTheSessionWithoutAPin() = runTest {
        val fixture = started()

        pass(11.minutes)

        assertEquals(1, fixture.session.endCount)
        assertEquals(LockStatus.Open, fixture.status)
    }

    @Test
    fun yesIsTooLateOnceLocked() = runTest {
        val fixture = started(PIN)

        fixture.lock.stay()

        assertEquals(LockStatus.Locked, fixture.status)
    }

    @Test
    fun theTimeCountsWhileTheDeviceSleeps() = runTest {
        val fixture = started(PIN)
        fixture.lock.unlock()

        fixture.clock.asleep = 11.minutes
        fixture.lock.onForeground()

        // At once: the screens must not be seen first.
        assertEquals(LockStatus.Locked, fixture.status)
    }

    @Test
    fun comingBackWithinTheLastMinuteAsks() = runTest {
        val fixture = started(PIN)
        fixture.lock.unlock()

        fixture.clock.asleep = 10.minutes + 30.seconds
        fixture.lock.onForeground()

        assertEquals(LockStatus.Asking(30), fixture.status)
    }

    @Test
    fun theRightPinUnlocksAndStartsTheTimeOver() = runTest {
        val fixture = started(PIN)
        pass(1.hours)

        assertEquals(Outcome.Success(PinCheck.Accepted), fixture.lock.checkPin(PIN))
        assertEquals(LockStatus.Open, fixture.status)
        pass(10.minutes)
        assertEquals(LockStatus.Asking(60), fixture.status)
    }

    @Test
    fun theLastWrongPinEndsTheSession() = runTest {
        val fixture = started(PIN)

        repeat(4) { fixture.lock.checkPin("0000") }
        assertEquals(LockStatus.Locked, fixture.status)
        assertEquals(Outcome.Success(PinCheck.NoAttemptsLeft), fixture.lock.checkPin("0000"))

        // The screens stay covered until the session has ended.
        assertEquals(LockStatus.Closing, fixture.status)
        runCurrent()
        assertEquals(1, fixture.session.endCount)
        assertEquals(LockStatus.Open, fixture.status)
        assertFalse(fixture.repository.protection.value.hasPin)
    }

    @Test
    fun closingTheAppAfterTheLastWrongPinDoesNotHelp() = runTest {
        val fixture = fixture(PIN)
        repeat(5) { fixture.repository.checkPin("0000") }

        start(fixture)

        assertEquals(1, fixture.session.endCount)
        assertEquals(LockStatus.Open, fixture.status)
    }

    @Test
    fun withoutAPinAnUnusedSessionEndsAtStart() = runTest {
        val fixture = fixture()
        fixture.repository.mark = ActionMark(fixture.clock.uptime(), fixture.clock.now())
        fixture.clock.asleep = 11.minutes

        start(fixture)

        assertEquals(1, fixture.session.endCount)
    }

    @Test
    fun withoutAPinTheTimeGoesOnFromTheLastProcess() = runTest {
        val fixture = fixture()
        fixture.repository.mark = ActionMark(fixture.clock.uptime(), fixture.clock.now())
        fixture.clock.asleep = 9.minutes

        start(fixture)

        assertEquals(LockStatus.Open, fixture.status)
        pass(1.minutes)
        assertEquals(LockStatus.Asking(60), fixture.status)
    }

    @Test
    fun theLongerOfTheTwoClocksCounts() = runTest {
        val clock = TestClock(this)

        // Restarted since: the uptime is smaller than it was.
        assertEquals(3.hours, ActionMark(clock.uptime() + 5.days, clock.now() - 3.hours).age(clock))
        // The wall clock was set back.
        assertEquals(2.hours, ActionMark(clock.uptime() - 2.hours, clock.now() + 1.days).age(clock))
    }

    @Test
    fun theLastActionIsSavedAtMostOnceAMinute() = runTest {
        val fixture = started()
        fixture.lock.onUserAction()
        runCurrent()
        val first = fixture.repository.mark

        pass(30.seconds)
        fixture.lock.onUserAction()
        runCurrent()
        assertEquals(first, fixture.repository.mark)

        fixture.lock.onBackground()
        runCurrent()
        assertEquals(fixture.clock.uptime(), fixture.repository.mark?.uptime)
    }

    @Test
    fun nothingHappensWhileSignedOut() = runTest {
        val fixture = started(isActive = false)

        pass(1.hours)
        fixture.lock.onForeground()

        assertEquals(LockStatus.Open, fixture.status)
        assertEquals(0, fixture.session.endCount)
    }

    @Test
    fun aNewSignInStartsTheTimeOver() = runTest {
        val fixture = started(isActive = false)
        pass(1.hours)

        fixture.session.isActive.value = true
        runCurrent()

        assertEquals(LockStatus.Open, fixture.status)
        pass(10.minutes)
        assertIs<LockStatus.Asking>(fixture.status)
    }

    @Test
    fun aSessionEndedByTheServerTakesItsPinAlong() = runTest {
        val fixture = started(PIN)

        fixture.session.isActive.value = false
        runCurrent()

        assertTrue(fixture.repository.clearCount > 0)
        assertEquals(LockStatus.Open, fixture.status)
    }

    @Test
    fun logOutEndsTheSessionOnce() = runTest {
        val fixture = started()
        pass(10.minutes)

        fixture.lock.endSession()
        fixture.lock.endSession()
        runCurrent()

        assertEquals(1, fixture.session.endCount)
        assertEquals(LockStatus.Open, fixture.status)
    }

    private companion object {
        const val PIN = "1379"
    }
}
