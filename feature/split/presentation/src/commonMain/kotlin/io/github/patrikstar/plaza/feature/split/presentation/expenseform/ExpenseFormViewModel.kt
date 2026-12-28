package io.github.patrikstar.plaza.feature.split.presentation.expenseform

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.rates.api.ExchangeRateSource
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.feature.split.domain.shares
import io.github.patrikstar.plaza.feature.split.presentation.meFirstThenByName
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.map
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
    private val rates: ExchangeRateSource,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ExpenseFormUiState, ExpenseFormIntent, ExpenseFormEffect>(
    ExpenseFormUiState(isEditing = route is SplitRoute.EditExpense),
) {

    private val groupId = route.groupId
    private val payment: BankPayment? = (route as? SplitRoute.AddExpense)?.payment
    private val editedExpenseId: ExpenseId? = (route as? SplitRoute.EditExpense)?.let { ExpenseId(it.expenseId) }

    private var currency: Currency? = null
    private var meId: String = ""
    private var titleTouched = false
    private var amountTouched = false
    private var splitValuesTouched = false
    private var isSaving = false

    init {
        val content = repository.observeGroupDetails(GroupId(groupId)).take(1).map { details ->
            details to details?.let { payment?.inCurrency(it.group.currency) }
        }
        content.observeScreenContent(
            onBack = { navigator.back() },
            onValue = { (details, paid) ->
                val edited = editedExpenseId?.let { id -> details?.expenses?.firstOrNull { it.id == id } }
                when {
                    details == null -> showNotFound()
                    editedExpenseId != null && edited == null -> showNotFound()
                    else -> {
                        currency = details.group.currency
                        meId = details.members.single { it.isMe }.id.value
                        // An existing expense is valid already: its errors show at once if the user breaks it.
                        titleTouched = edited != null
                        amountTouched = edited != null
                        splitValuesTouched = edited != null
                        updateForm { details.toInitialState(edited).filledFrom(paid) }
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
                        when {
                            member.id != intent.memberId -> member
                            member.isParticipant -> member.copy(isParticipant = false)
                            else -> member.copy(isParticipant = true, value = member.value.ifEmpty { joiningValue() })
                        }
                    },
                )
            }
            is ExpenseFormIntent.SplitModeSelected -> selectSplitMode(intent.mode)
            is ExpenseFormIntent.SplitValueChanged -> {
                splitValuesTouched = true
                updateForm {
                    copy(members = members.map { if (it.id == intent.memberId) it.copy(value = intent.value) else it })
                }
            }
            ExpenseFormIntent.SaveClicked -> save()
            ExpenseFormIntent.CloseClicked -> navigator.back()
            ExpenseFormIntent.DeleteClicked -> if (editedExpenseId != null && !currentState.isLoading) {
                showDialog(ExpenseFormDialog.ConfirmDelete)
            }
            ExpenseFormIntent.DeleteConfirmed -> delete()
        }
    }

    /** A participant who joins a shares split starts with one share; amounts and percentages start empty. */
    private fun ExpenseFormUiState.joiningValue(): String = if (splitMode == SplitMode.Shares) "1" else ""

    /** Starts the new mode from an even split, so the user only adjusts it. */
    private fun selectSplitMode(mode: SplitMode) {
        if (mode == currentState.splitMode) return
        splitValuesTouched = false
        updateForm {
            val amount = currency?.let { (AmountParser.parse(amount, it) as? AmountParseResult.Valid)?.money }
            val participantIds = members.filter { it.isParticipant }.map { it.id }
            val values = participantIds.zip(SplitInput.initialValues(mode, amount, participantIds, meId)).toMap()
            copy(splitMode = mode, members = members.map { it.copy(value = values[it.id].orEmpty()) })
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
        splitValuesTouched = true
        revalidate()
    }

    private fun revalidate() = updateForm { this }

    /** Applies [change] and recomputes the errors and [ExpenseFormUiState.canSave]. */
    private fun updateForm(change: ExpenseFormUiState.() -> ExpenseFormUiState) {
        reduce {
            val form = change()
            val validation = form.validate()
            val split = validation.split
            val shares = if (validation.amount != null && split != null && form.splitMode != SplitMode.Exact) {
                split.shares(validation.amount, MemberId(form.payerId), MemberId(meId))
            } else {
                emptyMap()
            }
            form.copy(
                titleError = validation.titleError.takeIf { titleTouched },
                amountError = validation.amountError.takeIf { amountTouched },
                participantsError = validation.participantsError,
                members = form.members.map { member ->
                    member.copy(
                        valueError = validation.splitValueErrors[member.id].takeIf {
                            splitValuesTouched &&
                                member.isParticipant
                        },
                        share = shares[MemberId(member.id)]?.let(moneyFormatter::formatAbsolute),
                    )
                },
                splitRemainder = validation.splitRemainder?.let { remainder ->
                    when (form.splitMode) {
                        SplitMode.Percent ->
                            SplitRemainder.Percent(SplitInput.formatBasisPoints(remainder.units), remainder.isOver)
                        else -> SplitRemainder.Amount(
                            moneyFormatter.formatAbsolute(Money(remainder.units, validation.amount!!.currency)),
                            remainder.isOver,
                        )
                    }
                },
                canSave = !form.isLoading && validation.isValid && !isSaving,
            )
        }
    }

    private fun validExpenseOrNull(): ExpenseDraft? {
        val form = currentState
        if (form.isLoading) return null
        val validation = form.validate()
        val amount = validation.amount ?: return null
        val split = validation.split ?: return null
        if (!validation.isValid) return null
        return ExpenseDraft(
            title = form.title.trim(),
            amount = amount,
            paidBy = MemberId(form.payerId),
            split = split,
            bankPaymentId = payment?.id,
        )
    }

    private fun ExpenseFormUiState.validate(): Validation {
        val trimmedTitle = title.trim()
        val titleError = when {
            trimmedTitle.isEmpty() -> TitleError.Required
            trimmedTitle.length > titleMaxLength -> TitleError.TooLong
            else -> null
        }
        val currency = currency
        val parsed = currency?.let { AmountParser.parse(amount, it) }
        val amount = (parsed as? AmountParseResult.Valid)?.money
        val split = currency?.let { SplitInput.validate(splitMode, amount, members.filter { it.isParticipant }, it) }
        return Validation(
            titleError = titleError,
            amount = amount,
            amountError = (parsed as? AmountParseResult.Invalid)?.error,
            participantsError = ParticipantsError.NoneSelected.takeIf { members.none { it.isParticipant } },
            split = split?.split,
            splitValueErrors = split?.valueErrors.orEmpty(),
            splitRemainder = split?.remainder,
        )
    }

    private class Validation(
        val titleError: TitleError?,
        val amount: Money?,
        val amountError: AmountInputError?,
        val participantsError: ParticipantsError?,
        val split: Split?,
        val splitValueErrors: Map<String, SplitValueError>,
        val splitRemainder: SplitValidation.Remainder?,
    ) {
        val isValid: Boolean
            get() = titleError == null && amount != null && participantsError == null && split != null
    }

    /** A payment in the group's currency; [amount] is `null` when there is no rate, or nothing is left after converting. */
    private class PaidAmount(val payment: BankPayment, val amount: Money?, val conversion: PaymentConversion)

    private suspend fun BankPayment.inCurrency(currency: Currency): PaidAmount {
        if (amount.currency == currency) return PaidAmount(this, amount, PaymentConversion.NotNeeded)
        return when (val rate = rates.rate(amount.currency, currency)) {
            is Outcome.Success -> {
                val converted = rate.value.convert(amount).takeIf { it.isPositive }
                PaidAmount(this, converted, PaymentConversion.TodaysRate)
            }
            is Outcome.Failure -> PaidAmount(this, amount = null, PaymentConversion.NoRate)
        }
    }

    private fun ExpenseFormUiState.filledFrom(paid: PaidAmount?): ExpenseFormUiState = if (paid == null) {
        this
    } else {
        copy(
            title = paid.payment.title.trim().take(titleMaxLength),
            amount = paid.amount?.let(AmountParser::toInput).orEmpty(),
            bankPayment = BankPaymentUi(moneyFormatter.formatAbsolute(paid.payment.amount), paid.conversion),
        )
    }

    /** A new expense: everybody shares, I paid — the most common case. */
    private fun GroupDetails.toInitialState(edited: Expense?): ExpenseFormUiState {
        // Editing an old expense keeps the removed members who are in it, so saving doesn't drop them silently.
        val involved = edited?.let { it.participants.toSet() + it.paidBy }.orEmpty()
        val offered = members.filter { !it.isRemoved || it.id in involved }.sortedWith(meFirstThenByName)
        val (mode, values) = edited?.let { SplitInput.modeAndValues(it.split) } ?: (SplitMode.Equal to emptyMap())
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
                    value = values[member.id].orEmpty(),
                )
            },
            splitMode = mode,
            payerId = (edited?.paidBy ?: members.single { it.isMe }.id).value,
        )
    }
}
