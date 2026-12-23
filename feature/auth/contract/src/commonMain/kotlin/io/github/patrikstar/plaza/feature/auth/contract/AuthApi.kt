package io.github.patrikstar.plaza.feature.auth.contract

import io.ktor.resources.Resource

/**
 * Registration and sign-in (ADR-021, ADR-033). Both send a code by email and answer with a [ChallengeResponse]; the
 * code from the email turns it into a [SessionResponse]. There is no sign-out: the app forgets its tokens, and the
 * session expires on the server.
 */
@Resource("/v1/auth")
public class AuthApi {
    /** `POST` [SignUpRequest] → [ChallengeResponse]. The same answer whether or not the email is taken. */
    @Resource("sign-up")
    public class SignUp(public val parent: AuthApi = AuthApi())

    /** `POST` [SignInRequest] → [ChallengeResponse]. */
    @Resource("sign-in")
    public class SignIn(public val parent: AuthApi = AuthApi())

    /** `POST` [RefreshRequest] → [TokensResponse]. The old refresh token stops working. */
    @Resource("refresh")
    public class Refresh(public val parent: AuthApi = AuthApi())

    /**
     * `POST` [PasswordResetRequest] → [ChallengeResponse]. The same answer whether or not the email has an account
     * (ADR-043). [Challenge.Resend] sends its code again, [Verify] takes it instead of [Challenge.Verify].
     */
    @Resource("password-reset")
    public class PasswordReset(public val parent: AuthApi = AuthApi()) {
        /** `POST` [VerifyResetCodeRequest] → [ResetPermissionResponse]. */
        @Resource("{id}/verify")
        public class Verify(public val id: String, public val parent: PasswordReset = PasswordReset())

        /** `POST` [NewPasswordRequest] → [SessionResponse]. Every other session of the account ends. */
        @Resource("complete")
        public class Complete(public val parent: PasswordReset = PasswordReset())
    }

    @Resource("challenges/{id}")
    public class Challenge(public val id: String, public val parent: AuthApi = AuthApi()) {
        /** `POST` [VerifyCodeRequest] → [SessionResponse]. */
        @Resource("verify")
        public class Verify(public val parent: Challenge)

        /** `POST` without a body → [ChallengeResponse]. A new code replaces the old one. */
        @Resource("resend")
        public class Resend(public val parent: Challenge)
    }
}

/**
 * The signed-in user; needs an access token. `GET` → [ProfileResponse].
 *
 * `PATCH` [UpdateProfileRequest] → [ProfileResponse]: changes the fields it names (ADR-044). All or none: a wrong field,
 * or one that isn't in [ProfileResponse.editable], is a field error.
 */
@Resource("/v1/profile")
public class ProfileApi {
    /** `POST` [DeleteAccountRequest] → 204. A `POST`, because a `DELETE` can't be relied on to carry a body. */
    @Resource("delete")
    public class Delete(public val parent: ProfileApi = ProfileApi())
}
