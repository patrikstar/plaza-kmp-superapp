package io.github.patrikstar.plaza.feature.applock.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/** The PIN and what belongs to it, kept on the device. All of it is one person's: [clear] when their session ends. */
public interface AppLockRepository {
    public val protection: Flow<LockProtection>

    /** Sets the first PIN or a new one; biometrics stay as they are. */
    public suspend fun setPin(pin: String): Outcome<Unit>

    /** A wrong PIN is counted before the answer comes, so closing the app doesn't give the attempt back. */
    public suspend fun checkPin(pin: String): Outcome<PinCheck>

    /** Turns biometrics off too: they are only a faster way past the PIN. */
    public suspend fun removePin(): Outcome<Unit>

    public suspend fun setBiometrics(isOn: Boolean): Outcome<Unit>

    /** `null` when nothing is known yet, e.g. after a sign-in. */
    public suspend fun lastAction(): ActionMark?

    public suspend fun saveLastAction(mark: ActionMark)

    public suspend fun clear()
}
