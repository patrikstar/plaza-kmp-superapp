package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.profile.domain.Profile
import io.github.patrikstar.plaza.feature.profile.domain.ProfileChange
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository
import kotlinx.coroutines.flow.Flow

/** Only [refresh] matters to the graph; the rest is never called. */
internal class CheckedProfile : ProfileRepository {
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return Outcome.Success(Unit)
    }

    override fun observeProfile(): Flow<Profile> = error("unused")

    override suspend fun update(change: ProfileChange): Outcome<Unit> = error("unused")

    override suspend fun delete(password: String): Outcome<Unit> = error("unused")
}
