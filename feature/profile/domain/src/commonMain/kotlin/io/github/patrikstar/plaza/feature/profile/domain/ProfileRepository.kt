package io.github.patrikstar.plaza.feature.profile.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/** The signed-in person's profile. The server has it; here it is in memory only, so nothing personal stays on the device. */
public interface ProfileRepository {
    /**
     * Shows the last known profile at once and asks for a newer one; fails only when none is known and it can't be loaded.
     * Then follows [update].
     */
    public fun observeProfile(): Flow<Profile>

    /** All of the [change] or nothing. Only fields in [Profile.editable] can change. */
    public suspend fun update(change: ProfileChange): Outcome<Unit>

    /** Asks the server who the user is, and so whether the session is still good there. Offline it only fails. */
    public suspend fun refresh(): Outcome<Unit>

    /**
     * Deletes the user on the server for good, then signs out. A wrong password is [ProfileErrorCodes.PASSWORD_WRONG], a
     * purchase or a sale that isn't over [ProfileErrorCodes.MONEY_HELD]; after any failure the profile and the session are still there.
     */
    public suspend fun delete(password: String): Outcome<Unit>
}
