package io.github.patrikstar.plaza.feature.auth.contract

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Bodies with a password, a code, a token or personal data are plain classes, not data classes: a generated toString()
// would put the secret into any log line that mentions the object.

/**
 * @property birthDate ISO 8601, `1990-12-31`.
 * @property phone international, `+` and digits only: `+380501234567`.
 * @property country of residence: ISO 3166-1 alpha-2, one of the kernel's `Country`.
 */
@Serializable
public class SignUpRequest(
    public val firstName: String,
    public val lastName: String,
    public val birthDate: String,
    public val country: String,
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

/** @property refreshToken of the session that asks: the only one that goes on. */
@Serializable
public class ChangePasswordRequest(
    public val currentPassword: String,
    public val newPassword: String,
    public val refreshToken: String,
)

/** @property user travels as `profile`: that is what the apps out there read. */
@Serializable
public class SessionResponse(@SerialName("profile") public val user: SignedInUser, public val tokens: TokensResponse)

/**
 * What the app keeps to work offline; the rest of the profile has its own API (ADR-048).
 *
 * @property name what others see.
 * @property country as in [SignUpRequest].
 */
@Serializable
public class SignedInUser(
    public val id: String,
    public val name: String,
    public val email: String,
    public val country: String,
)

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
