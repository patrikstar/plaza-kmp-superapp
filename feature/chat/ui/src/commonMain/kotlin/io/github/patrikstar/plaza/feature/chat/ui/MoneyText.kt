package io.github.patrikstar.plaza.feature.chat.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyKindUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyUi
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_asked
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_open
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_paid
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_pending
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_received
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_rejected
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_summary
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_transfer
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun moneyKindText(kind: MoneyKindUi): String = stringResource(
    when (kind) {
        MoneyKindUi.Transfer -> Res.string.money_transfer
        MoneyKindUi.Request -> Res.string.money_asked
    },
)

@Composable
internal fun moneyStatusText(money: MoneyUi): String = stringResource(
    when (money.status) {
        MoneyStatusUi.Open -> Res.string.money_status_open
        MoneyStatusUi.Pending -> Res.string.money_status_pending
        MoneyStatusUi.Completed ->
            if (money.kind == MoneyKindUi.Request) Res.string.money_status_paid else Res.string.money_status_received
        MoneyStatusUi.Rejected -> Res.string.money_status_rejected
    },
)

/** "Payment: ₴ 350,00", where a message is shown in one line. */
@Composable
internal fun moneySummary(money: MoneyUi): String =
    stringResource(Res.string.money_summary, moneyKindText(money.kind), money.amount)
