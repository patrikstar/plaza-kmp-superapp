package io.github.patrikstar.plaza.feature.accounts.contract

import io.ktor.resources.Resource

/**
 * My accounts, their cards and history (ADR-036, ADR-047); every route needs an access token. What isn't the caller's
 * doesn't exist for them: 404.
 *
 * The app makes the ids (UUIDs) of what it creates, so every `PUT` can be sent again after a lost answer: the second one
 * changes nothing. The same id with other details is [AccountsApiErrorCodes.IDEMPOTENCY_CONFLICT].
 *
 * Every change gives the caller's accounts the next `version`. An app keeps the one it has seen and asks for what came
 * after it ([Changes]); [AccountsSignal] tells it when to ask. Amounts are in minor units.
 */
@Resource("/v1/accounts")
public class AccountsApi {

    /** `GET` → [AccountChangesResponse]: ledger lines changed after version [after], in the order they changed. */
    @Resource("changes")
    public class Changes(public val after: Long, public val parent: AccountsApi = AccountsApi())

    /** `GET` → [SavingsRatesResponse]: what a savings account opened now would earn (ADR-055). */
    @Resource("savings/rates")
    public class SavingsRates(public val parent: AccountsApi = AccountsApi())

    /**
     * `PUT` [OpenAccountRequest] → 204: one of each kind in each currency, for someone whose identity is confirmed. It has
     * no cards yet ([Card]). Savings need a current account in their currency.
     */
    @Resource("{id}")
    public class Account(public val id: String, public val parent: AccountsApi = AccountsApi())

    /**
     * `PUT` without a body → 204: closes an empty account of mine and all its cards for good. Its history stays, and its
     * currency is free for a new account. Savings needn't be empty: the money, with what it has earned, goes to the current
     * account in the same currency.
     */
    @Resource("{id}/closed")
    public class AccountClosed(public val id: String, public val parent: AccountsApi = AccountsApi())

    /** `PUT` [IssueCardRequest] → 204: one more card for an account of mine; it works at once. */
    @Resource("cards/{id}")
    public class Card(public val id: String, public val parent: AccountsApi = AccountsApi())

    /**
     * `PUT` without a body → 204: closes a card of mine for good. The money stays on its account, and what it paid stays in
     * the history.
     */
    @Resource("cards/{id}/closed")
    public class CardClosed(public val id: String, public val parent: AccountsApi = AccountsApi())

    /** `PUT` [CardFrozenRequest] → 204. */
    @Resource("cards/{id}/frozen")
    public class CardFrozen(public val id: String, public val parent: AccountsApi = AccountsApi())
}

/** Error codes of [AccountsApi] (the ADR-009 catalog). */
public object AccountsApiErrorCodes {
    /** 409: this id was used for something else. */
    public const val IDEMPOTENCY_CONFLICT: String = "accounts.idempotency_conflict"

    /** 409: there is an account in this currency already. */
    public const val CURRENCY_TAKEN: String = "accounts.currency_taken"

    /** 409: only an empty account can be closed. */
    public const val NOT_EMPTY: String = "accounts.not_empty"

    /** 409: a payment from the account is on its way, and its money may come back. */
    public const val PAYMENT_PENDING: String = "accounts.payment_pending"

    /** 409: savings in this currency are open, and their money must have somewhere to go. */
    public const val SAVINGS_OPEN: String = "accounts.savings_open"

    /** 409: a loan in this currency is paid from the account (ADR-055). */
    public const val LOAN_OPEN: String = "accounts.loan_open"

    /** 409: savings need a current account in their currency. */
    public const val CURRENT_REQUIRED: String = "accounts.current_required"

    /** 403: only someone whose identity is confirmed can open an account or get a card. */
    public const val IDENTITY_REQUIRED: String = "accounts.identity_required"
}

/** What the server accepts. */
public object AccountsRules {
    /** ISO 4217 codes an account can be opened in; each has two fraction digits. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")

    /** Values of [IssueCardRequest.network]. */
    public val CARD_NETWORKS: List<String> = listOf("visa", "mastercard")

    public const val MAX_ACCOUNT_NAME_LENGTH: Int = 40
    public const val MAX_CARD_NAME_LENGTH: Int = 20
}

/** Text frames the server sends through the live connection (ADR-035) that belong to accounts. */
public object AccountsSignal {
    /**
     * Something changed in my accounts, maybe from another device or by someone who paid me: ask for
     * [AccountsApi.Changes].
     */
    public const val CHANGED: String = """{"type":"accounts_changed"}"""
}
