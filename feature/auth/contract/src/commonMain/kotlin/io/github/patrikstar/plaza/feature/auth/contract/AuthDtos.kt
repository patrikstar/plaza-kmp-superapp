package io.github.patrikstar.plaza.feature.auth.contract

import kotlinx.serialization.Serializable

// Bodies with a password, a code, a token or personal data are plain classes, not data classes: a generated toString()
// would put the secret into any log line that mentions the object.

/**
 * @property birthDate ISO 8601, `1990-12-31`.
 * @property phone international, `+` and digits only: `+380501234567`.
 */
@Serializable
public class SignUpRequest(
    public val firstName: String,
    public val lastName: String,
    public val birthDate: String,
    public val phone: String,
    public val email: String,
    public val password: String,
)

@Serializable
public class SignInRequest(public val email: String, public val password: String)

/**
 * A code was sent by email.
 *
 * @property resendInSeconds how long a new code can't be requested yet.
 */
@Serializable
public data class ChallengeResponse(
    val challengeId: String,
    val codeLength: Int,
    val expiresInSeconds: Long,
    val resendInSeconds: Long,
)

/** @property deviceName tells the user's sessions apart, e.g. `Pixel 10`. */
@Serializable
public class VerifyCodeRequest(public val code: String, public val deviceName: String)

@Serializable
public class PasswordResetRequest(public val email: String)

@Serializable
public class VerifyResetCodeRequest(public val code: String)

/** @property resetToken good for one [AuthApi.PasswordReset.Complete]. */
@Serializable
public class ResetPermissionResponse(public val resetToken: String, public val expiresInSeconds: Long)

/** @property deviceName as in [VerifyCodeRequest]: the new password signs the device in. */
@Serializable
public class NewPasswordRequest(
    public val resetToken: String,
    public val newPassword: String,
    public val deviceName: String,
)

@Serializable
public class SessionResponse(public val profile: ProfileResponse, public val tokens: TokensResponse)

/**
 * @property accessToken goes into the `Authorization: Bearer` header of every request.
 * @property refreshToken good for one [AuthApi.Refresh], which returns the next pair.
 */
@Serializable
public class TokensResponse(
    public val accessToken: String,
    public val accessExpiresInSeconds: Long,
    public val refreshToken: String,
)

@Serializable
public class RefreshRequest(public val refreshToken: String)

@Serializable
public data class ProfileResponse(val id: String, val name: String, val email: String)

@Serializable
public class DeleteAccountRequest(public val password: String)
