package io.github.patrikstar.plaza.feature.loans.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * What the bank lends in one currency.
 *
 * @property rateBasisPoints a year, in hundredths of a percent.
 */
public data class LoanTerms(val rateBasisPoints: Int, val min: Money, val max: Money) {
    val currency: Currency get() = min.currency
}

/** What the server accepts, too (ADR-055). */
public object LoanRules {
    public val MONTHS: List<Int> = listOf(6, 12, 24, 36)
    public const val MAX_INCOME_MINOR: Long = 1_000_000_000
}

public enum class LoanEmployment { Employed, SelfEmployed, Retired, Student, NotWorking }

/**
 * What the user fills in. A plain class: an income must not get into a log through `toString()`.
 *
 * @property income a month, in the currency of [amount].
 */
public class LoanDraft(
    public val amount: Money,
    public val months: Int,
    public val income: Money,
    public val employment: LoanEmployment,
)
