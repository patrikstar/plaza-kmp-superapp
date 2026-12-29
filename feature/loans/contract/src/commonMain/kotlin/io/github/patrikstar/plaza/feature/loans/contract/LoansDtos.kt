package io.github.patrikstar.plaza.feature.loans.contract

import kotlinx.serialization.Serializable

/**
 * @property loans all of mine, repaid ones too, the oldest first.
 * @property applications the last one in each currency, whatever became of it.
 */
@Serializable
public data class LoansResponse(val loans: List<LoanResponse>, val applications: List<LoanApplicationResponse>)

/**
 * Every day is ISO 8601 and the bank's, in Kyiv.
 *
 * @property id also the id of its application.
 * @property amountMinor what was lent.
 * @property rateBasisPoints a year, in hundredths of a percent.
 * @property status one of [LoanStatuses].
 * @property owedMinor what is left of the loan, with the interest of the months that are over.
 * @property payoffMinor what [LoansApi.Repaid] takes today: [owedMinor] and the interest since the last payment day.
 * @property payments the whole schedule; once the loan is repaid, only the payments that were made.
 */
@Serializable
public data class LoanResponse(
    val id: String,
    val currency: String,
    val amountMinor: Long,
    val months: Int,
    val rateBasisPoints: Int,
    val startedOn: String,
    val status: String,
    val owedMinor: Long,
    val payoffMinor: Long,
    val payments: List<LoanPaymentResponse>,
    val repaidOn: String? = null,
)

/** Values of [LoanResponse.status]. */
public object LoanStatuses {
    public const val ACTIVE: String = "active"

    /** The day of a payment is over, and it isn't made. */
    public const val OVERDUE: String = "overdue"
    public const val REPAID: String = "repaid"
}

/**
 * @property number from 1.
 * @property status one of [LoanPaymentStatuses].
 */
@Serializable
public data class LoanPaymentResponse(
    val number: Int,
    val dueOn: String,
    val amountMinor: Long,
    val status: String,
    val paidOn: String? = null,
)

/** Values of [LoanPaymentResponse.status]. */
public object LoanPaymentStatuses {
    public const val PLANNED: String = "planned"

    /** Today is the day, and the money isn't there yet. */
    public const val DUE: String = "due"
    public const val OVERDUE: String = "overdue"
    public const val PAID: String = "paid"
}

/**
 * @property amountMinor what was asked for.
 * @property status one of [LoanApplicationStatuses].
 * @property rejection one of [LoanRejections], when it is rejected.
 * @property offerMinor the smaller amount the bank would lend, while it is offered.
 * @property offerEndsAt in epoch milliseconds.
 */
@Serializable
public data class LoanApplicationResponse(
    val id: String,
    val currency: String,
    val amountMinor: Long,
    val months: Int,
    val rateBasisPoints: Int,
    val status: String,
    val sentAt: Long,
    val rejection: String? = null,
    val offerMinor: Long? = null,
    val offerEndsAt: Long? = null,
)

/** Values of [LoanApplicationResponse.status]. */
public object LoanApplicationStatuses {
    public const val PENDING: String = "pending"

    /** The money is on the account; there is a loan with the same id. */
    public const val APPROVED: String = "approved"
    public const val OFFERED: String = "offered"
    public const val REJECTED: String = "rejected"

    /** I said no to the offer. */
    public const val DECLINED: String = "declined"

    /** The offer is over: nobody answered, or another loan has changed what I can afford. */
    public const val EXPIRED: String = "expired"
}

/** Values of [LoanApplicationResponse.rejection]. */
public object LoanRejections {
    /** A payment of another loan is overdue. */
    public const val OVERDUE_LOAN: String = "overdue_loan"

    /** [LoanEmployments.NOT_WORKING]. */
    public const val NOT_WORKING: String = "not_working"

    /** Even the smallest loan would take more of it than [LoansRules.MAX_SHARE_OF_INCOME]. */
    public const val INCOME_TOO_LOW: String = "income_too_low"

    /** The account in this currency was closed in the meantime. */
    public const val ACCOUNT_CLOSED: String = "account_closed"
}

/**
 * A plain class: an income must not get into a log through `toString()`. The server forgets it and [employment] with the answer.
 *
 * @property months one of [LoansRules.MONTHS].
 * @property incomeMinor a month, in [currency].
 * @property employment one of [LoanEmployments].
 */
@Serializable
public class LoanApplicationRequest(
    public val currency: String,
    public val amountMinor: Long,
    public val months: Int,
    public val incomeMinor: Long,
    public val employment: String,
)

/** Values of [LoanApplicationRequest.employment]. */
public object LoanEmployments {
    public const val EMPLOYED: String = "employed"
    public const val SELF_EMPLOYED: String = "self_employed"
    public const val RETIRED: String = "retired"
    public const val STUDENT: String = "student"
    public const val NOT_WORKING: String = "not_working"

    public val ALL: List<String> = listOf(EMPLOYED, SELF_EMPLOYED, RETIRED, STUDENT, NOT_WORKING)
}

/** @property amountMinor the [LoanResponse.payoffMinor] the user has seen. */
@Serializable
public data class RepayLoanRequest(val amountMinor: Long)

/** One for each currency the bank lends in. */
@Serializable
public data class LoanTermsResponse(val terms: List<LoanTermResponse>)

/** @property rateBasisPoints a year, in hundredths of a percent. */
@Serializable
public data class LoanTermResponse(
    val currency: String,
    val rateBasisPoints: Int,
    val minAmountMinor: Long,
    val maxAmountMinor: Long,
)
