package io.github.patrikstar.plaza.feature.transfers.api

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/**
 * Money between me and other users of Plaza, for a feature that shows it (ADR-047): a chat message has only the id, the
 * amount and the status come from here. To send, ask or pay, open a [TransfersRoute].
 */
public interface TransferCards {
    /** All of them by id, as the device last saw them; follows every change. Never fails, and never waits for the network. */
    public fun observeAll(): Flow<Map<TransferId, TransferSummary>>

    /** I was asked for money and won't pay. Fails with [REQUEST_CLOSED] when the request was answered or taken back. */
    public suspend fun decline(id: TransferId): Outcome<Unit>

    /** I asked for money and take it back. Fails with [REQUEST_CLOSED] when the request was answered meanwhile. */
    public suspend fun cancel(id: TransferId): Outcome<Unit>

    public companion object {
        /** The first answer to a request counts; after this error [observeAll] already shows it. */
        public const val REQUEST_CLOSED: String = "transfers.request_closed"
    }
}

public data class TransferId(val value: String)

/** @property isPayerMe whether it is, or would be, my money. */
public data class TransferSummary(
    val kind: TransferKind,
    val amount: Money,
    val isPayerMe: Boolean,
    val status: TransferStatus,
)

/** [key] is stored: never renamed once released. */
public enum class TransferKind(public val key: String) {
    /** The payer sent it. */
    Sent("sent"),

    /** The receiver asked for it. */
    Request("request"),
    ;

    public companion object {
        /** `null` for a key from a newer app version. */
        public fun byKey(key: String): TransferKind? = entries.firstOrNull { it.key == key }
    }
}

/** [key] is stored: never renamed once released. */
public enum class TransferStatus(public val key: String) {
    /** A request nobody has answered. */
    Open("open"),

    /** The money has arrived. */
    Completed("completed"),
    Declined("declined"),
    Cancelled("cancelled"),
    ;

    public companion object {
        /** `null` for a key from a newer app version. */
        public fun byKey(key: String): TransferStatus? = entries.firstOrNull { it.key == key }
    }
}
