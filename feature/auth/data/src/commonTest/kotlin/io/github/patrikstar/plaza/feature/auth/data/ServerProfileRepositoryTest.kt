package io.github.patrikstar.plaza.feature.auth.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.auth.domain.Profile
import io.github.patrikstar.plaza.feature.auth.domain.ProfileChange
import io.github.patrikstar.plaza.feature.auth.domain.ProfileField
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class ServerProfileRepositoryTest {

    private val auth = AuthFixture()
    private val server = auth.server
    private val repository = ServerProfileRepository(auth.client, auth.store)

    @Test
    fun aProfileFromBeforeSignUpAskedHasOnlyACountry() = runTest {
        auth.signIn()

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
    fun aChangeIsSentAloneAndReachesEveryone() = runTest {
        auth.signIn()
        assertEquals(Country.UA, auth.store.country.first())

        repository.observeProfile().test {
            assertEquals(Country.UA, awaitItem().country)

            assertIs<Outcome.Success<Unit>>(repository.update(ProfileChange(country = Country.DE)))

            assertEquals(Country.DE, awaitItem().country)
        }
        assertEquals("""PATCH /v1/profile {"country":"DE"}""", server.requests.last())
        assertEquals(Country.DE, auth.store.country.first())
    }

    @Test
    fun withoutTheServerTheLastProfileIsShown() = runTest {
        auth.signIn()
        server.isDown = true
        assertFailsWith<Exception> { repository.observeProfile().first() }

        server.isDown = false
        val loaded = repository.observeProfile().first()
        server.isDown = true

        assertEquals(loaded, repository.observeProfile().first())
        val refused = repository.update(ProfileChange(phone = "+380501234567"))
        assertEquals(CommonErrorCodes.SERVER_UNAVAILABLE, assertIs<Outcome.Failure>(refused).error.code)
        assertEquals(loaded, repository.observeProfile().first())
    }

    @Test
    fun theNextUserDoesNotSeeThePreviousProfile() = runTest {
        auth.signIn()
        repository.observeProfile().first()
        auth.repository.signOut()
        assertNull(auth.store.country.first())

        server.userId = "user-2"
        server.country = "FR"
        auth.signIn()

        assertEquals(Country.FR, repository.observeProfile().first().country)
    }
}
