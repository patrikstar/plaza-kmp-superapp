package io.github.patrikstar.plaza.feature.applock.data

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.feature.applock.domain.ActionMark
import io.github.patrikstar.plaza.feature.applock.domain.AppLockRepository
import io.github.patrikstar.plaza.feature.applock.domain.LockProtection
import io.github.patrikstar.plaza.feature.applock.domain.PinCheck
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal class DataStoreAppLockRepository(private val file: DataStore<StoredLock>) : AppLockRepository {

    override val protection: Flow<LockProtection> = file.data.map { it.toProtection() }.distinctUntilChanged()

    override suspend fun setPin(pin: String): Outcome<Unit> {
        require(pin.length == LockProtection.PIN_LENGTH && pin.all { it in '0'..'9' }) { "Not a PIN" }
        return write { withPin(pin) }
    }

    /** The check is the write: its answer exists only once the attempt is in the file. */
    override suspend fun checkPin(pin: String): Outcome<PinCheck> = outcomeOf {
        var isAccepted = false
        val updated = file.updateData { stored ->
            isAccepted = stored.attemptsLeft > 0 && stored.pin.isNotEmpty() && stored.pin == pin
            stored.withFailedAttempts(if (isAccepted) 0 else stored.failedAttempts + 1)
        }
        when {
            isAccepted -> PinCheck.Accepted
            updated.attemptsLeft == 0 -> PinCheck.NoAttemptsLeft
            else -> PinCheck.Wrong(updated.attemptsLeft)
        }
    }

    override suspend fun removePin(): Outcome<Unit> = write { withoutPin() }

    override suspend fun setBiometrics(isOn: Boolean): Outcome<Unit> = write { withBiometrics(isOn) }

    override suspend fun lastAction(): ActionMark? = file.data.first().toActionMark()

    override suspend fun saveLastAction(mark: ActionMark) {
        // Best effort: a full disk is no reason to stop the app, and the next action saves again.
        outcomeOf { file.updateData { it.withLastAction(mark) } }
    }

    override suspend fun clear() {
        file.updateData { StoredLock.Empty }
    }

    private suspend fun write(change: StoredLock.() -> StoredLock): Outcome<Unit> =
        outcomeOf { file.updateData { it.change() } }.map { }
}
