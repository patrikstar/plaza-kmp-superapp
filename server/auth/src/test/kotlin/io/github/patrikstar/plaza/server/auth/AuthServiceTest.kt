package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.ChangePasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.NewPasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.PasswordResetRequest
import io.github.patrikstar.plaza.feature.auth.contract.RefreshRequest
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignInRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.TokensResponse
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyResetCodeRequest
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApiErrorCodes
import io.github.patrikstar.plaza.feature.profile.contract.ProfileFields
import io.github.patrikstar.plaza.feature.profile.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.profile.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.DeletedProfilesListener
import io.github.patrikstar.plaza.server.common.IdentityChecks
import io.github.patrikstar.plaza.server.common.Mail
import io.github.patrikstar.plaza.server.common.SecretHasher
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.ktor.http.HttpStatusCode
import java.io.IOException
import java.security.SecureRandom
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json

class AuthServiceTest {

    private val clock = TestClock()
    private val mails = mutableListOf<Mail>()
    private var isMailServerUp = true
    private var isIdentityCheckSent = false
    private var heldMoney = emptySet<Currency>()
    private var openLoans = emptySet<Currency>()
    private val service = AuthService(
        store = InMemoryAuthStore(),
        hasher = PlainHasher,
        accessTokens = AccessTokens("a secret that is only for these tests", clock),
        mailer = { mail -> if (isMailServerUp) mails += mail else throw IOException("Mail server is down") },
        identityChecks = object : IdentityChecks {
            override suspend fun isSent(userId: UUID) = isIdentityCheckSent
            override suspend fun profileChanged(userId: UUID) = Unit
        },
        unsettled = { heldMoney },
        loans = { openLoans },
        deletedProfiles = object : DeletedProfilesListener {
            override fun onDeleting(userId: UUID, name: String): Set<UUID> = emptySet()
            override fun announce(userIds: Set<UUID>) = Unit
        },
        clock = clock,
        random = SecureRandom(),
    )

    @Test
    fun aRegisteredUserIsSignedIn() = runTest {
        val session = register(email = "  Olena@Example.com ")

        assertEquals("Olena Koval", session.user.name)
        assertEquals("olena@example.com", session.user.email)
        assertEquals("UA", session.user.country)
        val profile = service.profile(UUID.fromString(session.user.id))
        assertEquals(
            listOf("Olena Koval", "olena@example.com", "UA", "+380501234567"),
            listOf(profile.name, profile.email, profile.country, profile.phone),
        )
    }

    @Test
    fun aRegistrationWithoutTheCodeCreatesNoAccount() = runTest {
        service.signUp(signUpRequest("Olena", EMAIL, PASSWORD))

        assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) { signIn() }
    }

    @Test
    fun aTakenEmailIsToldOnlyToItsOwner() = runTest {
        register()
        mails.clear()

        val challenge = service.signUp(signUpRequest("Somebody", EMAIL, "another password"))

        assertEquals("You already have a Plaza account", mails.single().subject)
        assertFalse(mails.single().text.contains(Regex("\\d{6}")))
        assertFailsWithCode(AuthApiErrorCodes.OTP_INVALID) { verify(challenge, "000000") }
        signIn()
    }

    @Test
    fun twoRegistrationsOfOneEmailMakeOneAccount() = runTest {
        val first = service.signUp(signUpRequest("First", EMAIL, PASSWORD))
        val firstCode = lastCode()
        val second = service.signUp(signUpRequest("Second", EMAIL, PASSWORD))
        verify(second, lastCode())

        assertFailsWithCode(ApiErrorCodes.VERSION_CONFLICT) { verify(first, firstCode) }
    }

    @Test
    fun aRegistrationNamesEveryWrongField() = runTest {
        val error = assertFailsWithCode(ApiErrorCodes.VALIDATION_FAILED) {
            service.signUp(SignUpRequest(" ", "", "31.12.1990", "PL", "0501234567", "olena@", "short"))
        }

        assertEquals(
            listOf(
                FieldError("firstName", ValidationCodes.REQUIRED),
                FieldError("lastName", ValidationCodes.REQUIRED),
                FieldError("birthDate", ValidationCodes.INVALID_FORMAT),
                FieldError("country", ValidationCodes.INVALID_FORMAT),
                FieldError("phone", ValidationCodes.INVALID_FORMAT),
                FieldError("email", ValidationCodes.INVALID_FORMAT),
                FieldError("password", ValidationCodes.TOO_SHORT),
            ),
            error.fieldErrors,
        )
    }

    /** The clock says 2026-12-22. */
    @Test
    fun anAccountIsForPeopleOfEighteen() = runTest {
        val error = assertFailsWithCode(ApiErrorCodes.VALIDATION_FAILED) {
            service.signUp(signUpRequest("Olena", EMAIL, PASSWORD, birthDate = "2008-12-23"))
        }
        assertEquals(listOf(FieldError("birthDate", AuthApiErrorCodes.TOO_YOUNG)), error.fieldErrors)

        service.signUp(signUpRequest("Olena", EMAIL, PASSWORD, birthDate = "2008-12-22"))
    }

    @Test
    fun aWrongPasswordAndAnUnknownEmailLookTheSame() = runTest {
        register()

        val wrongPassword = assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) {
            service.signIn(SignInRequest(EMAIL, "wrong password"))
        }
        val unknownEmail = assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) {
            service.signIn(SignInRequest("nobody@example.com", PASSWORD))
        }

        assertEquals(wrongPassword.title, unknownEmail.title)
        assertEquals(wrongPassword.status, unknownEmail.status)
    }

    @Test
    fun anEmailCanBeTriedTenTimesInFifteenMinutes() = runTest {
        repeat(10) {
            assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) {
                service.signIn(SignInRequest(EMAIL, "guess $it"))
            }
        }
        assertFailsWithCode(ApiErrorCodes.RATE_LIMITED) { service.signIn(SignInRequest(EMAIL, PASSWORD)) }

        clock.advance(15.minutes)

        assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) { service.signIn(SignInRequest(EMAIL, PASSWORD)) }
    }

    @Test
    fun aCodeWorksOnce() = runTest {
        register()
        val challenge = service.signIn(SignInRequest(EMAIL, PASSWORD))
        verify(challenge, lastCode())

        assertFailsWithCode(ApiErrorCodes.NOT_FOUND) { verify(challenge, lastCode()) }
    }

    @Test
    fun aCodeExpiresAfterFiveMinutesAndCanBeReplaced() = runTest {
        register()
        val challenge = service.signIn(SignInRequest(EMAIL, PASSWORD))
        clock.advance(5.minutes)
        assertFailsWithCode(AuthApiErrorCodes.OTP_EXPIRED) { verify(challenge, lastCode()) }

        service.resendCode(challenge.challengeId)

        verify(challenge, lastCode())
    }

    @Test
    fun fiveWrongCodesLockTheChallenge() = runTest {
        register()
        val challenge = service.signIn(SignInRequest(EMAIL, PASSWORD))

        repeat(4) { assertFailsWithCode(AuthApiErrorCodes.OTP_INVALID) { verify(challenge, wrongCode()) } }
        assertFailsWithCode(AuthApiErrorCodes.OTP_TOO_MANY_ATTEMPTS) { verify(challenge, wrongCode()) }

        assertFailsWithCode(AuthApiErrorCodes.OTP_TOO_MANY_ATTEMPTS) { verify(challenge, lastCode()) }
        clock.advance(1.minutes)
        assertFailsWithCode(AuthApiErrorCodes.OTP_TOO_MANY_ATTEMPTS) { service.resendCode(challenge.challengeId) }
    }

    @Test
    fun aNewCodeWaitsThirtySecondsAndReplacesTheOldOne() = runTest {
        register()
        val challenge = service.signIn(SignInRequest(EMAIL, PASSWORD))
        val oldCode = lastCode()
        clock.advance(29.seconds)
        assertFailsWithCode(AuthApiErrorCodes.OTP_RESEND_TOO_SOON) { service.resendCode(challenge.challengeId) }
        clock.advance(1.seconds)

        // One time in a million the new code is the old one.
        do {
            service.resendCode(challenge.challengeId)
            clock.advance(30.seconds)
        } while (lastCode() == oldCode)

        assertFailsWithCode(AuthApiErrorCodes.OTP_INVALID) { verify(challenge, oldCode) }
        verify(challenge, lastCode())
    }

    @Test
    fun anUnknownChallengeIsNotFound() = runTest {
        assertFailsWithCode(ApiErrorCodes.NOT_FOUND) {
            service.verifyCode(UUID.randomUUID().toString(), VerifyCodeRequest("123456", DEVICE))
        }
        assertFailsWithCode(ApiErrorCodes.NOT_FOUND) { service.resendCode("not an id") }
    }

    @Test
    fun aMailServerThatIsDownIsReported() = runTest {
        isMailServerUp = false

        assertFailsWithCode(ApiErrorCodes.SERVER_UNAVAILABLE) {
            service.signUp(signUpRequest("Olena", EMAIL, PASSWORD))
        }
    }

    @Test
    fun refreshingReplacesTheToken() = runTest {
        val first = register().tokens

        val second = refresh(first)
        val third = refresh(second)

        assertNotEquals(first.refreshToken, second.refreshToken)
        assertNotEquals(second.refreshToken, third.refreshToken)
    }

    @Test
    fun aLostAnswerCanBeAskedForAgain() = runTest {
        val first = register().tokens
        refresh(first)
        clock.advance(29.seconds)

        refresh(refresh(first))
    }

    @Test
    fun anOldTokenUsedLaterEndsTheSessionForEverybody() = runTest {
        val stolen = register().tokens
        val current = refresh(stolen)
        clock.advance(30.seconds)

        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { refresh(stolen) }
        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { refresh(current) }
    }

    @Test
    fun aSessionEndsThirtyDaysAfterItsLastRefresh() = runTest {
        var tokens = register().tokens
        repeat(3) {
            clock.advance(29.days)
            tokens = refresh(tokens)
        }
        clock.advance(30.days)

        assertFailsWithCode(AuthApiErrorCodes.SESSION_EXPIRED) { refresh(tokens) }
    }

    @Test
    fun aBrokenRefreshTokenIsRefused() = runTest {
        listOf("", "token", "${UUID.randomUUID()}").forEach { value ->
            assertFailsWithCode(AuthApiErrorCodes.TOKEN_INVALID) { service.refresh(RefreshRequest(value)) }
        }
    }

    @Test
    fun devicesHaveSeparateSessions() = runTest {
        val phone = register().tokens
        val tablet = signIn().tokens
        refresh(phone)
        clock.advance(1.minutes)
        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { refresh(phone) }

        refresh(tablet)
    }

    @Test
    fun aDeletedAccountIsGoneWithItsSessions() = runTest {
        val session = register()
        val userId = UUID.fromString(session.user.id)

        service.deleteAccount(userId, DeleteProfileRequest(PASSWORD))

        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { service.profile(userId) }
        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { refresh(session.tokens) }
        assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) { signIn() }
        register()
    }

    @Test
    fun anAccountStaysWhileMoneyIsHeldForIt() = runTest {
        val userId = UUID.fromString(register().user.id)
        heldMoney = setOf(Currency.UAH)

        assertFailsWithCode(ProfileApiErrorCodes.MONEY_HELD) {
            service.deleteAccount(userId, DeleteProfileRequest(PASSWORD))
        }
        service.profile(userId)

        heldMoney = emptySet()
        service.deleteAccount(userId, DeleteProfileRequest(PASSWORD))
    }

    @Test
    fun anAccountStaysWhileALoanIsNotPaidBack() = runTest {
        val userId = UUID.fromString(register().user.id)
        openLoans = setOf(Currency.UAH)

        assertFailsWithCode(ProfileApiErrorCodes.LOAN_OPEN) {
            service.deleteAccount(userId, DeleteProfileRequest(PASSWORD))
        }
        service.profile(userId)
    }

    @Test
    fun deletingAnAccountNeedsItsPassword() = runTest {
        val session = register()
        val userId = UUID.fromString(session.user.id)
        val before = service.profile(userId)

        assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) {
            service.deleteAccount(userId, DeleteProfileRequest("wrong password"))
        }

        assertSameProfile(before, service.profile(userId))
    }

    @Test
    fun aForgottenPasswordIsReplacedAndSignsIn() = runTest {
        val user = register().user

        val session = completeReset(permission())

        assertEquals(user.id, session.user.id)
        refresh(session.tokens)
        assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) { signIn() }
        service.signIn(SignInRequest(EMAIL, NEW_PASSWORD))
    }

    @Test
    fun aNewPasswordEndsEverythingStartedWithTheOldOne() = runTest {
        val phone = register().tokens
        val tablet = signIn().tokens
        val halfSignedIn = service.signIn(SignInRequest(EMAIL, PASSWORD))
        val signInCode = lastCode()

        completeReset(permission())

        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { refresh(phone) }
        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { refresh(tablet) }
        assertFailsWithCode(ApiErrorCodes.NOT_FOUND) { verify(halfSignedIn, signInCode) }
    }

    @Test
    fun anUnknownEmailIsToldOnlyToItsOwner() = runTest {
        val challenge = requestReset()

        assertEquals("There is no Plaza account with this email", mails.single().subject)
        assertFalse(mails.single().text.contains(Regex("\\d{6}")))
        assertFailsWithCode(AuthApiErrorCodes.OTP_INVALID) { verifyReset(challenge, "000000") }
        clock.advance(30.seconds)
        service.resendCode(challenge.challengeId)
        assertEquals("There is no Plaza account with this email", mails.last().subject)
    }

    @Test
    fun aCodeOpensOnlyWhatItsEmailSaid() = runTest {
        register()
        val reset = requestReset()
        val resetCode = lastCode()
        assertFailsWithCode(ApiErrorCodes.NOT_FOUND) { verify(reset, resetCode) }

        val signIn = service.signIn(SignInRequest(EMAIL, PASSWORD))
        assertFailsWithCode(ApiErrorCodes.NOT_FOUND) { verifyReset(signIn, lastCode()) }

        verifyReset(reset, resetCode)
    }

    @Test
    fun fiveWrongCodesLockAReset() = runTest {
        register()
        val challenge = requestReset()

        repeat(4) { assertFailsWithCode(AuthApiErrorCodes.OTP_INVALID) { verifyReset(challenge, wrongCode()) } }
        assertFailsWithCode(AuthApiErrorCodes.OTP_TOO_MANY_ATTEMPTS) { verifyReset(challenge, wrongCode()) }

        assertFailsWithCode(AuthApiErrorCodes.OTP_TOO_MANY_ATTEMPTS) { verifyReset(challenge, lastCode()) }
    }

    @Test
    fun aResetPermissionWorksOnceAndForTenMinutes() = runTest {
        register()
        val used = permission()
        completeReset(used)
        assertFailsWithCode(AuthApiErrorCodes.PASSWORD_RESET_EXPIRED) { completeReset(used) }

        val late = permission()
        clock.advance(10.minutes)
        assertFailsWithCode(AuthApiErrorCodes.PASSWORD_RESET_EXPIRED) { completeReset(late) }

        listOf("", "token", late.substringBefore('.') + ".guess").forEach { token ->
            assertFailsWithCode(AuthApiErrorCodes.PASSWORD_RESET_EXPIRED) { completeReset(token) }
        }
    }

    @Test
    fun aNewPasswordUsesUpEveryOtherPermission() = runTest {
        register()
        val first = permission()
        val second = permission()

        completeReset(second)

        assertFailsWithCode(AuthApiErrorCodes.PASSWORD_RESET_EXPIRED) { completeReset(first) }
    }

    @Test
    fun aPasswordThatIsTooShortDoesNotUseUpThePermission() = runTest {
        register()
        val permission = permission()

        val error = assertFailsWithCode(ApiErrorCodes.VALIDATION_FAILED) { completeReset(permission, "short") }

        assertEquals(listOf(FieldError("newPassword", ValidationCodes.TOO_SHORT)), error.fieldErrors)
        completeReset(permission)
    }

    @Test
    fun tooManyWrongPasswordsLeaveTheResetOpenAndItClearsThem() = runTest {
        register()
        repeat(9) {
            assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) { service.signIn(SignInRequest(EMAIL, "guess")) }
        }
        assertFailsWithCode(ApiErrorCodes.RATE_LIMITED) { service.signIn(SignInRequest(EMAIL, PASSWORD)) }

        completeReset(permission())

        service.signIn(SignInRequest(EMAIL, NEW_PASSWORD))
    }

    @Test
    fun anEmailCanAskForFiveResetCodesAnHour() = runTest {
        register()
        val challenge = requestReset()
        clock.advance(30.seconds)
        service.resendCode(challenge.challengeId)
        repeat(3) { requestReset() }

        assertFailsWithCode(ApiErrorCodes.RATE_LIMITED) { requestReset() }
        clock.advance(30.seconds)
        assertFailsWithCode(ApiErrorCodes.RATE_LIMITED) { service.resendCode(challenge.challengeId) }
        signIn()

        clock.advance(1.hours)
        requestReset()
    }

    @Test
    fun aResetNeedsAnEmailAddress() = runTest {
        val error = assertFailsWithCode(ApiErrorCodes.VALIDATION_FAILED) {
            service.requestPasswordReset(PasswordResetRequest("olena@"))
        }

        assertEquals(listOf(FieldError("email", ValidationCodes.INVALID_FORMAT)), error.fieldErrors)
    }

    @Test
    fun aChangedPasswordKeepsOnlyTheSessionThatAsked() = runTest {
        val phone = register()
        val tablet = signIn().tokens
        val halfSignedIn = service.signIn(SignInRequest(EMAIL, PASSWORD))
        val signInCode = lastCode()
        val permission = permission()

        changePassword(phone)

        assertEquals("Your Plaza password was changed", mails.last().subject)
        refresh(phone.tokens)
        assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) { refresh(tablet) }
        assertFailsWithCode(ApiErrorCodes.NOT_FOUND) { verify(halfSignedIn, signInCode) }
        assertFailsWithCode(AuthApiErrorCodes.PASSWORD_RESET_EXPIRED) { completeReset(permission) }
        assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) { signIn() }
        service.signIn(SignInRequest(EMAIL, NEW_PASSWORD))
    }

    @Test
    fun aPasswordIsNotChangedWithoutTheCurrentOne() = runTest {
        val session = register()
        mails.clear()

        val error = assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) {
            changePassword(session, current = "guess")
        }
        // A 401 would make the app refresh its token.
        assertEquals(HttpStatusCode.Forbidden, error.status)
        val tooShort = assertFailsWithCode(ApiErrorCodes.VALIDATION_FAILED) { changePassword(session, new = "short") }
        assertEquals(listOf(FieldError("newPassword", ValidationCodes.TOO_SHORT)), tooShort.fieldErrors)

        assertEquals(emptyList(), mails)
        signIn()
    }

    @Test
    fun guessingTheCurrentPasswordIsLimited() = runTest {
        val session = register()
        repeat(9) {
            assertFailsWithCode(AuthApiErrorCodes.CREDENTIALS_INVALID) { changePassword(session, current = "guess") }
        }

        assertFailsWithCode(ApiErrorCodes.RATE_LIMITED) { changePassword(session) }
    }

    @Test
    fun onlyALiveSessionOfTheSamePersonChangesThePassword() = runTest {
        val session = register()
        val stranger = register("marko@example.com")
        val userId = UUID.fromString(session.user.id)

        listOf(stranger.tokens.refreshToken, session.tokens.refreshToken + "x", "").forEach { token ->
            assertFailsWithCode(AuthApiErrorCodes.SESSION_REVOKED) {
                service.changePassword(userId, ChangePasswordRequest(PASSWORD, NEW_PASSWORD, token))
            }
        }

        // The answer to a refresh is still on the way.
        refresh(session.tokens)
        changePassword(session)
    }

    @Test
    fun aPasswordIsChangedEvenWhenItsEmailCannotBeSent() = runTest {
        val session = register()
        isMailServerUp = false

        changePassword(session)

        isMailServerUp = true
        service.signIn(SignInRequest(EMAIL, NEW_PASSWORD))
    }

    @Test
    fun aProfileChangesOnlyWhereItIsAsked() = runTest {
        val userId = UUID.fromString(register().user.id)

        val moved = service.updateProfile(userId, UpdateProfileRequest(country = "DE", phone = "+4915123456789"))
        assertEquals(listOf("DE", "+4915123456789", "Olena Koval"), listOf(moved.country, moved.phone, moved.name))
        assertEquals(ProfileFields.ALL, moved.editable)

        val renamed = service.updateProfile(userId, UpdateProfileRequest(lastName = " Bondar "))
        assertEquals("Olena Bondar" to "1990-12-31", renamed.name to renamed.birthDate)
        assertSameProfile(renamed, service.profile(userId))
    }

    @Test
    fun aWrongFieldChangesNothing() = runTest {
        val userId = UUID.fromString(register().user.id)
        val before = service.profile(userId)

        val error = assertFailsWithCode(ApiErrorCodes.VALIDATION_FAILED) {
            val request = UpdateProfileRequest("Olha", " ", "2008-12-23", "PL", "+38050123456")
            service.updateProfile(userId, request)
        }

        assertEquals(
            listOf(
                FieldError("lastName", ValidationCodes.REQUIRED),
                FieldError("birthDate", AuthApiErrorCodes.TOO_YOUNG),
                FieldError("country", ValidationCodes.INVALID_FORMAT),
                FieldError("phone", ValidationCodes.INVALID_FORMAT),
            ),
            error.fieldErrors,
        )
        assertSameProfile(before, service.profile(userId))
    }

    @Test
    fun whatTheBankWasToldStays() = runTest {
        val userId = UUID.fromString(register().user.id)
        isIdentityCheckSent = true
        assertEquals(listOf(ProfileFields.PHONE), service.profile(userId).editable)

        val error = assertFailsWithCode(ApiErrorCodes.VALIDATION_FAILED) {
            service.updateProfile(userId, UpdateProfileRequest(country = "DE", phone = "+380671234567"))
        }
        assertEquals(listOf(FieldError("country", ProfileApiErrorCodes.FIELD_LOCKED)), error.fieldErrors)
        assertEquals("+380501234567", service.profile(userId).phone)

        // The same value isn't a change.
        val changed = service.updateProfile(userId, UpdateProfileRequest(country = "UA", phone = "+380671234567"))
        assertEquals("+380671234567", changed.phone)
    }

    /** Accounts from before sign-up asked for it (ADR-040). */
    @Test
    fun whatWasNeverSaidCanStillBeAdded() {
        val old = PersonalData(null, null, null, Country.UA, null)

        assertEquals(ProfileFields.ALL - ProfileFields.COUNTRY, old.editable(isIdentityCheckSent = true))
        assertEquals(null, old.fullName)
    }

    private fun assertSameProfile(expected: ProfileResponse, actual: ProfileResponse) =
        assertEquals(Json.encodeToString(expected), Json.encodeToString(actual))

    private suspend fun requestReset(): ChallengeResponse = service.requestPasswordReset(PasswordResetRequest(EMAIL))

    private suspend fun verifyReset(challenge: ChallengeResponse, code: String): String =
        service.verifyResetCode(challenge.challengeId, VerifyResetCodeRequest(code)).resetToken

    private suspend fun permission(): String = verifyReset(requestReset(), lastCode())

    private suspend fun completeReset(resetToken: String, password: String = NEW_PASSWORD): SessionResponse =
        service.completePasswordReset(NewPasswordRequest(resetToken, password, DEVICE))

    private suspend fun changePassword(
        session: SessionResponse,
        current: String = PASSWORD,
        new: String = NEW_PASSWORD,
    ) =
        service.changePassword(
            UUID.fromString(session.user.id),
            ChangePasswordRequest(current, new, session.tokens.refreshToken),
        )

    private fun signUpRequest(firstName: String, email: String, password: String, birthDate: String = "1990-12-31") =
        SignUpRequest(firstName, "Koval", birthDate, "UA", "+380501234567", email, password)

    private suspend fun register(email: String = EMAIL): SessionResponse =
        verify(service.signUp(signUpRequest("Olena", email, PASSWORD)), lastCode())

    private suspend fun signIn(): SessionResponse = verify(service.signIn(SignInRequest(EMAIL, PASSWORD)), lastCode())

    private suspend fun verify(challenge: ChallengeResponse, code: String): SessionResponse =
        service.verifyCode(challenge.challengeId, VerifyCodeRequest(code, DEVICE))

    private suspend fun refresh(tokens: TokensResponse): TokensResponse =
        service.refresh(RefreshRequest(tokens.refreshToken))

    private fun lastCode(): String = mails.last().subject.substringBefore(' ')

    private fun wrongCode(): String = if (lastCode() == "000000") "000001" else "000000"

    private suspend fun assertFailsWithCode(code: String, block: suspend () -> Unit): ApiException =
        assertFailsWith<ApiException> { block() }.also { assertEquals(code, it.code) }

    private companion object {
        const val EMAIL = "olena@example.com"
        const val PASSWORD = "correct horse"
        const val NEW_PASSWORD = "battery staple"
        const val DEVICE = "Pixel"
    }
}

private object PlainHasher : SecretHasher {
    override fun hash(secret: String): String = "hash of $secret"
    override fun matches(secret: String, hash: String): Boolean = hash(secret) == hash
}

private class TestClock : Clock() {
    private var now = Instant.parse("2026-12-22T10:00:00Z")

    fun advance(duration: Duration) {
        now += duration.toJavaDuration()
    }

    override fun instant(): Instant = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this
}
