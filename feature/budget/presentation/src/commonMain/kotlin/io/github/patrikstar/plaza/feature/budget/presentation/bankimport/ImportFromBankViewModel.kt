package io.github.patrikstar.plaza.feature.budget.presentation.bankimport

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.accounts.api.CardPayment
import io.github.patrikstar.plaza.feature.accounts.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.budget.domain.BudgetCategory
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.ImportCardPayments
import io.github.patrikstar.plaza.feature.budget.domain.SplitExpenseRef
import io.github.patrikstar.plaza.feature.budget.domain.categoryFor
import io.github.patrikstar.plaza.feature.budget.presentation.toLabel
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import io.github.patrikstar.plaza.feature.split.api.SplitBankPaymentsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.number

/**
 * Picks card payments and moves them into the budget (ADR-029). Follows both sides: a new payment, or one imported
 * meanwhile, shows up at once. The selection survives those updates.
 */
public class ImportFromBankViewModel internal constructor(
    payments: CardPaymentsSource,
    splitPayments: SplitBankPaymentsSource,
    repository: BudgetRepository,
    today: Today,
    private val importCardPayments: ImportCardPayments,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ImportFromBankUiState, ImportFromBankIntent, ImportFromBankEffect>(ImportFromBankUiState()) {

    private class Sources(
        val payments: List<CardPayment>,
        val imported: Set<String>,
        val importedShares: Set<String>,
        val currency: Currency,
        val categories: List<BudgetCategory>,
    )

    /** Those the user changed: what isn't in the budget in any way starts selected. */
    private var toggled = emptySet<String>()
    private var isImporting = false

    init {
        val window = ImportCardPayments.window(today())
        val importedShares = combine(
            splitPayments.observeBankPayments(),
            repository.observeSplitExpenses(),
        ) { payments, imported ->
            payments.filterValues {
                it is BankPaymentInSplit.Expense && SplitExpenseRef(it.groupId, it.expenseId) in imported
            }.keys
        }
        combine(
            payments.observeCardPayments(window.start, window.endInclusive),
            repository.observeImportedFromBank(),
            importedShares,
            repository.observeCurrency(),
            repository.observeCategories(),
            ::Sources,
        ).observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
    }

    override fun onIntent(intent: ImportFromBankIntent) {
        when (intent) {
            is ImportFromBankIntent.ItemToggled -> toggle(intent.paymentId)
            ImportFromBankIntent.ImportClicked -> import()
            ImportFromBankIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(sources: Sources) {
        reduce {
            copy(
                isLoading = false,
                budgetCurrencyCode = sources.currency.code,
                needsConversion = sources.payments.any { it.amount.currency != sources.currency },
                items = sources.payments.mapNotNull { payment ->
                    // A budget always has categories; without any there is nowhere to put the payment.
                    val category = sources.categories.categoryFor(payment.categoryKey) ?: return@mapNotNull null
                    val isImported = payment.id in sources.imported
                    val isShareImported = payment.id in sources.importedShares
                    ImportPaymentItem(
                        paymentId = payment.id,
                        merchant = payment.merchant,
                        amount = moneyFormatter.formatAbsolute(payment.amount),
                        cardLast4 = payment.cardLast4,
                        day = payment.date.day,
                        month = payment.date.month.number,
                        category = category.toLabel(),
                        isImported = isImported,
                        isSelected = isImported || isShareImported == (payment.id in toggled),
                        isShareImported = isShareImported,
                    )
                },
            )
        }
    }

    private fun toggle(paymentId: String) {
        val item = currentState.items.firstOrNull { it.paymentId == paymentId && !it.isImported } ?: return
        toggled = if (paymentId in toggled) toggled - paymentId else toggled + paymentId
        reduce {
            copy(items = items.map { if (it.paymentId == paymentId) it.copy(isSelected = !it.isSelected) else it })
        }
    }

    private fun import() {
        val state = currentState
        if (isImporting || !state.canImport) return
        val selected = state.items.filter { it.isSelected && !it.isImported }.mapTo(HashSet()) { it.paymentId }
        isImporting = true
        launchWithLoading {
            try {
                // The screen stays: the moved payments turn into "imported" rows, the snackbar says how many.
                importCardPayments(selected)
                    .onSuccess { count -> emit(ImportFromBankEffect.Imported(count)) }
                    .onError(::showError)
            } finally {
                isImporting = false
            }
        }
    }
}
