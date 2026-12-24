package io.github.patrikstar.plaza.feature.accounts.ui.history

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaGroupedRow
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.feature.accounts.presentation.history.RecentTransaction
import io.github.patrikstar.plaza.feature.accounts.ui.recentSubtitle
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_open
import io.github.patrikstar.plaza.feature.accounts.ui.resources.history_open_payment
import org.jetbrains.compose.resources.stringResource

/** One of the newest transactions, for a screen that isn't the account's history (ADR-047); a tap opens it, or its payment. */
@Composable
public fun RecentTransactionRow(recent: RecentTransaction, onClick: () -> Unit) {
    val item = recent.transaction
    val subtitle = recentSubtitle(recent)
    PlazaGroupedRow(
        title = item.title,
        subtitle = subtitle,
        onClick = onClick,
        onClickLabel = stringResource(
            if (item.paymentId != null) Res.string.history_open_payment else Res.string.history_open,
        ),
        contentDescription = "${item.title}, $subtitle, ${item.amount}",
        leading = { TintTile(item.title) },
    ) {
        AmountText(
            formattedAmount = item.amount,
            direction = if (item.isIncoming) AmountDirection.Positive else AmountDirection.Neutral,
            accessibilityLabel = item.amount,
        )
    }
}
