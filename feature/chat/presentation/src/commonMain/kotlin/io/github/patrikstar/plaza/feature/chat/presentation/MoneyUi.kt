package io.github.patrikstar.plaza.feature.chat.presentation

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCard
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardKind
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardStatus

/** Money in a message (ADR-031). [amount] is formatted. */
public data class MoneyUi(val kind: MoneyKindUi, val amount: String, val status: MoneyStatusUi)

public enum class MoneyKindUi { Transfer, Request }

public enum class MoneyStatusUi { Open, Pending, Completed, Rejected }

internal fun MoneyCard.toUi(formatter: MoneyFormatter) = MoneyUi(
    kind = when (kind) {
        MoneyCardKind.Transfer -> MoneyKindUi.Transfer
        MoneyCardKind.Request -> MoneyKindUi.Request
    },
    amount = formatter.formatAbsolute(amount),
    status = when (status) {
        MoneyCardStatus.Open -> MoneyStatusUi.Open
        MoneyCardStatus.Pending -> MoneyStatusUi.Pending
        MoneyCardStatus.Completed -> MoneyStatusUi.Completed
        MoneyCardStatus.Rejected -> MoneyStatusUi.Rejected
    },
)
