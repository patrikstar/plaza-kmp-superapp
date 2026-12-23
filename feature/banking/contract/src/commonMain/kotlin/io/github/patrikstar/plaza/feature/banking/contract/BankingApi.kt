package io.github.patrikstar.plaza.feature.banking.contract

import io.ktor.resources.Resource

/**
 * My accounts, cards and money (ADR-036); every route needs an access token. What isn't the caller's doesn't exist for
 * them: 404.
 *
 * The app makes the ids (UUIDs) of what it creates, so every `PUT` can be sent again after a lost answer: the second one
 * changes nothing. The same id with other details is [BankingApiErrorCodes.IDEMPOTENCY_CONFLICT].
 *
 * Every change gives the caller's bank the next `version`. An app keeps the one it has seen and asks for what came after
 * it ([Changes]); [BankingSignal] tells it when to ask. Amounts are in minor units.
 */
@Resource("/v1/banking")
public class BankingApi {

    /** `GET` → [ChangesResponse]: ledger lines changed after version [after], in the order they changed. */
    @Resource("changes")
    public class Changes(public val after: Long, public val parent: BankingApi = BankingApi())

    /** `GET` → [RateResponse]: what one [from] buys in a transfer sent now. */
    @Resource("rate")
    public class Rate(public val from: String, public val to: String, public val parent: BankingApi = BankingApi())

    /**
     * `PUT` [OpenAccountRequest] → 204: one in each currency, for someone whose identity is confirmed. It has no cards
     * yet ([Card]).
     */
    @Resource("accounts/{id}")
    public class Account(public val id: String, public val parent: BankingApi = BankingApi())

    /**
     * `PUT` without a body → 204: closes an empty account of mine and all its cards for good. Its history stays, and its
     * currency is free for a new account.
     */
    @Resource("accounts/{id}/closed")
    public class AccountClosed(public val id: String, public val parent: BankingApi = BankingApi())

    /** `PUT` [IssueCardRequest] → 204: one more card for an account of mine; it works at once. */
    @Resource("cards/{id}")
    public class Card(public val id: String, public val parent: BankingApi = BankingApi())

    /** `PUT` [CardFrozenRequest] → 204. */
    @Resource("cards/{id}/frozen")
    public class CardFrozen(public val id: String, public val parent: BankingApi = BankingApi())

    /** `PUT` [TransferRequest] → 204: moves money between two of my accounts. */
    @Resource("transfers/{id}")
    public class Transfer(public val id: String, public val parent: BankingApi = BankingApi())

    /** `PUT` [PaymentRequest] → 204: sends money to someone else. */
    @Resource("payments/{id}")
    public class Payment(public val id: String, public val parent: BankingApi = BankingApi()) {

        /**
         * `POST` [PaymentRequest] → [PaymentCodeResponse]: emails the one-time code that this payment needs. The code
         * fits only this amount and recipient; a new one replaces the old.
         */
        @Resource("code")
        public class Code(public val parent: Payment)
    }
}

/** Error codes of [BankingApi] (the ADR-009 catalog). */
public object BankingApiErrorCodes {
    /** 409: the source account holds less. */
    public const val INSUFFICIENT_FUNDS: String = "banking.transfer.insufficient_funds"

    /** 422: both ends are one account. */
    public const val SAME_ACCOUNT: String = "banking.transfer.same_account"

    /** 422: converted to the other currency, the amount rounds to nothing. */
    public const val AMOUNT_TOO_SMALL: String = "banking.transfer.amount_too_small"

    /** 409: the rate in the request isn't today's any more: ask again and show the new amount. */
    public const val RATE_CHANGED: String = "banking.transfer.rate_changed"

    /** 409: this id was used for something else. */
    public const val IDEMPOTENCY_CONFLICT: String = "banking.transfer.idempotency_conflict"

    /** 422: an account of Plaza by its number, but nobody has it. */
    public const val RECIPIENT_NOT_FOUND: String = "banking.payment.recipient_not_found"

    /** 422: the recipient's account can't take the payment's currency. */
    public const val RECIPIENT_CURRENCY: String = "banking.payment.recipient_currency"

    /** 422: the amount needs a one-time code. */
    public const val CODE_REQUIRED: String = "banking.payment.code_required"

    /** 422: a wrong code; it can still be tried again. */
    public const val CODE_INVALID: String = "banking.payment.code_invalid"

    /** 422: too old, tried too often, or made for another amount or recipient. */
    public const val CODE_EXPIRED: String = "banking.payment.code_expired"

    /** 409: there is an account in this currency already. */
    public const val CURRENCY_TAKEN: String = "banking.account.currency_taken"

    /** 409: only an empty account can be closed. */
    public const val NOT_EMPTY: String = "banking.account.not_empty"

    /** 409: a payment from the account is on its way, and its money may come back. */
    public const val PAYMENT_PENDING: String = "banking.account.payment_pending"

    /** 403: only someone whose identity is confirmed can open an account or get a card. */
    public const val IDENTITY_REQUIRED: String = "banking.account.identity_required"
}

/** What the server accepts. */
public object BankingRules {
    /** ISO 4217 codes an account can be opened in; each has two fraction digits. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")

    /** Values of [IssueCardRequest.network]. */
    public val CARD_NETWORKS: List<String> = listOf("visa", "mastercard")

    public const val MAX_ACCOUNT_NAME_LENGTH: Int = 40
    public const val MAX_CARD_NAME_LENGTH: Int = 20
    public const val MAX_RECIPIENT_NAME_LENGTH: Int = 70
    public const val MAX_PURPOSE_LENGTH: Int = 140
    public const val MAX_REFERENCE_LENGTH: Int = 200
}

/** Text frames the server sends through the live connection (ADR-035) that belong to Banking. */
public object BankingSignal {
    /** Something changed in my bank, maybe from another device or by someone who paid me: ask for [BankingApi.Changes]. */
    public const val CHANGED: String = """{"type":"banking_changed"}"""
}
