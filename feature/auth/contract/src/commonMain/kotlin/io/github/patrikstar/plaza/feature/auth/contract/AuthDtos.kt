package io.github.patrikstar.plaza.feature.auth.contract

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

/**
 * The formats are those of [SignUpRequest]. What an account from before sign-up asked for it doesn't have is `null`.
 *
 * @property name what others see.
 * @property editable which of [ProfileFields] can be changed now. Once the identity check is sent, only the phone number
 *   and what is still missing (ADR-044).
 */
@Serializable
public class ProfileResponse(
    public val id: String,
    public val name: String,
    public val email: String,
    public val country: String,
    public val firstName: String? = null,
    public val lastName: String? = null,
    public val birthDate: String? = null,
    public val phone: String? = null,
    public val editable: List<String> = emptyList(),
)

/** Values of [ProfileResponse.editable], and the names of the fields in field errors. */
public object ProfileFields {
    public const val FIRST_NAME: String = "firstName"
    public const val LAST_NAME: String = "lastName"
    public const val BIRTH_DATE: String = "birthDate"
    public const val COUNTRY: String = "country"
    public const val PHONE: String = "phone"
    public val ALL: List<String> = listOf(FIRST_NAME, LAST_NAME, BIRTH_DATE, COUNTRY, PHONE)
}

/** `null`: stays as it is. A value that is already there is never refused. */
@Serializable
public class UpdateProfileRequest(
    public val firstName: String? = null,
    public val lastName: String? = null,
    public val birthDate: String? = null,
    public val country: String? = null,
    public val phone: String? = null,
)

@Serializable
public class DeleteAccountRequest(public val password: String)
