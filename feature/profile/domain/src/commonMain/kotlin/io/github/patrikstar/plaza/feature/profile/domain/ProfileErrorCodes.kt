package io.github.patrikstar.plaza.feature.profile.domain

/** The profile's ADR-009 codes that a screen has a text for: the same values as in `feature/profile/contract`. */
public object ProfileErrorCodes {
    /** At the deletion. */
    public const val PASSWORD_WRONG: String = "auth.credentials.invalid"

    /** At the deletion: a purchase or a sale isn't over (ADR-050). */
    public const val MONEY_HELD: String = "auth.profile.money_held"

    /** At the deletion: a loan isn't paid back (ADR-055). */
    public const val LOAN_OPEN: String = "auth.profile.loan_open"
}
