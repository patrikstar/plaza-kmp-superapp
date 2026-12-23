package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.feature.auth.contract.AuthApi
import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.NewPasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.PasswordResetRequest
import io.github.patrikstar.plaza.feature.auth.contract.RefreshRequest
import io.github.patrikstar.plaza.feature.auth.contract.ResetPermissionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignInRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.TokensResponse
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyResetCodeRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.post
import io.ktor.client.request.setBody

/**
 * The part of the API that needs no access token. Failures are thrown: call it inside `networkCall { }`.
 *
 * @param http `serverHttpClient`, not the signed-in one: that one needs a session, and this is where sessions start.
 */
internal class AuthServer(private val http: HttpClient) {

    suspend fun signUp(request: SignUpRequest): ChallengeResponse =
        http.post(AuthApi.SignUp()) { setBody(request) }.body()

    suspend fun signIn(request: SignInRequest): ChallengeResponse =
        http.post(AuthApi.SignIn()) { setBody(request) }.body()

    suspend fun verifyCode(challengeId: String, request: VerifyCodeRequest): SessionResponse =
        http.post(AuthApi.Challenge.Verify(AuthApi.Challenge(challengeId))) { setBody(request) }.body()

    suspend fun resendCode(challengeId: String): ChallengeResponse =
        http.post(AuthApi.Challenge.Resend(AuthApi.Challenge(challengeId))).body()

    suspend fun requestPasswordReset(request: PasswordResetRequest): ChallengeResponse =
        http.post(AuthApi.PasswordReset()) { setBody(request) }.body()

    suspend fun verifyResetCode(challengeId: String, request: VerifyResetCodeRequest): ResetPermissionResponse =
        http.post(AuthApi.PasswordReset.Verify(challengeId)) { setBody(request) }.body()

    suspend fun completePasswordReset(request: NewPasswordRequest): SessionResponse =
        http.post(AuthApi.PasswordReset.Complete()) { setBody(request) }.body()

    suspend fun refresh(request: RefreshRequest): TokensResponse =
        http.post(AuthApi.Refresh()) { setBody(request) }.body()
}
