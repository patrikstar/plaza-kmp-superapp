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
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.NewExpense
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.take
import org.koin.core.annotation.InjectedParam

/**
 * The "Add expense" sheet (ADR-018): title, amount, payer, participants; split equally.
 *
 * The form is a snapshot of the group taken when the sheet opens (members, currency) — it doesn't follow later
 * changes of the group. Validation lives here (shared by all three clients); saving calls the repository directly
 * (no use case: there is no logic between the form and the repository, ADR-003) and closes the sheet with
 * `navigator.back()`, so the group screen below shows the new expense and balance through its own observation.
 *
 * If the group can't be loaded, the form keeps its skeleton (Save stays disabled) under the blocking load dialog
 * (Retry / Back); a missing group gets the blocking "not found" dialog (Back). Saving returns an `Outcome`: success
 * closes the sheet, a failure is an error dialog and the sheet stays open.
 *
 * Form input lives only in memory: it survives configuration changes (ViewModel), not process death. ADR-017 §5
 * left SavedStateHandle to the first form; ADR-018 defers it together with route restoration (ADR-016).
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
        // take(1): the form is a snapshot of the group, not an observation (see the class doc).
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
            // The button is disabled while invalid; if a client still sends Save, show every error.
            titleTouched = true
            amountTouched = true
            updateForm { this }
            return
        }
        isSaving = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.addExpense(GroupId(groupId), expense)
                    .onSuccess { navigator.back() }
                    .onError { error ->
                        // The group was deleted while the form was open: the same blocking dialog as on load.
                        if (error.code == CommonErrorCodes.NOT_FOUND) showNotFound() else showError(error)
                    }
            } finally {
                isSaving = false
                updateForm { this }
            }
        }
    }

    /** Applies [change] and recomputes errors and [AddExpenseUiState.canSave]. */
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
        val sorted = members.sortedWith(compareByDescending<Member> { it.isMe }.thenBy { it.name })
        return AddExpenseUiState(
            isLoading = false,
            currencyCode = group.currency.code,
            // Default: everybody shares, I paid — the most common case.
            members = sorted.map { ParticipantItem(it.id.value, it.name, it.isMe, isParticipant = true) },
            payerId = members.single { it.isMe }.id.value,
        )
    }
}
