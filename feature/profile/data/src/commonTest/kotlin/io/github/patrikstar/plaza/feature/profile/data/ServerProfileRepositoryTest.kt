package io.github.patrikstar.plaza.feature.profile.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.SessionTokens
import io.github.patrikstar.plaza.core.network.signedInServerClient
import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApiErrorCodes
import io.github.patrikstar.plaza.feature.profile.domain.Profile
import io.github.patrikstar.plaza.feature.profile.domain.ProfileChange
import io.github.patrikstar.plaza.feature.profile.domain.ProfileErrorCodes
import io.github.patrikstar.plaza.feature.profile.domain.ProfileField
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class ServerProfileRepositoryTest {

    private val server = FakeProfileServer()
    private val userSession = FakeUserSession(USER)
    private val repository = ServerProfileRepository(
        signedInServerClient(server.engine, ServerAddress("http://localhost:8080"), Tokens),
        userSession,
    )

    @Test
    fun aProfileFromBeforeSignUpAskedHasOnlyACountry() = runTest {
        val expected = Profile(
            name = "Demo User",
            email = "demo@plaza.dev",
            firstName = null,
            lastName = null,
            birthDate = null,
            country = Country.UA,
            phone = null,
            editable = setOf(ProfileField.Country, ProfileField.Phone),
        )
        assertEquals(expected, repository.observeProfile().first())
    }

    @Test
    fun aChangeIsSentAloneAndReachesTheSession() = runTest {
        repository.observeProfile().test {
            assertEquals(Country.UA, awaitItem().country)

            assertIs<Outcome.Success<Unit>>(repository.update(ProfileChange(country = Country.DE)))

            assertEquals(Country.DE, awaitItem().country)
        }
        assertEquals("""PATCH /v1/profile {"country":"DE"}""", server.requests.last())
        assertEquals("user-1 Demo User demo@plaza.dev DE", userSession.updates.last())
    }

    @Test
    fun withoutTheServerTheLastProfileIsShown() = runTest {
        server.isDown = true
        assertFailsWith<Exception> { repository.observeProfile().first() }

        server.isDown = false
        val loaded = repository.observeProfile().first()
        server.isDown = true

        assertEquals(loaded, repository.observeProfile().first())
        assertFailure(CommonErrorCodes.SERVER_UNAVAILABLE, repository.update(ProfileChange(phone = "+380501234567")))
        assertFailure(CommonErrorCodes.SERVER_UNAVAILABLE, repository.refresh())
        assertEquals(loaded, repository.observeProfile().first())
    }

    @Test
    fun theNextUserDoesNotSeeThePreviousProfile() = runTest {
        repository.observeProfile().first()
        userSession.signOut()

        server.userId = "user-2"
        server.country = "FR"
        userSession.session.value = USER.copy(userId = "user-2")

        assertEquals(Country.FR, repository.observeProfile().first().country)
    }

    @Test
    fun deletingTheProfileSignsOut() = runTest {
        assertEquals(Outcome.Success(Unit), repository.delete(FakeProfileServer.PASSWORD))

        assertEquals("""POST /v1/profile/delete {"password":"plaza-demo"}""", server.requests.last())
        assertNull(userSession.session.value)
    }

    @Test
    fun aFailedDeletionKeepsTheSession() = runTest {
        assertFailure(ProfileErrorCodes.PASSWORD_WRONG, repository.delete("wrong"))
        server.isDown = true
        assertFailure(CommonErrorCodes.SERVER_UNAVAILABLE, repository.delete(FakeProfileServer.PASSWORD))

        assertNotNull(userSession.session.value)
    }

    /** Presentation can't see the contract, so its codes are a copy (ADR-033). */
    @Test
    fun errorCodesAreTheServers() {
        assertEquals(ProfileApiErrorCodes.PASSWORD_WRONG, ProfileErrorCodes.PASSWORD_WRONG)
        assertEquals(ProfileApiErrorCodes.MONEY_HELD, ProfileErrorCodes.MONEY_HELD)
        assertEquals(ProfileApiErrorCodes.LOAN_OPEN, ProfileErrorCodes.LOAN_OPEN)
    }

    private fun assertFailure(code: String, outcome: Outcome<Unit>) =
        assertEquals(code, assertIs<Outcome.Failure>(outcome).error.code)

    private object Tokens : SessionTokens {
        override suspend fun accessToken() = "access-1"

        override suspend fun refresh(rejected: String?): String? = null
    }

    private companion object {
        val USER = Session("user-1", "Demo User", "demo@plaza.dev")
    }
}
