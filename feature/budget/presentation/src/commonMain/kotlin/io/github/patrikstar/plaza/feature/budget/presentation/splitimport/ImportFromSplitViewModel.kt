package io.github.patrikstar.plaza.feature.budget.presentation.splitimport

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.budget.domain.BudgetCategory
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.CategoryId
import io.github.patrikstar.plaza.feature.budget.domain.CategoryPreset
import io.github.patrikstar.plaza.feature.budget.domain.ImportSplitExpenses
import io.github.patrikstar.plaza.feature.budget.presentation.toOption
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.api.SplitGroupShares
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.combine
import org.koin.core.annotation.InjectedParam

/**
 * Picks Split expenses and moves my share of them into the budget (ADR-026). Follows both sides: an expense added
 * in Split, or imported meanwhile, shows up at once. The selection survives those updates.
 */
public class ImportFromSplitViewModel internal constructor(
    @InjectedParam private val groupId: String,
    split: SplitExpensesSource,
    repository: BudgetRepository,
    private val importSplitExpenses: ImportSplitExpenses,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ImportFromSplitUiState, ImportFromSplitIntent, ImportFromSplitEffect>(ImportFromSplitUiState()) {

    private class Sources(
        val group: SplitGroupShares?,
        val imported: Set<String>,
        val importedPayments: Set<String>,
        val currency: Currency,
        val categories: List<BudgetCategory>,
    )

    /** Those the user changed: what isn't in the budget in any way starts selected. */
    private var toggled = emptySet<String>()
    private var isImporting = false

    init {
        combine(
            split.observeMyShares(groupId),
            repository.observeImportedFromSplit(groupId),
            repository.observeImportedFromBank(),
            repository.observeCurrency(),
            repository.observeCategories(),
            ::Sources,
        )
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { sources -> if (sources.group == null) showNotFound() else show(sources, sources.group) },
            )
    }

    override fun onIntent(intent: ImportFromSplitIntent) {
        when (intent) {
            is ImportFromSplitIntent.ItemToggled -> toggle(intent.expenseId)
            is ImportFromSplitIntent.CategorySelected -> if (currentState.categories.any {
                    it.id == intent.categoryId
                }
            ) {
                reduce { copy(selectedCategoryId = intent.categoryId) }
            }
            ImportFromSplitIntent.ImportClicked -> import()
            ImportFromSplitIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(sources: Sources, group: SplitGroupShares) {
        reduce {
            copy(
                isLoading = false,
                groupName = group.group.name,
                groupCurrencyCode = group.group.currency.code,
                budgetCurrencyCode = sources.currency.code,
                items = group.shares.map { share ->
                    val isImported = share.expenseId in sources.imported
                    val isPaymentImported = share.bankPaymentId in sources.importedPayments
                    ImportItem(
                        expenseId = share.expenseId,
                        title = share.title,
                        myShare = moneyFormatter.formatAbsolute(share.myShare),
                        isImported = isImported,
                        isSelected = isImported || isPaymentImported == (share.expenseId in toggled),
                        isPaymentImported = isPaymentImported,
                    )
                },
                categories = sources.categories.map { it.toOption() },
                selectedCategoryId = selectedCategoryId?.takeIf { id -> sources.categories.any { it.id.value == id } }
                    ?: sources.categories.defaultForImport()?.id?.value,
            )
        }
    }

    private fun toggle(expenseId: String) {
        val item = currentState.items.firstOrNull { it.expenseId == expenseId && !it.isImported } ?: return
        toggled = if (expenseId in toggled) toggled - expenseId else toggled + expenseId
        reduce {
            copy(items = items.map { if (it.expenseId == expenseId) it.copy(isSelected = !it.isSelected) else it })
        }
    }

    private fun import() {
        val state = currentState
        val categoryId = state.selectedCategoryId
        if (isImporting || !state.canImport || categoryId == null) return
        val selected = state.items.filter { it.isSelected && !it.isImported }.mapTo(HashSet()) { it.expenseId }
        isImporting = true
        launchWithLoading {
            try {
                importSplitExpenses(ImportSplitExpenses.Params(groupId, selected, CategoryId(categoryId)))
                    // The screen stays: the moved expenses turn into "imported" rows, the snackbar says how many.
                    .onSuccess { count -> emit(ImportFromSplitEffect.Imported(count)) }
                    .onError(::showError)
            } finally {
                isImporting = false
            }
        }
    }

    /** "Other" fits a group's mix of expenses best; any category if the presets are gone. */
    private fun List<BudgetCategory>.defaultForImport(): BudgetCategory? =
        firstOrNull { it.preset == CategoryPreset.Other } ?: firstOrNull()
}
