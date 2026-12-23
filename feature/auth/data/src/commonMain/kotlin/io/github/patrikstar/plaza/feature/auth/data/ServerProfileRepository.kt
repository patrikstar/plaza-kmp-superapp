package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.auth.contract.ProfileApi
import io.github.patrikstar.plaza.feature.auth.contract.ProfileFields
import io.github.patrikstar.plaza.feature.auth.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.auth.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.feature.auth.domain.Profile
import io.github.patrikstar.plaza.feature.auth.domain.ProfileChange
import io.github.patrikstar.plaza.feature.auth.domain.ProfileField
import io.github.patrikstar.plaza.feature.auth.domain.ProfileRepository
import io.github.patrikstar.plaza.shared.kernel.Country
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.patch
import io.ktor.client.request.setBody
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

/** The profile in memory (ADR-044). Its name and country also go into the session, which works offline. */
internal class ServerProfileRepository(
    private val client: ServerClient,
    private val store: SessionStore,
) : ProfileRepository {

    private class Known(val userId: String, val profile: Profile)

    private val known = MutableStateFlow<Known?>(null)

    /** One request at a time: a slow answer can't undo a later change. */
    private val requests = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeProfile(): Flow<Profile> = store.id.flatMapLatest { userId ->
        flow {
            if (userId == null) return@flow
            val last = known.value?.takeIf { it.userId == userId }
            if (last == null) {
                load().getOrThrow()
            } else {
                emit(last.profile)
                // Without the server the last one is still worth showing.
                load()
            }
            emitAll(known.mapNotNull { current -> current?.takeIf { it.userId == userId }?.profile })
        }
    }.distinctUntilChanged()

    private suspend fun load(): Outcome<Unit> = request { client.http.get(ProfileApi()).body() }

    override suspend fun update(change: ProfileChange): Outcome<Unit> = request {
        client.http.patch(ProfileApi()) { setBody(change.toRequest()) }.body()
    }

    private suspend fun request(send: suspend () -> ProfileResponse): Outcome<Unit> = requests.withLock {
        networkCall {
            val answer = send()
            store.updateProfile(answer)
            known.value = Known(answer.id, answer.toDomain())
        }
    }
}

private fun ProfileChange.toRequest() = UpdateProfileRequest(
    firstName = firstName,
    lastName = lastName,
    birthDate = birthDate?.toString(),
    country = country?.code,
    phone = phone,
)

private fun ProfileResponse.toDomain() = Profile(
    name = name,
    email = email,
    firstName = firstName,
    lastName = lastName,
    birthDate = birthDate?.let(LocalDate.Formats.ISO::parseOrNull),
    country = Country.of(country),
    phone = phone,
    editable = FIELDS.filterKeys { it in editable }.values.toSet(),
)

private val FIELDS = mapOf(
    ProfileFields.FIRST_NAME to ProfileField.FirstName,
    ProfileFields.LAST_NAME to ProfileField.LastName,
    ProfileFields.BIRTH_DATE to ProfileField.BirthDate,
    ProfileFields.COUNTRY to ProfileField.Country,
    ProfileFields.PHONE to ProfileField.Phone,
)
