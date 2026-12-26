package io.github.patrikstar.plaza.feature.transfers.contract

import io.ktor.resources.Resource

/**
 * Everything that moves money (ADR-047): between my accounts, to other people, and requests for money. Every route needs
 * an access token; what isn't the caller's doesn't exist for them: 404.
 *
 * The app makes the ids (UUIDs), so every `PUT` can be sent again after a lost answer: the second one changes nothing.
 * The same id with other details is [TransfersApiErrorCodes.IDEMPOTENCY_CONFLICT].
 *
 * Every change gives the caller's transfers the next `version`. An app keeps the one it has seen and asks for what came
 * after it ([Changes]); [TransfersSignal] tells it when to ask. Amounts are in minor units.
 */
@Resource("/v1/transfers")
public class TransfersApi {

    /** `GET` → [TransferChangesResponse]: what changed after version [after], in the order it changed. */
    @Resource("changes")
    public class Changes(public val after: Long, public val parent: TransfersApi = TransfersApi())

    /** `GET` → [RateResponse]: what one [from] buys in a transfer sent now. */
    @Resource("rate")
    public class Rate(
        public val from: String,
        public val to: String,
        public val parent: TransfersApi = TransfersApi(),
    )

    /** `PUT` [OwnTransferRequest] → 204: moves money between two of my accounts. */
    @Resource("own/{id}")
    public class Own(public val id: String, public val parent: TransfersApi = TransfersApi())

    /** `GET` → [PersonResponse]: what the user [id] can receive. */
    @Resource("people/{id}")
    public class Person(public val id: String, public val parent: TransfersApi = TransfersApi())

    /** `PUT` [PaymentRequest] → 204: sends money to someone else. */
    @Resource("payments/{id}")
    public class Payment(public val id: String, public val parent: TransfersApi = TransfersApi()) {

        /**
         * `POST` [PaymentRequest] → [PaymentCodeResponse]: emails the one-time code that this payment needs. The code
         * fits only this amount and recipient; a new one replaces the old.
         */
        @Resource("code")
        public class Code(public val parent: Payment)
    }

    /**
     * `PUT` [MoneyRequest] → 204: asks another user for money. They pay it with a [Payment] that names it in
     * [PaymentRequest.requestId].
     */
    @Resource("requests/{id}")
    public class Request(public val id: String, public val parent: TransfersApi = TransfersApi()) {

        /** `PUT` without a body → 204: I was asked, and I won't pay. */
        @Resource("declined")
        public class Declined(public val parent: Request)

        /** `PUT` without a body → 204: I asked, and take it back. */
        @Resource("cancelled")
        public class Cancelled(public val parent: Request)
    }
}

/** Error codes of [TransfersApi] (the ADR-009 catalog). */
public object TransfersApiErrorCodes {
    /** 409: the source account holds less. */
    public const val INSUFFICIENT_FUNDS: String = "transfers.insufficient_funds"

    /** 422: both ends are one account, or one person. */
    public const val SAME_ACCOUNT: String = "transfers.same_account"

    /** 422: converted to the other currency, the amount rounds to nothing. */
    public const val AMOUNT_TOO_SMALL: String = "transfers.amount_too_small"

    /** 409: the rate in the request isn't today's any more: ask again and show the new amount. */
    public const val RATE_CHANGED: String = "transfers.rate_changed"

    /** 409: this id was used for something else. */
    public const val IDEMPOTENCY_CONFLICT: String = "transfers.idempotency_conflict"

    /** 422: an account of Plaza by its number, but nobody has it. */
    public const val RECIPIENT_NOT_FOUND: String = "transfers.recipient_not_found"

    /** 422: the recipient's account can't take the payment's currency, or the person has none in it. */
    public const val RECIPIENT_CURRENCY: String = "transfers.recipient_currency"

    /** 422: the amount needs a one-time code. */
    public const val CODE_REQUIRED: String = "transfers.code_required"

    /** 422: a wrong code; it can still be tried again. */
    public const val CODE_INVALID: String = "transfers.code_invalid"

    /** 422: too old, tried too often, or made for another amount or recipient. */
    public const val CODE_EXPIRED: String = "transfers.code_expired"

    /** 409: the request for money was paid, declined or cancelled meanwhile. */
    public const val REQUEST_CLOSED: String = "transfers.request_closed"

    /** 409: what the money would be held for can't be had any more, or not for this amount. */
    public const val HOLD_REFUSED: String = "transfers.hold_refused"
}

/** What the server accepts. */
public object TransfersRules {
    /** ISO 4217 codes of the accounts money moves between; each has two fraction digits. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")

    public const val MAX_RECIPIENT_NAME_LENGTH: Int = 70
    public const val MAX_PURPOSE_LENGTH: Int = 140
    public const val MAX_REFERENCE_LENGTH: Int = 200
    public const val MAX_HELD_TERMS_LENGTH: Int = 100
}

/** Text frames the server sends through the live connection (ADR-035) that belong to transfers. */
public object TransfersSignal {
    /** Something changed in my transfers, maybe by the other person: ask for [TransfersApi.Changes]. */
    public const val CHANGED: String = """{"type":"transfers_changed"}"""
}
