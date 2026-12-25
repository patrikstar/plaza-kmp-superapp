package io.github.patrikstar.plaza.feature.profile.domain

import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.datetime.LocalDate

/**
 * What the signed-in person said about themselves (ADR-044). What an older account was never asked for is `null`.
 *
 * @property name what others see.
 * @property phone international, `+` and digits only.
 * @property editable what can be changed now: once the identity check is sent, only the phone number and what is missing.
 */
public data class Profile(
    val name: String,
    val email: String,
    val firstName: String?,
    val lastName: String?,
    val birthDate: LocalDate?,
    val country: Country?,
    val phone: String?,
    val editable: Set<ProfileField>,
) {
    /** Personal data must not get into a log. */
    override fun toString(): String = "Profile"
}

public enum class ProfileField { FirstName, LastName, BirthDate, Country, Phone }

/** Only what is not `null` changes. A plain class: it must not be logged. */
public class ProfileChange(
    public val firstName: String? = null,
    public val lastName: String? = null,
    public val birthDate: LocalDate? = null,
    public val country: Country? = null,
    public val phone: String? = null,
)
