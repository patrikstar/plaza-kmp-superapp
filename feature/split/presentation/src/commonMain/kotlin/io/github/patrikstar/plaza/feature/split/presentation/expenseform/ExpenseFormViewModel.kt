package io.github.patrikstar.plaza.feature.split.presentation.expenseform

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.presentation.meFirstThenByName
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.take
import org.koin.core.annotation.InjectedParam

/**
 * The expense sheet (ADR-018, ADR-020): adds an expense ([SplitRoute.AddExpense]) or edits and deletes one
 * ([SplitRoute.EditExpense]). The form is a snapshot of the group taken when the sheet opens: it doesn't follow later
 * changes. Input doesn't survive process death yet: ADR-018 defers SavedStateHandle.
 */
public class ExpenseFormViewModel internal constructor(
    @InjectedParam private val route: SplitRoute.ExpenseForm,
    private val repository: GroupRepository,
    private val navigator: Navigator,
) : MviViewModel<ExpenseFormUiState, ExpenseFormIntent, ExpenseFormEffect>(
    ExpenseFormUiState(isEditing = route is SplitRoute.EditExpense),
) {

    private val groupId = route.groupId
    private val editedExpenseId: ExpenseId? = (route as? SplitRoute.EditExpense)?.let { ExpenseId(it.expenseId) }

    private var currency: Currency? = null
    private var titleTouched = false
    private var amountTouched = false
    private var isSaving = false

    init {
        repository.observeGroupDetails(GroupId(groupId)).take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { details ->
                val edited = editedExpenseId?.let { id -> details?.expenses?.firstOrNull { it.id == id } }
                when {
                    details == null -> showNotFound()
                    editedExpenseId != null && edited == null -> showNotFound()
                    else -> {
                        currency = details.group.currency
                        // An existing expense is valid already: its errors show at once if the user breaks it.
                        titleTouched = edited != null
                        amountTouched = edited != null
                        updateForm { details.toInitialState(edited) }
                    }
                }
            },
        )
    }

    override fun onIntent(intent: ExpenseFormIntent) {
        when (intent) {
            is ExpenseFormIntent.TitleChanged -> {
                titleTouched = true
                updateForm { copy(title = intent.title) }
            }
            is ExpenseFormIntent.AmountChanged -> {
                amountTouched = true
                updateForm { copy(amount = intent.amount) }
            }
            is ExpenseFormIntent.PayerSelected -> updateForm { copy(payerId = intent.memberId) }
            is ExpenseFormIntent.ParticipantToggled -> updateForm {
                copy(
                    members = members.map { member ->
                        if (member.id == intent.memberId) member.copy(isParticipant = !member.isParticipant) else member
                    },
                )
            }
            ExpenseFormIntent.SaveClicked -> save()
            ExpenseFormIntent.CloseClicked -> navigator.back()
            ExpenseFormIntent.DeleteClicked -> if (editedExpenseId != null && !currentState.isLoading) {
                showDialog(ExpenseFormDialog.ConfirmDelete)
            }
            ExpenseFormIntent.DeleteConfirmed -> delete()
        }
    }

    private fun save() {
        if (isSaving) return
        val expense = validExpenseOrNull()
        if (expense == null) {
            showAllErrors()
            return
        }
        isSaving = true
        revalidate()
        launchWithLoading {
            try {
                val outcome = if (editedExpenseId == null) {
                    repository.addExpense(GroupId(groupId), expense)
                } else {
                    repository.updateExpense(GroupId(groupId), editedExpenseId, expense)
                }
                outcome
                    .onSuccess { navigator.back() }
                    .onError { error ->
                        val groupWasDeleted = error.code == CommonErrorCodes.NOT_FOUND
                        if (groupWasDeleted) showNotFound() else showError(error)
                    }
            } finally {
                isSaving = false
                revalidate()
            }
        }
    }

    private fun delete() {
        val expenseId = editedExpenseId ?: return
        dismiss<ExpenseFormDialog.ConfirmDelete>()
        if (isSaving) return
        isSaving = true
        revalidate()
        launchWithLoading {
            try {
                repository.deleteExpense(GroupId(groupId), expenseId)
                    .onSuccess { navigator.back() }
                    .onError { error ->
                        val groupWasDeleted = error.code == CommonErrorCodes.NOT_FOUND
                        if (groupWasDeleted) showNotFound() else showError(error)
                    }
            } finally {
                isSaving = false
                revalidate()
            }
        }
    }

    /** Save is disabled while the form is invalid, but a client may still send it. */
    private fun showAllErrors() {
        titleTouched = true
        amountTouched = true
        revalidate()
    }

    private fun revalidate() = updateForm { this }

    /** Applies [change] and recomputes the errors and [ExpenseFormUiState.canSave]. */
    private fun updateForm(change: ExpenseFormUiState.() -> ExpenseFormUiState) {
        reduce {
            val form = change()
            val validation = form.validate()
            form.copy(
                titleError = validation.titleError.takeIf { titleTouched },
                amountError = validation.amountError.takeIf { amountTouched },
                participantsError = validation.participantsError,
                canSave = !form.isLoading && validation.isValid && !isSaving,
            )
        }
    }

    private fun validExpenseOrNull(): ExpenseDraft? {
        val form = currentState
        if (form.isLoading) return null
        val validation = form.validate()
        val amount = validation.amount ?: return null
        if (!validation.isValid) return null
        return ExpenseDraft(
            title = form.title.trim(),
            amount = amount,
            paidBy = MemberId(form.payerId),
            participants = form.members.filter { it.isParticipant }.map { MemberId(it.id) },
        )
    }

    private fun ExpenseFormUiState.validate(): Validation {
        val trimmedTitle = title.trim()
        val titleError = when {
            trimmedTitle.isEmpty() -> TitleError.Required
            trimmedTitle.length > titleMaxLength -> TitleError.TooLong
            else -> null
        }
        val parsed = currency?.let { AmountParser.parse(amount, it) }
        return Validation(
            titleError = titleError,
            amount = (parsed as? AmountParseResult.Valid)?.money,
            amountError = (parsed as? AmountParseResult.Invalid)?.error,
            participantsError = ParticipantsError.NoneSelected.takeIf { members.none { it.isParticipant } },
        )
    }

    private class Validation(
        val titleError: TitleError?,
        val amount: Money?,
        val amountError: AmountInputError?,
        val participantsError: ParticipantsError?,
    ) {
        val isValid: Boolean get() = titleError == null && amount != null && participantsError == null
    }

    /** A new expense: everybody shares, I paid — the most common case. */
    private fun GroupDetails.toInitialState(edited: Expense?): ExpenseFormUiState {
        // Editing an old expense keeps the removed members who are in it, so saving doesn't drop them silently.
        val involved = edited?.let { it.participants.toSet() + it.paidBy }.orEmpty()
        val offered = members.filter { !it.isRemoved || it.id in involved }.sortedWith(meFirstThenByName)
        return ExpenseFormUiState(
            isLoading = false,
            isEditing = edited != null,
            title = edited?.title.orEmpty(),
            amount = edited?.amount?.let(AmountParser::toInput).orEmpty(),
            currencyCode = group.currency.code,
            members = offered.map { member ->
                ParticipantItem(
                    id = member.id.value,
                    name = member.name,
                    isMe = member.isMe,
                    isParticipant = edited == null || member.id in edited.participants,
                )
            },
            payerId = (edited?.paidBy ?: members.single { it.isMe }.id).value,
        )
    }
}
