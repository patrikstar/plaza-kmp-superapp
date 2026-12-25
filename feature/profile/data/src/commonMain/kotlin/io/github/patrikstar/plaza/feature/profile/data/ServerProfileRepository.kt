package io.github.patrikstar.plaza.feature.profile.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.auth.api.UserSession
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApi
import io.github.patrikstar.plaza.feature.profile.contract.ProfileFields
import io.github.patrikstar.plaza.feature.profile.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.profile.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.feature.profile.domain.Profile
import io.github.patrikstar.plaza.feature.profile.domain.ProfileChange
import io.github.patrikstar.plaza.feature.profile.domain.ProfileField
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository
import io.github.patrikstar.plaza.shared.kernel.Country
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.patch
import io.ktor.client.plugins.resources.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

/** The profile in memory (ADR-044). Its name and country also go into the session, which works offline. */
internal class ServerProfileRepository(
    private val client: ServerClient,
    private val userSession: UserSession,
) : ProfileRepository {

    private class Known(val userId: String, val profile: Profile)

    private val known = MutableStateFlow<Known?>(null)

    /** One request at a time: a slow answer can't undo a later change. */
    private val requests = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeProfile(): Flow<Profile> = userSession.session.map {
        it?.userId
    }.distinctUntilChanged().flatMapLatest { userId ->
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

    override suspend fun refresh(): Outcome<Unit> = load()

    private suspend fun load(): Outcome<Unit> = request { client.http.get(ProfileApi()).body() }

    override suspend fun update(change: ProfileChange): Outcome<Unit> = request {
        client.http.patch(ProfileApi()) { setBody(change.toRequest()) }.body()
    }

    private suspend fun request(send: suspend () -> ProfileResponse): Outcome<Unit> = requests.withLock {
        networkCall {
            val answer = send()
            userSession.updateUser(answer.id, answer.name, answer.email, Country.of(answer.country))
            known.value = Known(answer.id, answer.toDomain())
        }
    }

    override suspend fun delete(password: String): Outcome<Unit> = networkCall {
        client.http.post(ProfileApi.Delete()) { setBody(DeleteProfileRequest(password)) }
        userSession.signOut()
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
