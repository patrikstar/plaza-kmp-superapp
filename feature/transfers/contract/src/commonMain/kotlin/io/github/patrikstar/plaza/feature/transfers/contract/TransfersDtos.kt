package io.github.patrikstar.plaza.feature.transfers.contract

import kotlinx.serialization.Serializable

/**
 * @property version what to ask after next time; when [hasMore], ask again right away.
 * @property payments mine, and only those that changed; like [personTransfers].
 * @property recipients the most recently paid first; always complete.
 */
@Serializable
public data class TransferChangesResponse(
    val version: Long,
    val payments: List<PaymentResponse>,
    val personTransfers: List<PersonTransferResponse>,
    val recipients: List<RecipientResponse>,
    val hasMore: Boolean,
)

/**
 * Where money goes: an IBAN without spaces ([KIND_IBAN]), a card's digits ([KIND_CARD]) or a user of Plaza by id
 * ([KIND_PERSON]): the server finds their account, and never tells its number.
 */
@Serializable
public data class RecipientAccountDto(val kind: String, val value: String) {
    public companion object {
        public const val KIND_IBAN: String = "iban"
        public const val KIND_CARD: String = "card"
        public const val KIND_PERSON: String = "person"
    }
}

@Serializable
public data class RecipientResponse(val name: String, val account: RecipientAccountDto, val lastUsedAt: Long)

/** @property currencies ISO 4217 codes of the accounts they have. */
@Serializable
public data class PersonResponse(val currencies: List<String>)

/**
 * A payment I made.
 *
 * @property accountId where the money came from, in its [currency].
 * @property status one of [PaymentStatuses].
 * @property rejection why, when it was rejected: [REJECTION_ACCOUNT_CLOSED] or [REJECTION_RETURNED].
 * @property settledAt `null` while pending.
 */
@Serializable
public data class PaymentResponse(
    val id: String,
    val accountId: String,
    val recipientName: String,
    val recipient: RecipientAccountDto,
    val amountMinor: Long,
    val currency: String,
    val status: String,
    val rejection: String? = null,
    val purpose: String? = null,
    val reference: String? = null,
    val sentAt: Long,
    val settledAt: Long? = null,
) {
    public companion object {
        public const val REJECTION_ACCOUNT_CLOSED: String = "account_closed"

        /** It was held ([PaymentRequest.heldFor]), and what it was for didn't happen. */
        public const val REJECTION_RETURNED: String = "returned"
    }
}

/** Values of [PaymentResponse.status]. */
public object PaymentStatuses {
    /** Taken from the account; the recipient's bank hasn't answered yet, or the money is held. */
    public const val PENDING: String = "pending"
    public const val COMPLETED: String = "completed"
    public const val REJECTED: String = "rejected"
}

/**
 * Money between two users, as both of them see it: sent, or asked for. A chat shows it by its [id].
 *
 * @property kind one of [PersonTransferKinds].
 * @property payerId whose money it is, or would be.
 * @property status one of [PersonTransferStatuses].
 */
@Serializable
public data class PersonTransferResponse(
    val id: String,
    val kind: String,
    val payerId: String,
    val receiverId: String,
    val amountMinor: Long,
    val currency: String,
    val status: String,
)

/** Values of [PersonTransferResponse.kind]. */
public object PersonTransferKinds {
    /** The payer sent it. */
    public const val SENT: String = "sent"

    /** The receiver asked for it. */
    public const val REQUEST: String = "request"
}

/** Values of [PersonTransferResponse.status]. */
public object PersonTransferStatuses {
    /** A request nobody has answered. */
    public const val OPEN: String = "open"

    /** The money has arrived. */
    public const val COMPLETED: String = "completed"
    public const val DECLINED: String = "declined"
    public const val CANCELLED: String = "cancelled"
}

/** @property rate plain decimal text, `48.498`. */
@Serializable
public data class RateResponse(val rate: String)

/**
 * @property amountMinor what leaves the source account, in its currency.
 * @property rate the [RateResponse.rate] the user agreed to; `null` within one currency.
 */
@Serializable
public data class OwnTransferRequest(
    val fromAccountId: String,
    val toAccountId: String,
    val amountMinor: Long,
    val rate: String? = null,
)

/**
 * A plain class: it may carry a one-time code.
 *
 * @property recipientName for a [RecipientAccountDto.KIND_PERSON] the server puts the name of their account instead.
 * @property amountMinor in the source account's currency.
 * @property purpose what it is for, for my own history.
 * @property reference what another mini-app pays with it, given back in [PaymentResponse.reference].
 * @property saveRecipient keep the recipient in [TransferChangesResponse.recipients]; a person isn't kept.
 * @property requestId the request for money it pays: of the same person, amount and currency.
 * @property heldFor what a user of Plaza sells me, by its id (ADR-050): the money leaves my account, but waits until the
 *   purchase is over. Only to a [RecipientAccountDto.KIND_PERSON], and not together with [requestId].
 * @property heldTerms how the purchase changes hands (ADR-051). Only whoever sells understands it; needs [heldFor].
 */
@Serializable
public class PaymentRequest(
    public val fromAccountId: String,
    public val recipientName: String,
    public val recipient: RecipientAccountDto,
    public val amountMinor: Long,
    public val purpose: String? = null,
    public val reference: String? = null,
    public val saveRecipient: Boolean = false,
    public val requestId: String? = null,
    public val heldFor: String? = null,
    public val heldTerms: String? = null,
    public val code: String? = null,
)

@Serializable
public data class PaymentCodeResponse(val codeLength: Int, val expiresInSeconds: Long)

/**
 * @property payerId the user who is asked.
 * @property currency of an account of mine, where the money will arrive.
 */
@Serializable
public data class MoneyRequest(val payerId: String, val amountMinor: Long, val currency: String)
