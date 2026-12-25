package io.github.patrikstar.plaza.feature.chat.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyKindUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyUi
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_asked
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_arrived
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_cancelled
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_declined
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_open
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_status_paid
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_summary
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_transfer
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_unknown
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun moneyKindText(kind: MoneyKindUi): String = stringResource(
    when (kind) {
        MoneyKindUi.Transfer -> Res.string.money_transfer
        MoneyKindUi.Request -> Res.string.money_asked
    },
)

@Composable
internal fun moneyStatusText(money: MoneyUi.Known): String = stringResource(
    when (money.status) {
        MoneyStatusUi.Open -> Res.string.money_status_open
        MoneyStatusUi.Completed ->
            if (money.kind == MoneyKindUi.Request) Res.string.money_status_paid else Res.string.money_status_arrived
        MoneyStatusUi.Declined -> Res.string.money_status_declined
        MoneyStatusUi.Cancelled -> Res.string.money_status_cancelled
    },
)

/** "Transfer: ₴ 350,00", where a message is shown in one line. */
@Composable
internal fun moneySummary(money: MoneyUi): String = when (money) {
    is MoneyUi.Known -> stringResource(Res.string.money_summary, moneyKindText(money.kind), money.amount)
    MoneyUi.Unknown -> stringResource(Res.string.money_unknown)
}
