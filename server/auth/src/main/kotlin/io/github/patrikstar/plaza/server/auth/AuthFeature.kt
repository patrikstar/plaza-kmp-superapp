package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.server.common.Argon2Hasher
import io.github.patrikstar.plaza.server.common.DeletedProfilesListener
import io.github.patrikstar.plaza.server.common.IdentityChecks
import io.github.patrikstar.plaza.server.common.MailConfig
import io.github.patrikstar.plaza.server.common.Mailer
import io.github.patrikstar.plaza.server.common.OpenLoans
import io.github.patrikstar.plaza.server.common.RegisteredPerson
import io.github.patrikstar.plaza.server.common.RegisteredPersons
import io.github.patrikstar.plaza.server.common.SmtpMailer
import io.github.patrikstar.plaza.server.common.UnsettledMoney
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.routing.routing
import java.security.SecureRandom
import java.time.Clock
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/** @property tokenSecret signs access tokens; whoever knows it can be anybody. */
class AuthConfig(val tokenSecret: String) {
    init {
        require(tokenSecret.length >= MIN_SECRET_LENGTH) {
            "The token secret must have at least $MIN_SECRET_LENGTH characters"
        }
    }

    private companion object {
        /** 256 bits, the length HMAC-SHA256 is meant for. */
        const val MIN_SECRET_LENGTH = 32
    }
}

/**
 * Needs a [Database], an [AuthConfig] and a [MailConfig] from the assembler, [IdentityChecks] from `server:kyc`,
 * [UnsettledMoney] from `server:transfers`, [OpenLoans] from `server:loans` and the [DeletedProfilesListener] from `server:split`. Gives every feature the
 * [UserDirectory] and [RegisteredPersons].
 */
val authModule: Module = module {
    single<Clock> { create(::systemClock) }
    single<AccessTokens> { create(::accessTokens) }
    single<Mailer> { create(::smtpMailer) }
    single<AuthStore> { create(::authStore) }
    single<AuthService> { create(::authService) }
    single<UserDirectory> { create(::userDirectory) }
    single<RegisteredPersons> { create(::registeredPersons) }
}

/** Access tokens for the whole server, and the routes of accounts and sign-in. Needs [authLimit] installed. */
fun Application.authFeature() {
    val tokens = get<AccessTokens>()
    val service = get<AuthService>()
    install(Authentication) { accessToken(tokens) }
    routing { authRoutes(service) }
}

private fun systemClock(): Clock = Clock.systemUTC()

private fun accessTokens(config: AuthConfig, clock: Clock) = AccessTokens(config.tokenSecret, clock)

private fun smtpMailer(config: MailConfig): Mailer = SmtpMailer(config)

private fun authStore(database: Database): AuthStore = PostgresAuthStore(database)

private fun userDirectory(store: AuthStore): UserDirectory = AuthUserDirectory(store)

private fun registeredPersons(store: AuthStore) = RegisteredPersons { userId ->
    store.transaction { findUser(userId) }?.person?.let {
        RegisteredPerson(it.firstName, it.lastName, it.birthDate, it.country)
    }
}

private fun authService(
    store: AuthStore,
    tokens: AccessTokens,
    mailer: Mailer,
    identityChecks: IdentityChecks,
    unsettled: UnsettledMoney,
    loans: OpenLoans,
    deletedProfiles: DeletedProfilesListener,
    clock: Clock,
) = AuthService(
    store,
    Argon2Hasher,
    tokens,
    mailer,
    identityChecks,
    unsettled,
    loans,
    deletedProfiles,
    clock,
    SecureRandom(),
)
