package io.github.patrikstar.plaza.feature.chat.presentation

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferKind
import io.github.patrikstar.plaza.feature.transfers.api.TransferStatus
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary

/** Money in a message, as Transfers knows it now (ADR-047). */
public sealed interface MoneyUi {
    /** The message is here already, and its transfer isn't yet. */
    public data object Unknown : MoneyUi

    /**
     * @property amount formatted.
     * @property canAnswer I am asked for the money: I can pay it, or decline.
     * @property canCancel I asked for the money, and can take that back.
     */
    public data class Known(
        val transferId: String,
        val kind: MoneyKindUi,
        val amount: String,
        val status: MoneyStatusUi,
        val canAnswer: Boolean = false,
        val canCancel: Boolean = false,
    ) : MoneyUi
}

public enum class MoneyKindUi { Transfer, Request }

public enum class MoneyStatusUi { Open, Completed, Declined, Cancelled }

internal fun Map<TransferId, TransferSummary>.moneyOf(id: TransferId, formatter: MoneyFormatter): MoneyUi {
    val transfer = get(id) ?: return MoneyUi.Unknown
    val isOpen = transfer.kind == TransferKind.Request && transfer.status == TransferStatus.Open
    return MoneyUi.Known(
        transferId = id.value,
        kind = when (transfer.kind) {
            TransferKind.Sent -> MoneyKindUi.Transfer
            TransferKind.Request -> MoneyKindUi.Request
        },
        amount = formatter.formatAbsolute(transfer.amount),
        status = when (transfer.status) {
            TransferStatus.Open -> MoneyStatusUi.Open
            TransferStatus.Completed -> MoneyStatusUi.Completed
            TransferStatus.Declined -> MoneyStatusUi.Declined
            TransferStatus.Cancelled -> MoneyStatusUi.Cancelled
        },
        canAnswer = isOpen && transfer.isPayerMe,
        canCancel = isOpen && !transfer.isPayerMe,
    )
}
