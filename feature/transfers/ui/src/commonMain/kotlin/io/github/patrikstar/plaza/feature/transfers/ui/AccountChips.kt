package io.github.patrikstar.plaza.feature.transfers.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.feature.transfers.presentation.transfer.AccountOption
import io.github.patrikstar.plaza.feature.transfers.ui.resources.Res
import io.github.patrikstar.plaza.feature.transfers.ui.resources.transfer_account_chip
import org.jetbrains.compose.resources.stringResource

/** One chip per account ("Main · ₴ 1 250,00"), the one with [selectedId] selected. */
@Composable
internal fun AccountChips(accounts: List<AccountOption>, selectedId: String?, onSelect: (String) -> Unit) {
    PlazaChipRow {
        accounts.forEach { account ->
            PlazaFilterChip(
                selected = account.id == selectedId,
                onClick = { onSelect(account.id) },
                label = { Text(stringResource(Res.string.transfer_account_chip, account.name, account.balance)) },
            )
        }
    }
}
