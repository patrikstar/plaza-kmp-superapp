package io.github.patrikstar.plaza.feature.applock.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Decides when the app asks, locks and ends the session (ADR-042). Lock-free (ADR-024): the UI's thread and [run] both move
 * [status], always with a compare-and-set, so a tap on "Yes" in the last moment wins or loses as a whole.
 *
 * @param scope lives as long as the app: the end of a session must not depend on a screen that is going away.
 */
public class AppLock(
    private val repository: AppLockRepository,
    private val session: ProtectedSession,
    private val clock: DeviceClock,
    private val scope: CoroutineScope,
) {
    private val mutableStatus = MutableStateFlow<LockStatus>(LockStatus.Open)
    public val status: StateFlow<LockStatus> = mutableStatus.asStateFlow()

    private val mutableProtection = MutableStateFlow(LockProtection())
    public val protection: StateFlow<LockProtection> = mutableProtection.asStateFlow()

    private val isSessionActive = MutableStateFlow(false)
    private val lastAction = MutableStateFlow(clock.uptime())
    private val lastSaved = MutableStateFlow<Duration?>(null)

    private val isStartClaimed = MutableStateFlow(false)
    private val isStarted = MutableStateFlow(false)

    /**
     * Before the first frame of a new process: locks the app, or ends a session nobody has used for too long. Later calls
     * only wait for the first.
     */
    public suspend fun start() {
        if (!isStartClaimed.compareAndSet(expect = false, update = true)) {
            isStarted.first { it }
            return
        }
        if (session.isActive.first()) startProtected() else repository.clear()
        isStarted.value = true
    }

    private suspend fun startProtected() {
        val stored = repository.protection.first()
        mutableProtection.value = stored
        val idle = repository.lastAction()?.age(clock) ?: Duration.ZERO
        when {
            // The app was closed between the last wrong PIN and the end of the session.
            stored.attemptsLeft == 0 -> endNow()
            stored.hasPin -> mutableStatus.value = LockStatus.Locked
            idle >= LIMIT -> endNow()
            else -> lastAction.value = clock.uptime() - idle
        }
        isSessionActive.value = session.isActive.first()
    }

    private suspend fun endNow() {
        session.end()
        repository.clear()
    }

    /** Watches the session and the time once [start] is done. Never returns. */
    public suspend fun run() {
        isStarted.first { it }
        coroutineScope {
            launch { repository.protection.collect { mutableProtection.value = it } }
            var isStoredSession = isSessionActive.value
            session.isActive.distinctUntilChanged().collectLatest { isActive ->
                isSessionActive.value = isActive
                if (isActive) {
                    if (!isStoredSession) lastAction.value = clock.uptime()
                    watchTime()
                } else {
                    isStoredSession = false
                    withContext(NonCancellable) {
                        // The server ended it under the lock: nothing of it may be seen when the lock goes.
                        if (status.value == LockStatus.Locked) session.end()
                        repository.clear()
                    }
                    // While Closing, the end of the session decides when the screens may be seen again.
                    mutableStatus.updateUnless(LockStatus.Closing, LockStatus.Open)
                }
            }
        }
    }

    private suspend fun watchTime() {
        while (true) {
            val nextCheck = checkTime()
            if (nextCheck != null) {
                delay(nextCheck)
            } else {
                status.first { it != LockStatus.Locked && it != LockStatus.Closing }
            }
        }
    }

    /** Moves [status] to what the time says; returns when to look again, `null` when only the user can change it. */
    private fun checkTime(): Duration? {
        val current = status.value
        if (!isSessionActive.value || current == LockStatus.Locked || current == LockStatus.Closing) return null
        val idle = clock.uptime() - lastAction.value
        return when {
            idle < ASK_AFTER -> {
                mutableStatus.compareAndSet(current, LockStatus.Open)
                ASK_AFTER - idle
            }
            idle < LIMIT -> {
                val secondsLeft = (LIMIT - idle).inWholeSecondsRoundedUp()
                mutableStatus.compareAndSet(current, LockStatus.Asking(secondsLeft))
                LIMIT - idle - (secondsLeft - 1).seconds
            }
            protection.value.hasPin -> {
                mutableStatus.compareAndSet(current, LockStatus.Locked)
                null
            }
            else -> {
                if (mutableStatus.compareAndSet(current, LockStatus.Closing)) finishClosing()
                null
            }
        }
    }

    /** A touch or typing. While the app asks, only an answer counts. */
    public fun onUserAction() {
        if (status.value != LockStatus.Open) return
        val now = clock.uptime()
        lastAction.value = now
        val saved = lastSaved.value
        if (isSessionActive.value && (saved == null || now - saved >= SAVE_EVERY)) saveLastAction()
    }

    /** The app is visible again. Timers stand still while the device sleeps, so the time is checked here, at once. */
    public fun onForeground() {
        checkTime()
    }

    public fun onBackground() {
        if (isSessionActive.value) saveLastAction()
    }

    private fun saveLastAction() {
        val uptime = lastAction.value
        lastSaved.value = uptime
        val mark = ActionMark(uptime, at = clock.now() - (clock.uptime() - uptime))
        scope.launch { repository.saveLastAction(mark) }
    }

    /** "Yes, I'm here." Too late once the app is locked. */
    public fun stay() {
        val current = status.value
        if (current is LockStatus.Asking) open(from = current)
    }

    /** The right PIN unlocks the app; the last wrong one ends the session. Also asked before the PIN is changed. */
    public suspend fun checkPin(pin: String): Outcome<PinCheck> = repository.checkPin(pin).onSuccess { check ->
        when (check) {
            PinCheck.Accepted -> unlock()
            PinCheck.NoAttemptsLeft -> endSession()
            is PinCheck.Wrong -> Unit
        }
    }

    /** The device has recognized its owner. */
    public fun unlock() {
        open(from = LockStatus.Locked)
    }

    private fun open(from: LockStatus) {
        // First the time: the other way round, a check in between would ask again.
        lastAction.value = clock.uptime()
        mutableStatus.compareAndSet(from, LockStatus.Open)
    }

    /** "Log out", a forgotten PIN, or no attempts left. The person's data stays on the device for them. */
    public fun endSession() {
        while (true) {
            val current = status.value
            if (current == LockStatus.Closing) return
            if (mutableStatus.compareAndSet(current, LockStatus.Closing)) return finishClosing()
        }
    }

    private fun finishClosing() {
        scope.launch {
            endNow()
            mutableStatus.value = LockStatus.Open
        }
    }

    private fun MutableStateFlow<LockStatus>.updateUnless(exception: LockStatus, new: LockStatus) {
        while (true) {
            val current = value
            if (current == exception || compareAndSet(current, new)) return
        }
    }

    private fun Duration.inWholeSecondsRoundedUp(): Int = ((inWholeMilliseconds + 999) / 1000).toInt()

    public companion object {
        public val ASK_AFTER: Duration = 10.minutes
        public val ANSWER_WITHIN: Duration = 60.seconds
        private val LIMIT = ASK_AFTER + ANSWER_WITHIN

        /** How much a crash may take away from the last action. */
        private val SAVE_EVERY = 1.minutes
    }
}
