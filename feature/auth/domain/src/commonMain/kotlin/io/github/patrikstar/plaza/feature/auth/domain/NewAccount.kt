package io.github.patrikstar.plaza.feature.auth.domain

import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.datetime.LocalDate

/**
 * What a person says about themselves when they sign up. A plain class: neither the password nor personal data must get
 * into a log through `toString()`.
 *
 * @property country where they live.
 * @property phone international, `+` and digits only: `+380501234567`.
 */
public class NewAccount(
    public val firstName: String,
    public val lastName: String,
    public val birthDate: LocalDate,
    public val country: Country,
    public val phone: String,
    public val email: String,
    public val password: String,
)
