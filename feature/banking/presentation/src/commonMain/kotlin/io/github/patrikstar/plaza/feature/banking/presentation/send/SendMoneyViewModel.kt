package io.github.patrikstar.plaza.feature.banking.presentation.send

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.PaymentConfirmation
import io.github.patrikstar.plaza.feature.banking.domain.PaymentId
import io.github.patrikstar.plaza.feature.banking.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.banking.domain.Recipient
import io.github.patrikstar.plaza.feature.banking.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.banking.domain.RecipientName
import io.github.patrikstar.plaza.feature.banking.domain.TransferKey
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.transfer.AccountOption
import io.github.patrikstar.plaza.feature.split.api.SplitPeopleSource
import io.github.patrikstar.plaza.feature.split.api.SplitPerson
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.combine
import org.koin.core.annotation.InjectedParam

/**
 * Sends money to another person (ADR-030). Accounts, kept recipients and Split's people follow their sources; what
 * the user typed stays. The idempotency key is made once per screen, so a double tap or a retry sends once.
 * Send leaves for the payment's details, where its status follows the recipient's bank.
 */
public class SendMoneyViewModel internal constructor(
    @InjectedParam private val route: BankingRoute.SendMoney,
    private val repository: BankingRepository,
    people: SplitPeopleSource,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<SendMoneyUiState, SendMoneyIntent, SendMoneyEffect>(SendMoneyUiState()) {

    private class Sources(
        val accounts: List<BankAccount>,
        val recipients: List<Recipient>,
        val people: List<SplitPerson>,
    )

    private val key = TransferKey(Uuid.random().toString())
    private val fixedMoney: Money? = route.amount?.let {
        Money(it.minor, Currency(it.currencyCode, it.fractionDigits))
    }
    private var accounts: List<BankAccount> = emptyList()
    private var recipients: List<Recipient> = emptyList()
    private var isPrefilled = false
    private var nameTouched = false
    private var accountTouched = false
    private var amountTouched = false

    /** What the review shows: sent exactly as reviewed. */
    private var reviewed: PaymentRequest? = null
    private var isSent = false

    init {
        combine(repository.observeAccounts(), repository.observeRecipients(), people.observePeople(), ::Sources)
            .observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
    }

    override fun onIntent(intent: SendMoneyIntent) {
        if (currentState.isSending) return
        when (intent) {
            is SendMoneyIntent.RecipientSelected -> recipients.firstOrNull { it.id.value == intent.recipientId }
                ?.let { recipient -> updateForm { copy(selectedRecipientId = recipient.id.value) } }
            is SendMoneyIntent.PersonSelected -> {
                nameTouched = true
                updateForm { copy(selectedRecipientId = null, name = intent.name) }
            }
            SendMoneyIntent.NewRecipientClicked -> updateForm { copy(selectedRecipientId = null) }
            is SendMoneyIntent.NameChanged -> {
                nameTouched = true
                updateForm { copy(name = intent.name) }
            }
            is SendMoneyIntent.AccountChanged -> {
                accountTouched = true
                updateForm { copy(account = intent.account) }
            }
            is SendMoneyIntent.SaveRecipientChanged -> reduce { copy(saveRecipient = intent.save) }
            is SendMoneyIntent.FromSelected -> if (currentState.accounts.any { it.id == intent.accountId }) {
                updateForm { copy(fromId = intent.accountId) }
            }
            is SendMoneyIntent.AmountChanged -> if (!currentState.isAmountFixed) {
                amountTouched = true
                updateForm { copy(amount = intent.amount) }
            }
            SendMoneyIntent.ContinueClicked -> review()
            SendMoneyIntent.SendClicked -> confirm()
            is SendMoneyIntent.CodeChanged -> enterCode(intent.code)
            SendMoneyIntent.NewCodeClicked -> requestCode()
            SendMoneyIntent.BackClicked -> back()
        }
    }

    private fun show(sources: Sources) {
        accounts = sources.accounts
        recipients = sources.recipients
        val currency = fixedMoney?.currency
        val usable = sources.accounts.filter { currency == null || it.currency == currency }
        reduce {
            copy(
                isLoading = false,
                accounts = usable.map { it.toOption() },
                recipients = sources.recipients.map { it.toOption() },
                people = sources.people.map { PersonOption(it.name, it.groupName) },
                // A kept recipient forgotten meanwhile: back to typing one in.
                selectedRecipientId = selectedRecipientId?.takeIf { id ->
                    sources.recipients.any { it.id.value == id }
                },
                fromId = fromId?.takeIf { id -> usable.any { it.id.value == id } } ?: usable.firstOrNull()?.id?.value,
            )
        }
        if (!isPrefilled) prefill(usable)
        updateForm { this }
    }

    /**
     * Once: what the route brings, from another mini-app or screen. A kept recipient is picked by the account when the
     * route has one: the same name may be another person.
     */
    private fun prefill(usable: List<BankAccount>) {
        isPrefilled = true
        val name = route.recipientName
        val account = route.recipientAccount?.let(RecipientAccount::parse)
        val kept = recipients.firstOrNull {
            if (account != null) it.account == account else it.name.equals(name, ignoreCase = true)
        }
        reduce {
            copy(
                selectedRecipientId = kept?.id?.value,
                name = if (kept == null) name.orEmpty() else "",
                account = if (kept == null) route.recipientAccount.orEmpty() else "",
                amount = fixedMoney?.let(AmountParser::toInput).orEmpty(),
                purpose = route.purpose,
                isAmountFixed = fixedMoney != null,
                fixedAmount = fixedMoney?.let(moneyFormatter::formatAbsolute),
                fromId = route.fromAccountId?.takeIf { id -> usable.any { it.id.value == id } } ?: fromId,
            )
        }
    }

    private fun updateForm(change: SendMoneyUiState.() -> SendMoneyUiState) {
        reduce(change)
        val state = currentState
        val from = accounts.firstOrNull { it.id.value == state.fromId }
        val amount = from?.let { AmountParser.parse(state.amount, it.currency) }
        reduce {
            copy(
                nameError = nameTouched && isNewRecipient && RecipientName.normalize(name) == null,
                accountError = accountError(state, from).takeIf { accountTouched },
                amountError = (amount as? AmountParseResult.Invalid)?.error?.takeIf { amountTouched },
                currencyCode = from?.currency?.code ?: fixedMoney?.currency?.code.orEmpty(),
                formError = when {
                    fixedMoney != null && this.accounts.isEmpty() -> SendError.NoAccountInCurrency
                    from != null && amount is AmountParseResult.Valid && amount.money > from.balance ->
                        SendError.InsufficientFunds
                    else -> null
                },
            )
        }
    }

    private fun accountError(state: SendMoneyUiState, from: BankAccount?): AccountInputError? {
        if (!state.isNewRecipient) return null
        if (state.account.isBlank()) return AccountInputError.Required
        val account = RecipientAccount.parse(state.account) ?: return AccountInputError.Invalid
        return AccountInputError.WrongCurrency.takeIf { from != null && !account.accepts(from.currency) }
    }

    /** Builds the request the review shows; with every error shown when something is missing. */
    private fun review() {
        nameTouched = true
        accountTouched = true
        amountTouched = true
        updateForm { this }
        val state = currentState
        val request = requestOrNull(state) ?: return
        val from = accounts.first { it.id == request.from }
        reviewed = request
        reduce {
            copy(
                step = SendStep.Review,
                review = PaymentReview(
                    recipientName = request.recipientName,
                    recipientAccount = request.recipientAccount.short,
                    fromAccountName = from.name,
                    amount = moneyFormatter.formatAbsolute(request.amount),
                    purpose = request.purpose,
                    needsCode = PaymentConfirmation.needsCode(request.amount),
                ),
            )
        }
    }

    private fun requestOrNull(state: SendMoneyUiState): PaymentRequest? {
        if (state.nameError || state.accountError != null || state.amountError != null || state.formError != null) {
            return null
        }
        val from = accounts.firstOrNull { it.id.value == state.fromId } ?: return null
        val amount = (AmountParser.parse(state.amount, from.currency) as? AmountParseResult.Valid)?.money ?: return null
        val kept = recipients.firstOrNull { it.id.value == state.selectedRecipientId }
        val name = kept?.name ?: RecipientName.normalize(state.name) ?: return null
        val account = kept?.account ?: RecipientAccount.parse(state.account) ?: return null
        return PaymentRequest(
            key = key,
            from = from.id,
            recipientName = name,
            recipientAccount = account,
            amount = amount,
            purpose = state.purpose,
            reference = route.reference,
            // Paying a kept recipient again moves them to the top.
            saveRecipient = kept != null || state.saveRecipient,
        )
    }

    private fun confirm() {
        val review = currentState.review ?: return
        if (currentState.step != SendStep.Review) return
        if (review.needsCode) requestCode() else send(code = null)
    }

    private fun requestCode() {
        val request = reviewed ?: return
        launchWithLoading {
            when (val code = repository.requestPaymentCode(request)) {
                is Outcome.Success -> reduce {
                    copy(
                        step = SendStep.Code,
                        code = "",
                        codeLength = code.value.length,
                        codeError = null,
                    )
                }
                is Outcome.Failure -> showSendError(code.error)
            }
        }
    }

    private fun enterCode(code: String) {
        val state = currentState
        if (state.step != SendStep.Code) return
        val digits = code.filter { it in '0'..'9' }.take(state.codeLength)
        reduce { copy(code = digits, codeError = null) }
        if (digits.length == state.codeLength) send(digits)
    }

    private fun send(code: String?) {
        val request = reviewed ?: return
        if (isSent) return
        reduce { copy(isSending = true) }
        launchWithLoading {
            try {
                when (val outcome = repository.sendPayment(request.copy(code = code))) {
                    is Outcome.Success -> openSent(outcome.value)
                    is Outcome.Failure -> showSendError(outcome.error)
                }
            } finally {
                reduce { copy(isSending = false) }
            }
        }
    }

    private fun openSent(id: PaymentId) {
        isSent = true
        navigator.back()
        navigator.navigate(BankingRoute.PaymentDetails(id.value))
    }

    private fun showSendError(error: AppError) {
        when (error.code) {
            // An earlier try went through, but its answer was lost, and the form has changed since. A new key would send
            // money twice: show the payment that was made.
            BankingErrorCodes.IDEMPOTENCY_CONFLICT -> openSent(PaymentId(key.value))
            BankingErrorCodes.CODE_INVALID -> reduce { copy(code = "", codeError = PaymentCodeError.Invalid) }
            BankingErrorCodes.CODE_EXPIRED -> reduce { copy(code = "", codeError = PaymentCodeError.Expired) }
            // The bank asks for codes from a smaller amount than this version of the app knows.
            BankingErrorCodes.CODE_REQUIRED -> requestCode()
            // The balance changed since the review (a transfer elsewhere): say so in the form.
            BankingErrorCodes.INSUFFICIENT_FUNDS -> backToForm(SendError.InsufficientFunds)
            BankingErrorCodes.RECIPIENT_NOT_FOUND -> backToForm(SendError.RecipientNotFound)
            BankingErrorCodes.RECIPIENT_CURRENCY -> backToForm(SendError.RecipientCurrency)
            BankingErrorCodes.SAME_ACCOUNT -> backToForm(SendError.SameAccount)
            else -> showError(error)
        }
    }

    private fun backToForm(error: SendError) {
        reduce { copy(step = SendStep.Form, review = null, code = "", codeError = null, formError = error) }
    }

    private fun back() {
        when (currentState.step) {
            SendStep.Form -> navigator.back()
            SendStep.Review -> reduce { copy(step = SendStep.Form, review = null) }
            SendStep.Code -> reduce { copy(step = SendStep.Review, code = "", codeError = null) }
        }
    }

    private fun BankAccount.toOption() = AccountOption(
        id = id.value,
        name = name,
        balance = moneyFormatter.formatAbsolute(balance),
        currencyCode = currency.code,
    )

    private fun Recipient.toOption() = RecipientOption(
        id = id.value,
        name = name,
        account = account.short,
        isCard = account is RecipientAccount.Card,
    )
}
