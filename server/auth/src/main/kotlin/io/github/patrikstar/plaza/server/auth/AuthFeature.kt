package io.github.patrikstar.plaza.server.auth

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.routing.routing
import java.security.SecureRandom
import java.time.Clock
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/**
 * @property tokenSecret signs access tokens; whoever knows it can be anybody.
 * @property addDemoAccount adds `demo@plaza.dev` / `plaza-demo`, whose codes only a local mailbox can receive.
 */
class AuthConfig(val tokenSecret: String, val addDemoAccount: Boolean) {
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

/** Needs a [Database], an [AuthConfig] and a [MailConfig] from the assembler. */
val authModule: Module = module {
    single<Clock> { create(::systemClock) }
    single<AccessTokens> { create(::accessTokens) }
    single<Mailer> { create(::smtpMailer) }
    single<AuthStore> { create(::authStore) }
    single<AuthService> { create(::authService) }
}

/** Access tokens for the whole server, and the routes of accounts and sign-in. */
fun Application.authFeature() {
    val tokens = get<AccessTokens>()
    val service = get<AuthService>()
    // Before the first request, like the migrations: a sign-in must not find the account missing.
    if (get<AuthConfig>().addDemoAccount) runBlocking { service.addDemoAccount() }
    install(Authentication) { accessToken(tokens) }
    install(RateLimit) { authLimit() }
    routing { authRoutes(service) }
}

private fun systemClock(): Clock = Clock.systemUTC()

private fun accessTokens(config: AuthConfig, clock: Clock) = AccessTokens(config.tokenSecret, clock)

private fun smtpMailer(config: MailConfig): Mailer = SmtpMailer(config)

private fun authStore(database: Database): AuthStore = PostgresAuthStore(database)

private fun authService(store: AuthStore, tokens: AccessTokens, mailer: Mailer, clock: Clock) =
    AuthService(store, Argon2Hasher, tokens, mailer, clock, SecureRandom())
