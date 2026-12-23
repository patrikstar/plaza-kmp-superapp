package io.github.patrikstar.plaza.feature.banking.presentation.closed

import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.presentation.history.dayHeader
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.shortIban
import kotlinx.datetime.LocalDate

/** The way to the history of the accounts that aren't on the main screen any more. */
public class ClosedAccountsViewModel internal constructor(
    repository: BankingRepository,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<ClosedAccountsUiState, ClosedAccountsIntent, ClosedAccountsEffect>(ClosedAccountsUiState()) {

    init {
        repository.observeClosedAccounts().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { accounts ->
                val today = today()
                reduce { copy(isLoading = false, accounts = accounts.mapNotNull { it.toUi(today) }) }
            },
        )
    }

    override fun onIntent(intent: ClosedAccountsIntent) {
        when (intent) {
            is ClosedAccountsIntent.AccountClicked -> navigator.navigate(BankingRoute.AccountHistory(intent.id))
            ClosedAccountsIntent.BackClicked -> navigator.back()
        }
    }

    private fun BankAccount.toUi(today: LocalDate): ClosedAccountUi? = closedOn?.let {
        ClosedAccountUi(id.value, name, shortIban(iban), currency.code, dayHeader(it, today))
    }
}
