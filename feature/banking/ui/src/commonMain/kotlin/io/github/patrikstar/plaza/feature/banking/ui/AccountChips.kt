package io.github.patrikstar.plaza.feature.banking.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.AccountOption
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.transfer_account_chip
import org.jetbrains.compose.resources.stringResource

/** Chips that wrap onto the next line when they don't fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) { content() }
}

/** One chip per account ("Main · ₴ 1 250,00"), the one with [selectedId] selected. */
@Composable
internal fun AccountChips(accounts: List<AccountOption>, selectedId: String?, onSelect: (String) -> Unit) {
    ChipRow {
        accounts.forEach { account ->
            PlazaFilterChip(
                selected = account.id == selectedId,
                onClick = { onSelect(account.id) },
                label = { Text(stringResource(Res.string.transfer_account_chip, account.name, account.balance)) },
            )
        }
    }
}
