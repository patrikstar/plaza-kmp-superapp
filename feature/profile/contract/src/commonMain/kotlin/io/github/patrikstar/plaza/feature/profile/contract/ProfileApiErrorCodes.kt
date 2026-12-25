package io.github.patrikstar.plaza.feature.profile.contract

/** Error codes of [ProfileApi] (the ADR-009 catalog). They are older than this feature, so they still say `auth`. */
public object ProfileApiErrorCodes {
    /** A field code: it isn't in [ProfileResponse.editable]. */
    public const val FIELD_LOCKED: String = "auth.profile.field_locked"

    /** A field code: the person is younger than the kernel's `PersonRules.MIN_AGE_YEARS`. */
    public const val TOO_YOUNG: String = "auth.sign_up.too_young"

    /** 409 at the deletion: money is held from the person or for them, until a purchase is over (ADR-050). */
    public const val MONEY_HELD: String = "auth.profile.money_held"

    /** 403 at the deletion. */
    public const val PASSWORD_WRONG: String = "auth.credentials.invalid"
}
