package io.github.patrikstar.plaza.feature.loans.contract

import io.ktor.resources.Resource

/** Loans and the applications for them (ADR-055); every route needs an access token. `GET` → [LoansResponse]. */
@Resource("/v1/loans")
public class LoansApi {

    /** `GET` → [LoanTermsResponse]: what can be asked for now. */
    @Resource("terms")
    public class Terms(public val parent: LoansApi = LoansApi())

    /**
     * `PUT` [LoanApplicationRequest] → 204: applies. The app makes the [id], a UUID, so it can be repeated; the loan gets the same id.
     * The answer comes a few seconds later, see [LoansSignal].
     *
     * Refused with [LoansApiErrorCodes.IDENTITY_REQUIRED], [LoansApiErrorCodes.CURRENT_REQUIRED], [LoansApiErrorCodes.ALREADY_OPEN] and
     * [LoansApiErrorCodes.IDEMPOTENCY_CONFLICT].
     */
    @Resource("applications/{id}")
    public class Application(public val id: String, public val parent: LoansApi = LoansApi())

    /**
     * `PUT` → 204: yes to the offer, the money is on the account. It can be repeated.
     *
     * Refused with [LoansApiErrorCodes.OFFER_GONE], [LoansApiErrorCodes.CURRENT_REQUIRED] and [LoansApiErrorCodes.OVERDUE].
     */
    @Resource("applications/{id}/accepted")
    public class OfferAccepted(public val id: String, public val parent: LoansApi = LoansApi())

    /** `PUT` → 204: no to the offer. It can be repeated; [LoansApiErrorCodes.OFFER_GONE] once it was accepted or is over. */
    @Resource("applications/{id}/declined")
    public class OfferDeclined(public val id: String, public val parent: LoansApi = LoansApi())

    /**
     * `PUT` → 204: takes every payment that is due from the account now. It can be repeated: what is paid isn't due any more.
     *
     * [LoansApiErrorCodes.NOT_ENOUGH_MONEY] if one is left; the older ones may be paid even so.
     */
    @Resource("{id}/due-paid")
    public class DuePaid(public val id: String, public val parent: LoansApi = LoansApi())

    /**
     * `PUT` [RepayLoanRequest] → 204: pays everything back at once. It can be repeated.
     *
     * Refused with [LoansApiErrorCodes.AMOUNT_CHANGED] and [LoansApiErrorCodes.NOT_ENOUGH_MONEY].
     */
    @Resource("{id}/repaid")
    public class Repaid(public val id: String, public val parent: LoansApi = LoansApi())
}

/** Text frames the server sends through the live connection (ADR-035) that belong to loans. */
public object LoansSignal {
    /** An application is answered, a payment was taken or couldn't be: ask for [LoansApi]. */
    public const val CHANGED: String = """{"type":"loans_changed"}"""
}

/** Values of `code` that only loans answer with. */
public object LoansApiErrorCodes {
    /** 403: only someone whose identity is confirmed can borrow. */
    public const val IDENTITY_REQUIRED: String = "loans.identity_required"

    /** 409: there is no open current account in the currency. */
    public const val CURRENT_REQUIRED: String = "loans.current_required"

    /** 409: a loan in this currency isn't paid back yet, or an application waits for its answer or mine. */
    public const val ALREADY_OPEN: String = "loans.already_open"

    /** 409: this id was used for something else. */
    public const val IDEMPOTENCY_CONFLICT: String = "loans.idempotency_conflict"

    /** 409: the offer is over, was answered, or there never was one. */
    public const val OFFER_GONE: String = "loans.offer_gone"

    /** 409: nothing new is lent while a payment is overdue. */
    public const val OVERDUE: String = "loans.overdue"

    /** 409: the account has less than what is to be paid. */
    public const val NOT_ENOUGH_MONEY: String = "loans.not_enough_money"

    /** 409: another day has begun or a payment was taken; [LoanResponse.payoffMinor] is new. */
    public const val AMOUNT_CHANGED: String = "loans.amount_changed"
}

/** What the server accepts. How much can be asked for is in [LoanTermsResponse]. */
public object LoansRules {
    /** ISO 4217 codes, in the order the apps show them; the bank must have accounts in them. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")
    public val MONTHS: List<Int> = listOf(6, 12, 24, 36)

    /** Ten million in the major unit. */
    public const val MAX_INCOME_MINOR: Long = 1_000_000_000

    /** Of the monthly income, for all loans together, in percent. */
    public const val MAX_SHARE_OF_INCOME: Int = 40
}
