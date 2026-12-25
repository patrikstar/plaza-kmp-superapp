package io.github.patrikstar.plaza.feature.profile.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.AppErrorException
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.profile.domain.Profile
import io.github.patrikstar.plaza.feature.profile.domain.ProfileChange
import io.github.patrikstar.plaza.feature.profile.domain.ProfileField
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate

/** [error] fails the next loads and updates. */
internal class FakeProfileRepository(profile: Profile = OLENA_PROFILE) : ProfileRepository {
    val profile = MutableStateFlow(profile)
    val changes = mutableListOf<ProfileChange>()
    var error: AppError? = null

    /** What the server answers an update with. */
    var answer: Profile? = null

    override fun observeProfile(): Flow<Profile> = flow {
        error?.let { throw AppErrorException(it) }
        emitAll(profile)
    }

    override suspend fun update(change: ProfileChange): Outcome<Unit> {
        error?.let { return Outcome.Failure(it) }
        changes += change
        answer?.let { profile.value = it }
        return Outcome.Success(Unit)
    }

    override suspend fun refresh(): Outcome<Unit> = Outcome.Success(Unit)

    val deletePasswords = mutableListOf<String>()
    var deleteResult: Outcome<Unit> = Outcome.Success(Unit)

    override suspend fun delete(password: String): Outcome<Unit> {
        deletePasswords += password
        return deleteResult
    }
}

internal val OLENA_PROFILE = Profile(
    name = "Olena Koval",
    email = "olena@example.com",
    firstName = "Olena",
    lastName = "Koval",
    birthDate = LocalDate(1990, 12, 31),
    country = Country.UA,
    phone = "+380501234567",
    editable = ProfileField.entries.toSet(),
)
