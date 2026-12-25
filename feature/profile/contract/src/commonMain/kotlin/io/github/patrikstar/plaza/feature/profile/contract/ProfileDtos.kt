package io.github.patrikstar.plaza.feature.profile.contract

import kotlinx.serialization.Serializable

// Plain classes, not data classes: a generated toString() would put the password or personal data into a log.

/**
 * What an account from before sign-up asked for it doesn't have is `null`.
 *
 * @property name what others see.
 * @property country of residence: ISO 3166-1 alpha-2, one of the kernel's `Country`.
 * @property birthDate ISO 8601, `1990-12-31`.
 * @property phone international, `+` and digits only: `+380501234567`.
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
public class DeleteProfileRequest(public val password: String)
