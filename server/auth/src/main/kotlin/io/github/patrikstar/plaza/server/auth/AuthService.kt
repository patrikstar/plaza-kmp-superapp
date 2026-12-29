package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.ChangePasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.NewPasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.PasswordResetRequest
import io.github.patrikstar.plaza.feature.auth.contract.RefreshRequest
import io.github.patrikstar.plaza.feature.auth.contract.ResetPermissionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignInRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRules
import io.github.patrikstar.plaza.feature.auth.contract.SignedInUser
import io.github.patrikstar.plaza.feature.auth.contract.TokensResponse
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyResetCodeRequest
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApiErrorCodes
import io.github.patrikstar.plaza.feature.profile.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.profile.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.DeletedProfilesListener
import io.github.patrikstar.plaza.server.common.IdentityChecks
import io.github.patrikstar.plaza.server.common.Mailer
import io.github.patrikstar.plaza.server.common.OpenLoans
import io.github.patrikstar.plaza.server.common.SecretHasher
import io.github.patrikstar.plaza.server.common.UnsettledMoney
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.parseUuid
import io.github.patrikstar.plaza.server.common.tryNow
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.http.HttpStatusCode
import java.security.SecureRandom
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import kotlin.time.toKotlinDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

/**
 * The rules of registration, sign-in, sessions (ADR-021, ADR-033) and a forgotten password (ADR-043).
 *
 * A failure that must be remembered (a wrong code, a stolen token) is returned from its transaction and thrown after
 * it: throwing inside would undo the write.
 */
internal class AuthService(
    private val store: AuthStore,
    private val hasher: SecretHasher,
    private val accessTokens: AccessTokens,
    private val mailer: Mailer,
    private val identityChecks: IdentityChecks,
    private val unsettled: UnsettledMoney,
    private val loans: OpenLoans,
    private val deletedProfiles: DeletedProfilesListener,
    private val clock: Clock,
    private val random: SecureRandom,
) {
    /** Compared with when there is no account, so the answer takes as long as for a wrong password. */
    private val nobodysHash: String by lazy { hasher.hash(newCode()) }

    /** Answers the same for a taken email; only its owner learns about it, by email. */
    suspend fun signUp(request: SignUpRequest): ChallengeResponse {
        val account = request.validated(today())
        countAttempt(account.email)
        val passwordHash = hash(account.password)
        val isTaken = store.transaction { findUser(account.email) } != null
        return startChallenge(
            purpose = ChallengePurpose.SIGN_UP,
            email = account.email,
            newAccount = if (isTaken) null else ChallengeRecord.NewAccount(account.person, passwordHash),
        )
    }

    suspend fun signIn(request: SignInRequest): ChallengeResponse {
        val email = normalizeEmail(request.email)
        // Too long for any account: not worth a row or a hash.
        if (email.length > SignUpRules.MAX_EMAIL_LENGTH) throw wrongCredentials(HttpStatusCode.Unauthorized)
        countAttempt(email)
        val user = store.transaction { findUser(email) }
        if (!passwordMatches(request.password, user)) throw wrongCredentials(HttpStatusCode.Unauthorized)
        return startChallenge(ChallengePurpose.SIGN_IN, email, newAccount = null)
    }

    suspend fun resendCode(challengeId: String): ChallengeResponse {
        val id = parseUuid(challengeId) ?: throw challengeNotFound()
        val challenge = store.transaction { requireResendable(id) }
        countAttempt(challenge.email, challenge.purpose.attemptKind)
        val code = newCode()
        val codeHash = hash(code)
        val renewed = store.transaction {
            // Checked again: another request may have been faster.
            requireResendable(id).copy(codeHash = codeHash, issuedAt = now(), failedAttempts = 0)
                .also(::updateChallenge)
        }
        sendCode(renewed, code)
        return renewed.toResponse()
    }

    suspend fun verifyCode(challengeId: String, request: VerifyCodeRequest): SessionResponse =
        useCode(challengeId, request.code, accepts = { it != ChallengePurpose.RESET }) { challenge ->
            startSession(userOf(challenge), request.deviceName)
        }.toResponse()

    /** Answers the same for an unknown email; only its owner learns about it, by email. */
    suspend fun requestPasswordReset(request: PasswordResetRequest): ChallengeResponse {
        val email = requireEmail(request.email)
        countAttempt(email, AttemptKind.RESET)
        return startChallenge(ChallengePurpose.RESET, email, newAccount = null)
    }

    suspend fun verifyResetCode(challengeId: String, request: VerifyResetCodeRequest): ResetPermissionResponse =
        useCode(challengeId, request.code, accepts = { it == ChallengePurpose.RESET }) { challenge ->
            // Nobody was told the code for an unknown email, so typing it in was a lucky guess.
            val user = findUser(challenge.email) ?: throw wrongCode()
            val token = SecretToken.create(UUID.randomUUID(), random)
            addPasswordReset(PasswordResetRecord(token.recordId, user.id, token.hash, now()))
            ResetPermissionResponse(token.value, AuthRules.RESET_PERMISSION_LIFETIME.inWholeSeconds)
        }

    /**
     * Whoever knew the old password is out: every session ends, and so does a sign-in that only waits for its code. The
     * password is checked first, so one that is too short doesn't cost the permission.
     */
    suspend fun completePasswordReset(request: NewPasswordRequest): SessionResponse {
        requireNewPassword(request.newPassword)
        val token = SecretToken.parse(request.resetToken) ?: throw resetExpired()
        store.transaction { requirePasswordReset(token) }
        val passwordHash = hash(request.newPassword)
        return store.transaction {
            // Checked again: another request may have been faster.
            val user = findUser(requirePasswordReset(token).userId) ?: throw resetExpired()
            updatePassword(user.id, passwordHash)
            deletePasswordResets(user.id)
            // Before the sessions: a code that is being accepted right now holds its challenge, and its session comes first.
            deleteChallenges(user.email)
            revokeSessions(user.id, now())
            deleteAttempts(user.email, AttemptKind.SIGN_IN)
            startSession(user, request.deviceName)
        }.toResponse()
    }

    /**
     * Like a reset, but the session that asks goes on, so an answer lost on the way signs nobody out. The current password is
     * asked for: an unlocked phone in the wrong hands must not be enough.
     */
    suspend fun changePassword(userId: UUID, request: ChangePasswordRequest) {
        requireNewPassword(request.newPassword)
        val user = requireUser(userId)
        requirePassword(user, request.currentPassword)
        val token = SecretToken.parse(request.refreshToken) ?: throw sessionRevoked()
        val passwordHash = hash(request.newPassword)
        store.transaction {
            // Another request may have been faster: then the password that was checked is an old one.
            if (!replacePassword(userId, oldHash = user.passwordHash, newHash = passwordHash)) throw wrongPassword()
            deletePasswordResets(userId)
            // Before the sessions, as in a reset.
            deleteChallenges(user.email)
            val session = findSession(token.recordId)?.takeIf { it.userId == userId && it.isOf(token) }
                ?: throw sessionRevoked()
            revokeSessions(userId, now(), except = session.id)
            deleteAttempts(user.email, AttemptKind.SIGN_IN)
        }
        // The password is changed already: a mail server that is down must not make it look like a failure.
        tryNow(logger, "The email about a changed password can't be sent") {
            mailer.send(AuthMails.passwordChanged(user.email))
        }
    }

    /** Also by the token before the last refresh: the app may have refreshed while its request was on the way. */
    private fun SessionRecord.isOf(token: SecretToken): Boolean =
        revokedAt == null && (token.hash == refreshHash || token.hash == previousRefreshHash)

    private fun AuthRecords.requirePasswordReset(token: SecretToken): PasswordResetRecord =
        findPasswordReset(token.recordId)
            ?.takeIf { it.tokenHash == token.hash && elapsedSince(it.issuedAt) < AuthRules.RESET_PERMISSION_LIFETIME }
            ?: throw resetExpired()

    /**
     * Gives [use] the challenge if [code] is right, and uses it up. A challenge of a purpose that isn't [accepts]ed is
     * not found: a code opens only what its email said.
     */
    private suspend fun <R> useCode(
        challengeId: String,
        code: String,
        accepts: (ChallengePurpose) -> Boolean,
        use: AuthRecords.(ChallengeRecord) -> R,
    ): R {
        val id = parseUuid(challengeId) ?: throw challengeNotFound()
        val result = store.transaction {
            val challenge = findChallenge(id)?.takeIf { accepts(it.purpose) } ?: throw challengeNotFound()
            when {
                challenge.isLocked -> throw tooManyCodes()
                challenge.age() >= AuthRules.CODE_LIFETIME -> throw codeExpired()
                !hasher.matches(code.take(AuthRules.CODE_LENGTH + 1), challenge.codeHash) -> {
                    val failed = challenge.copy(failedAttempts = challenge.failedAttempts + 1)
                    updateChallenge(failed)
                    Result.failure(if (failed.isLocked) tooManyCodes() else wrongCode())
                }
                else -> {
                    deleteChallenge(id)
                    Result.success(use(challenge))
                }
            }
        }
        return result.getOrThrow()
    }

    /**
     * Swaps a refresh token for a new pair. A token that was already swapped means that two parties have it, and
     * nobody can tell which one is the user: the session ends for both (except within [AuthRules.REFRESH_GRACE]).
     */
    suspend fun refresh(request: RefreshRequest): TokensResponse {
        val token = SecretToken.parse(request.refreshToken) ?: throw ApiException(
            HttpStatusCode.Unauthorized,
            AuthApiErrorCodes.TOKEN_INVALID,
            "Not a refresh token",
        )
        val result = store.transaction {
            val session = findSession(token.recordId) ?: throw sessionRevoked()
            val age = elapsedSince(session.refreshedAt)
            when {
                session.revokedAt != null -> throw sessionRevoked()
                age >= AuthRules.SESSION_LIFETIME -> throw sessionExpired()
                token.hash == session.refreshHash -> Result.success(
                    renewTokens(session.copy(previousRefreshHash = session.refreshHash, refreshedAt = now())),
                )
                // The swap time stays: retrying doesn't make the old token live longer.
                token.hash == session.previousRefreshHash && age < AuthRules.REFRESH_GRACE ->
                    Result.success(renewTokens(session))
                else -> {
                    updateSession(session.copy(revokedAt = now()))
                    Result.failure(sessionRevoked())
                }
            }
        }
        return result.getOrThrow()
    }

    suspend fun profile(userId: UUID): ProfileResponse = requireUser(userId).toProfile()

    suspend fun updateProfile(userId: UUID, request: UpdateProfileRequest): ProfileResponse {
        val isSent = identityChecks.isSent(userId)
        store.transaction {
            val user = lockUser(userId) ?: throw sessionRevoked()
            val person = user.person.changedBy(request, user.person.editable(isSent), today())
            updatePerson(userId, person.fullName ?: user.name, person)
        }
        identityChecks.profileChanged(userId)
        return profile(userId)
    }

    /** Asks for the password again: an unlocked phone in the wrong hands must not be enough. */
    suspend fun deleteAccount(userId: UUID, request: DeleteProfileRequest) {
        requirePassword(requireUser(userId), request.password)
        val affected = store.transaction {
            // The other person would lose their purchase, or their money.
            if (unsettled.currenciesOf(userId).isNotEmpty()) {
                throw conflict(ProfileApiErrorCodes.MONEY_HELD, "A purchase isn't over")
            }
            if (loans.currenciesOf(userId).isNotEmpty()) {
                throw conflict(ProfileApiErrorCodes.LOAN_OPEN, "A loan isn't paid back")
            }
            val user = lockUser(userId) ?: throw sessionRevoked()
            deletedProfiles.onDeleting(userId, user.name).also { deleteUser(userId) }
        }
        deletedProfiles.announce(affected)
    }

    private suspend fun startChallenge(
        purpose: ChallengePurpose,
        email: String,
        newAccount: ChallengeRecord.NewAccount?,
    ): ChallengeResponse {
        val code = newCode()
        val challenge = ChallengeRecord(UUID.randomUUID(), purpose, email, newAccount, hash(code), now())
        store.transaction {
            deleteChallengesIssuedBefore(now() - AuthRules.CHALLENGE_LIFETIME)
            deleteSessionsRefreshedBefore(now() - AuthRules.SESSION_LIFETIME)
            deletePasswordResetsIssuedBefore(now() - AuthRules.RESET_PERMISSION_LIFETIME)
            deleteAttemptsStartedBefore(now() - AttemptKind.entries.maxOf { it.window })
            addChallenge(challenge)
        }
        sendCode(challenge, code)
        return challenge.toResponse()
    }

    private suspend fun sendCode(challenge: ChallengeRecord, code: String) {
        val mail = when {
            challenge.purpose == ChallengePurpose.SIGN_IN -> AuthMails.signInCode(challenge.email, code)
            challenge.purpose == ChallengePurpose.RESET ->
                if (store.transaction { findUser(challenge.email) } != null) {
                    AuthMails.resetCode(challenge.email, code)
                } else {
                    AuthMails.nothingToReset(challenge.email)
                }
            challenge.newAccount != null -> AuthMails.signUpCode(challenge.email, code)
            else -> AuthMails.emailTaken(challenge.email)
        }
        try {
            mailer.send(mail)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            throw ApiException(
                HttpStatusCode.ServiceUnavailable,
                ApiErrorCodes.SERVER_UNAVAILABLE,
                "The email can't be sent",
                cause = exception,
            )
        }
    }

    private fun AuthRecords.requireResendable(id: UUID): ChallengeRecord {
        val challenge = findChallenge(id) ?: throw challengeNotFound()
        if (challenge.isLocked) throw tooManyCodes()
        if (challenge.age() < AuthRules.RESEND_COOLDOWN) {
            throw ApiException(
                HttpStatusCode.TooManyRequests,
                AuthApiErrorCodes.OTP_RESEND_TOO_SOON,
                "A new code can't be sent yet",
            )
        }
        return challenge
    }

    /** The account the right code opens: an existing one, or the one a sign-up asked for. */
    private fun AuthRecords.userOf(challenge: ChallengeRecord): UserRecord = when (challenge.purpose) {
        ChallengePurpose.SIGN_IN -> findUser(challenge.email) ?: throw challengeNotFound()
        ChallengePurpose.SIGN_UP -> {
            // Nobody was told the code for a taken email, so typing it in was a lucky guess.
            val account = challenge.newAccount ?: throw wrongCode()
            val user = UserRecord(
                id = UUID.randomUUID(),
                email = challenge.email,
                name = checkNotNull(account.person.fullName) { "A sign-up without a name" },
                person = account.person,
                passwordHash = account.passwordHash,
                createdAt = now(),
            )
            if (!addUser(user)) {
                throw ApiException(
                    HttpStatusCode.Conflict,
                    ApiErrorCodes.VERSION_CONFLICT,
                    "The email was registered in the meantime",
                )
            }
            user
        }
        ChallengePurpose.RESET -> throw challengeNotFound()
    }

    private fun AuthRecords.startSession(user: UserRecord, deviceName: String): StartedSession {
        val sessionId = UUID.randomUUID()
        val refreshToken = SecretToken.create(sessionId, random)
        addSession(
            SessionRecord(
                id = sessionId,
                userId = user.id,
                deviceName = deviceName.trim().take(AuthRules.MAX_DEVICE_NAME_LENGTH),
                refreshHash = refreshToken.hash,
                previousRefreshHash = null,
                refreshedAt = now(),
                revokedAt = null,
            ),
        )
        return StartedSession(user, tokens(user.id, refreshToken))
    }

    private fun AuthRecords.renewTokens(session: SessionRecord): TokensResponse {
        val refreshToken = SecretToken.create(session.id, random)
        updateSession(session.copy(refreshHash = refreshToken.hash))
        return tokens(session.userId, refreshToken)
    }

    private fun tokens(userId: UUID, refreshToken: SecretToken) = TokensResponse(
        accessToken = accessTokens.create(userId, now()),
        accessExpiresInSeconds = AuthRules.ACCESS_TOKEN_LIFETIME.inWholeSeconds,
        refreshToken = refreshToken.value,
    )

    private suspend fun countAttempt(email: String, kind: AttemptKind = AttemptKind.SIGN_IN) {
        val isAllowed = store.transaction {
            val saved = attempts(email, kind, now())
            val isOver = elapsedSince(saved.startedAt) >= kind.window
            val current = if (isOver) saved.copy(startedAt = now(), count = 0) else saved
            if (current.count < kind.max) {
                updateAttempts(current.copy(count = current.count + 1))
                true
            } else {
                false
            }
        }
        if (!isAllowed) {
            throw ApiException(
                HttpStatusCode.TooManyRequests,
                ApiErrorCodes.RATE_LIMITED,
                "Too many attempts for this email",
            )
        }
    }

    /** For somebody who is signed in. */
    private suspend fun requirePassword(user: UserRecord, password: String) {
        countAttempt(user.email)
        if (!passwordMatches(password, user)) throw wrongPassword()
    }

    private suspend fun passwordMatches(password: String, user: UserRecord?): Boolean {
        if (password.length > SignUpRules.MAX_PASSWORD_LENGTH) return false
        val matches = withContext(Dispatchers.Default) {
            hasher.matches(password, user?.passwordHash ?: nobodysHash)
        }
        return matches && user != null
    }

    private suspend fun hash(secret: String): String = withContext(Dispatchers.Default) { hasher.hash(secret) }

    /** The account may be gone while its access token still lives. */
    private suspend fun requireUser(id: UUID): UserRecord =
        store.transaction { findUser(id) } ?: throw sessionRevoked()

    private fun newCode(): String =
        random.nextInt(CODE_BOUND).toString().padStart(AuthRules.CODE_LENGTH, '0')

    private fun now(): Instant = clock.instant()

    private fun today(): LocalDate = LocalDate.ofInstant(now(), ZoneOffset.UTC)

    private fun elapsedSince(time: Instant): Duration = java.time.Duration.between(time, now()).toKotlinDuration()

    private fun ChallengeRecord.age(): Duration = elapsedSince(issuedAt)

    private val ChallengePurpose.attemptKind: AttemptKind
        get() = if (this == ChallengePurpose.RESET) AttemptKind.RESET else AttemptKind.SIGN_IN

    private val ChallengeRecord.isLocked: Boolean get() = failedAttempts >= AuthRules.MAX_FAILED_CODES

    private fun ChallengeRecord.toResponse() = ChallengeResponse(
        challengeId = id.toString(),
        codeLength = AuthRules.CODE_LENGTH,
        expiresInSeconds = AuthRules.CODE_LIFETIME.inWholeSeconds,
        resendInSeconds = AuthRules.RESEND_COOLDOWN.inWholeSeconds,
    )

    private fun StartedSession.toResponse() = SessionResponse(
        user = SignedInUser(user.id.toString(), user.name, user.email, user.person.country.code),
        tokens = tokens,
    )

    private suspend fun UserRecord.toProfile() = ProfileResponse(
        id = id.toString(),
        name = name,
        email = email,
        country = person.country.code,
        firstName = person.firstName,
        lastName = person.lastName,
        birthDate = person.birthDate?.toString(),
        phone = person.phone,
        editable = person.editable(identityChecks.isSent(id)),
    )

    private class StartedSession(val user: UserRecord, val tokens: TokensResponse)

    private companion object {
        const val CODE_BOUND = 1_000_000
        val logger = LoggerFactory.getLogger(AuthService::class.java)
    }
}

private operator fun Instant.minus(duration: Duration): Instant = minus(duration.toJavaDuration())

private fun wrongCredentials(status: HttpStatusCode) =
    ApiException(status, AuthApiErrorCodes.CREDENTIALS_INVALID, "Wrong email or password")

/** Not 401: the access token is fine, and the app would answer a 401 by refreshing it. */
private fun wrongPassword() = wrongCredentials(HttpStatusCode.Forbidden)

private fun wrongCode() = ApiException(HttpStatusCode.BadRequest, AuthApiErrorCodes.OTP_INVALID, "Wrong code")

private fun codeExpired() =
    ApiException(HttpStatusCode.BadRequest, AuthApiErrorCodes.OTP_EXPIRED, "The code has expired")

private fun tooManyCodes() =
    ApiException(HttpStatusCode.TooManyRequests, AuthApiErrorCodes.OTP_TOO_MANY_ATTEMPTS, "Too many wrong codes")

private fun resetExpired() = ApiException(
    HttpStatusCode.BadRequest,
    AuthApiErrorCodes.PASSWORD_RESET_EXPIRED,
    "This permission to set a password is over",
)

private fun challengeNotFound() = notFound("This challenge")

private fun sessionExpired() =
    ApiException(HttpStatusCode.Unauthorized, AuthApiErrorCodes.SESSION_EXPIRED, "The session has expired")

private fun sessionRevoked() =
    ApiException(HttpStatusCode.Unauthorized, AuthApiErrorCodes.SESSION_REVOKED, "The session is over")
