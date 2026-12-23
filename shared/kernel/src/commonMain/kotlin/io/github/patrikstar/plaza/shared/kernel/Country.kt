package io.github.patrikstar.plaza.shared.kernel

/**
 * A country people can live in and have an account: Ukraine and the euro area, whose money the bank has (ADR-044). The
 * names are ISO 3166-1 alpha-2 codes.
 *
 * @property currency what the app offers first; the person may choose another one.
 * @property dialCode without the plus.
 */
public enum class Country(
    public val currency: Currency,
    public val dialCode: String,
    /** How many digits a number has after the [dialCode]. */
    internal val nationalDigits: IntRange,
    /** How people group a mobile number after the [dialCode]. */
    internal val phoneGroups: List<Int>,
) {
    AT(Currency.EUR, "43", 6..13, listOf(3, 3, 4)),
    BE(Currency.EUR, "32", 8..9, listOf(3, 2, 2, 2)),
    BG(Currency.EUR, "359", 7..9, listOf(2, 3, 4)),
    CY(Currency.EUR, "357", 8..8, listOf(2, 6)),
    DE(Currency.EUR, "49", 6..11, listOf(3, 4, 4)),
    EE(Currency.EUR, "372", 7..8, listOf(4, 4)),
    ES(Currency.EUR, "34", 9..9, listOf(3, 2, 2, 2)),
    FI(Currency.EUR, "358", 5..12, listOf(2, 3, 4)),
    FR(Currency.EUR, "33", 9..9, listOf(1, 2, 2, 2, 2)),
    GR(Currency.EUR, "30", 10..10, listOf(3, 3, 4)),
    HR(Currency.EUR, "385", 8..9, listOf(2, 3, 4)),
    IE(Currency.EUR, "353", 7..9, listOf(2, 3, 4)),
    IT(Currency.EUR, "39", 6..11, listOf(3, 3, 4)),
    LT(Currency.EUR, "370", 8..8, listOf(3, 5)),
    LU(Currency.EUR, "352", 5..11, listOf(3, 3, 3)),
    LV(Currency.EUR, "371", 8..8, listOf(2, 3, 3)),
    MT(Currency.EUR, "356", 8..8, listOf(4, 4)),
    NL(Currency.EUR, "31", 9..9, listOf(1, 4, 4)),
    PT(Currency.EUR, "351", 9..9, listOf(3, 3, 3)),
    SI(Currency.EUR, "386", 8..8, listOf(2, 3, 3)),
    SK(Currency.EUR, "421", 9..9, listOf(3, 3, 3)),
    UA(Currency.UAH, "380", 9..9, listOf(2, 3, 2, 2)),
    ;

    public val code: String get() = name

    public companion object {
        /** `null` for a country Plaza doesn't serve. */
        public fun of(code: String): Country? = entries.firstOrNull { it.code == code }
    }
}
