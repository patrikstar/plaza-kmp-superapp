package io.github.patrikstar.plaza.feature.auth.domain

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
}
