package io.github.patrikstar.plaza.feature.split.presentation.addexpense

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.NewExpense
import io.github.patrikstar.plaza.feature.split.presentation.meFirstThenByName
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.take
import org.koin.core.annotation.InjectedParam

/**
 * The "Add expense" sheet (ADR-018). The form is a snapshot of the group taken when the sheet opens: it doesn't
 * follow later changes. Input doesn't survive process death yet: ADR-018 defers SavedStateHandle.
 */
public class AddExpenseViewModel internal constructor(
    @InjectedParam private val groupId: String,
    private val repository: GroupRepository,
    private val navigator: Navigator,
) : MviViewModel<AddExpenseUiState, AddExpenseIntent, AddExpenseEffect>(AddExpenseUiState()) {

    private var currency: Currency? = null
    private var titleTouched = false
    private var amountTouched = false
    private var isSaving = false

    init {
        repository.observeGroupDetails(GroupId(groupId)).take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { details ->
                if (details == null) {
                    showNotFound()
                } else {
                    currency = details.group.currency
                    updateForm { details.toInitialState() }
                }
            },
        )
    }

    override fun onIntent(intent: AddExpenseIntent) {
        when (intent) {
            is AddExpenseIntent.TitleChanged -> {
                titleTouched = true
                updateForm { copy(title = intent.title) }
            }
            is AddExpenseIntent.AmountChanged -> {
                amountTouched = true
                updateForm { copy(amount = intent.amount) }
            }
            is AddExpenseIntent.PayerSelected -> updateForm { copy(payerId = intent.memberId) }
            is AddExpenseIntent.ParticipantToggled -> updateForm {
                copy(
                    members = members.map { member ->
                        if (member.id == intent.memberId) member.copy(isParticipant = !member.isParticipant) else member
                    },
                )
            }
            AddExpenseIntent.SaveClicked -> save()
            AddExpenseIntent.CloseClicked -> navigator.back()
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
                repository.addExpense(GroupId(groupId), expense)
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

    /** Applies [change] and recomputes the errors and [AddExpenseUiState.canSave]. */
    private fun updateForm(change: AddExpenseUiState.() -> AddExpenseUiState) {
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

    private fun validExpenseOrNull(): NewExpense? {
        val form = currentState
        if (form.isLoading) return null
        val validation = form.validate()
        val amount = validation.amount ?: return null
        if (!validation.isValid) return null
        return NewExpense(
            title = form.title.trim(),
            amount = amount,
            paidBy = MemberId(form.payerId),
            participants = form.members.filter { it.isParticipant }.map { MemberId(it.id) },
        )
    }

    private fun AddExpenseUiState.validate(): Validation {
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

    private fun GroupDetails.toInitialState(): AddExpenseUiState {
        val sorted = activeMembers.sortedWith(meFirstThenByName)
        return AddExpenseUiState(
            isLoading = false,
            currencyCode = group.currency.code,
            // Default: everybody shares, I paid — the most common case.
            members = sorted.map { ParticipantItem(it.id.value, it.name, it.isMe, isParticipant = true) },
            payerId = members.single { it.isMe }.id.value,
        )
    }
}
