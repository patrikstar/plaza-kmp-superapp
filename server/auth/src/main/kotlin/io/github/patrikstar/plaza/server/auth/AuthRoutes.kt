package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.feature.auth.contract.AuthApi
import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApi
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.SignedInUser
import io.github.patrikstar.plaza.server.common.parseUuid
import io.github.patrikstar.plaza.server.common.respondProblem
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.AuthenticationConfig
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimitConfig
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.resources.get
import io.ktor.server.resources.patch
import io.ktor.server.resources.post
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import kotlin.time.Duration.Companion.minutes

internal fun Route.authRoutes(auth: AuthService) {
    rateLimit(AUTH_LIMIT) {
        post<AuthApi.SignUp> { call.respond(auth.signUp(call.receive())) }
        post<AuthApi.SignIn> { call.respond(auth.signIn(call.receive())) }
        post<AuthApi.Challenge.Verify> { call.respond(auth.verifyCode(it.parent.id, call.receive())) }
        post<AuthApi.Challenge.Resend> { call.respond(auth.resendCode(it.parent.id)) }
        post<AuthApi.PasswordReset> { call.respond(auth.requestPasswordReset(call.receive())) }
        post<AuthApi.PasswordReset.Verify> { call.respond(auth.verifyResetCode(it.id, call.receive())) }
        post<AuthApi.PasswordReset.Complete> { call.respond(auth.completePasswordReset(call.receive())) }
        post<AuthApi.Refresh> { call.respond(auth.refresh(call.receive())) }
    }
    authenticate(ACCESS_TOKEN) {
        post<AuthApi.Password> {
            auth.changePassword(call.signedInUser().id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        get<ProfileApi> { call.respond(auth.profile(call.signedInUser().id)) }
        patch<ProfileApi> { call.respond(auth.updateProfile(call.signedInUser().id, call.receive())) }
        post<ProfileApi.Delete> {
            auth.deleteAccount(call.signedInUser().id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

/** [ACCESS_TOKEN] for every feature's routes: a valid token makes its owner the call's [SignedInUser]. */
internal fun AuthenticationConfig.accessToken(tokens: AccessTokens) {
    jwt(ACCESS_TOKEN) {
        verifier(tokens.verifier)
        validate { credential -> credential.subject?.let(::parseUuid)?.let(::SignedInUser) }
        challenge { _, _ ->
            call.respondProblem(
                ApiException(HttpStatusCode.Unauthorized, AuthApiErrorCodes.TOKEN_INVALID, "No valid access token"),
            )
        }
    }
}

/** Per address, on top of the limit per email ([AttemptKind]): one machine can't try many emails either. */
fun RateLimitConfig.authLimit() {
    register(AUTH_LIMIT) {
        rateLimiter(limit = REQUESTS_PER_MINUTE, refillPeriod = 1.minutes)
        requestKey { call -> call.request.origin.remoteAddress }
    }
}

private val AUTH_LIMIT = RateLimitName("auth")
private const val REQUESTS_PER_MINUTE = 60
