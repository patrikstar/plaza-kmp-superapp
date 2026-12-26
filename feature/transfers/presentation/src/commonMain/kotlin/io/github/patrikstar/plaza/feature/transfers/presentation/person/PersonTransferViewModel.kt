package io.github.patrikstar.plaza.feature.transfers.presentation.person

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.transfers.api.FixedAmount
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferStatus
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.domain.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentConfirmation
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientAccount
import io.github.patrikstar.plaza.feature.transfers.domain.RecipientName
import io.github.patrikstar.plaza.feature.transfers.domain.TransferKey
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersRepository
import io.github.patrikstar.plaza.feature.transfers.presentation.send.PaymentCodeError
import io.github.patrikstar.plaza.feature.transfers.presentation.transfer.AccountOption
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

/**
 * Sends money to another user of Plaza, asks them for it, or pays what they asked for (ADR-047) or sell (ADR-050). It
 * closes once the bank has done it; what became of it shows wherever the transfer is shown. The keys are made once per sheet, so a double tap or
 * a retry after a lost answer does nothing twice.
 */
public class PersonTransferViewModel internal constructor(
    @InjectedParam private val target: PersonTransfer,
    myAccounts: AccountsSource,
    private val repository: TransfersRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<PersonTransferUiState, PersonTransferIntent, PersonTransferEffect>(
    PersonTransferUiState(personName = target.personName, purchase = target.held?.title),
) {
    private val paymentKey = TransferKey(target.held?.paymentId ?: Uuid.random().toString())
    private val requestKey = TransferKey(Uuid.random().toString())
    private var accounts: List<BankAccount> = emptyList()

    /** The amount there is no choice about. */
    private var asked: Money? = target.held?.amount?.toMoney()
    private var isRequestClosed = false

    /** What the person can receive; `null` until the server has told. */
    private var personCurrencies: Set<String>? = null

    /** What the bank said to the last try; another account or amount is another try. */
    private var refusal: PersonTransferError? = null
    private var isAccountChosen = false
    private var amountTouched = false

    /** Waits for its code: sent exactly as it was when the code was asked for. */
    private var toConfirm: PaymentRequest? = null
    private var isDone = false

    init {
        combine(myAccounts.observeAccounts(), observeRequest(), ::Pair).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { (accounts, request) ->
                if (target.requestId != null && request == null) showNotFound() else show(accounts, request)
            },
        )
        if (target.requestId == null && target.held == null) {
            viewModelScope.launch {
                learnPersonCurrencies().onError { error ->
                    // Any other failure waits: nothing was asked for yet, and this is asked again before sending.
                    if (error.code == ClientErrorCodes.NO_CONNECTION) showFailure(error)
                }
            }
        }
    }

    private fun observeRequest(): Flow<TransferSummary?> =
        target.requestId?.let { id -> repository.observeAll().map { it[TransferId(id)] } } ?: flowOf(null)

    override fun onIntent(intent: PersonTransferIntent) {
        when (intent) {
            is PersonTransferIntent.AccountSelected -> if (currentState.accounts.any { it.id == intent.accountId }) {
                isAccountChosen = true
                refusal = null
                updateForm { copy(accountId = intent.accountId) }
            }
            is PersonTransferIntent.AmountChanged -> if (asked == null) {
                amountTouched = true
                refusal = null
                updateForm { copy(amount = intent.amount) }
            }
            PersonTransferIntent.SendClicked -> if (currentState.canSend) withForm(::send)
            PersonTransferIntent.RequestClicked -> if (currentState.canRequest) {
                withForm { _, amount ->
                    request(amount)
                }
            }
            is PersonTransferIntent.CodeChanged -> enterCode(intent.code)
            PersonTransferIntent.NewCodeClicked -> toConfirm?.let { payment -> attempt { requestCode(payment) } }
            PersonTransferIntent.CloseClicked -> navigator.back()
        }
    }

    private fun show(accounts: List<BankAccount>, request: TransferSummary?) {
        // The sheet is on its way out: that the request is paid now is its own doing.
        if (isDone) return
        if (request != null) asked = request.amount
        isRequestClosed = request != null && request.status != TransferStatus.Open
        this.accounts = accounts.filter { it.currency == (asked?.currency ?: it.currency) }
        updateForm {
            copy(
                isLoading = false,
                askedAmount = asked?.let(moneyFormatter::formatAbsolute),
                amount = asked?.let(AmountParser::toInput) ?: amount,
                accounts = this@PersonTransferViewModel.accounts.map { it.toOption() },
            )
        }
    }

    /** Applies [change] and says what is wrong with the form now. */
    private fun updateForm(change: PersonTransferUiState.() -> PersonTransferUiState = { this }) {
        reduce(change)
        val account = accounts.firstOrNull { isAccountChosen && it.id.value == currentState.accountId }
            // One the person can receive on, as long as I haven't chosen.
            ?: accounts.firstOrNull { it.currency.code in personCurrencies.orEmpty() }
            ?: accounts.firstOrNull()
        val amount = account?.let { AmountParser.parse(currentState.amount, it.currency) }
        reduce {
            copy(
                accountId = account?.id?.value,
                currencyCode = account?.currency?.code ?: asked?.currency?.code.orEmpty(),
                amountError = (amount as? AmountParseResult.Invalid)?.error?.takeIf { amountTouched },
                error = when {
                    isRequestClosed -> PersonTransferError.RequestClosed
                    account == null && asked != null -> PersonTransferError.NoAccountInCurrency
                    account == null -> PersonTransferError.NoAccount
                    personCurrencies?.contains(account.currency.code) == false -> PersonTransferError.PersonCurrency
                    amount is AmountParseResult.Valid && amount.money > account.balance ->
                        PersonTransferError.InsufficientFunds
                    else -> refusal
                },
            )
        }
    }

    /** Goes on with the account and the amount, or shows what is wrong with the amount. */
    private fun withForm(action: suspend (BankAccount, Money) -> Unit) {
        amountTouched = true
        updateForm()
        val account = accounts.firstOrNull { it.id.value == currentState.accountId } ?: return
        val amount = (AmountParser.parse(currentState.amount, account.currency) as? AmountParseResult.Valid)?.money
            ?: return
        attempt {
            // Said before anything is sent, also when the sheet was opened offline.
            if (asked == null && personCurrencies == null) {
                learnPersonCurrencies().onError { error ->
                    showFailure(error)
                    return@attempt
                }
            }
            if (currentState.error != PersonTransferError.PersonCurrency) action(account, amount)
        }
    }

    private fun attempt(action: suspend () -> Unit) {
        if (currentState.isSending || isDone) return
        reduce { copy(isSending = true, isOffline = false) }
        launchWithLoading {
            try {
                action()
            } finally {
                reduce { copy(isSending = false) }
            }
        }
    }

    private suspend fun learnPersonCurrencies(): Outcome<Set<String>> =
        repository.personCurrencies(target.personId).onSuccess { currencies ->
            personCurrencies = currencies
            updateForm()
        }

    private suspend fun send(from: BankAccount, amount: Money) {
        val payment = PaymentRequest(
            key = paymentKey,
            from = from.id,
            recipientName = RecipientName.normalize(target.personName)
                ?: target.personName.take(RecipientName.MAX_LENGTH),
            recipientAccount = RecipientAccount.Person(target.personId),
            amount = amount,
            purpose = target.held?.title,
            requestId = target.requestId,
            heldFor = target.held?.heldFor,
            heldTerms = target.held?.heldTerms,
        )
        if (PaymentConfirmation.needsCode(amount)) requestCode(payment) else pay(payment)
    }

    private suspend fun request(amount: Money) {
        repository.requestMoney(MoneyRequest(requestKey, target.personId, amount))
            .onSuccess { close() }
            .onError(::showFailure)
    }

    private suspend fun requestCode(payment: PaymentRequest) {
        when (val code = repository.requestPaymentCode(payment)) {
            is Outcome.Success -> {
                toConfirm = payment
                reduce {
                    copy(isCodeStep = true, code = "", codeLength = code.value.length, codeError = null)
                }
            }
            is Outcome.Failure -> showFailure(code.error)
        }
    }

    private fun enterCode(code: String) {
        val payment = toConfirm ?: return
        if (!currentState.isCodeStep || currentState.isSending) return
        val digits = code.filter { it in '0'..'9' }.take(currentState.codeLength)
        reduce { copy(code = digits, codeError = null) }
        if (digits.length == currentState.codeLength) attempt { pay(payment.copy(code = digits)) }
    }

    private suspend fun pay(payment: PaymentRequest) {
        when (val paid = repository.sendPayment(payment)) {
            is Outcome.Success -> close()
            is Outcome.Failure ->
                // The bank asks for codes from a smaller amount than this version of the app knows.
                if (paid.error.code == TransfersErrorCodes.CODE_REQUIRED) {
                    requestCode(payment)
                } else {
                    showFailure(paid.error)
                }
        }
    }

    private fun close() {
        isDone = true
        navigator.back()
    }

    private fun showFailure(error: AppError) {
        when (error.code) {
            ClientErrorCodes.NO_CONNECTION -> reduce { copy(isOffline = true, code = "") }
            // An earlier try went through, but its answer was lost, and the form has changed since. A new key would do it
            // twice: what was done shows where the sheet was opened.
            TransfersErrorCodes.IDEMPOTENCY_CONFLICT -> close()
            TransfersErrorCodes.CODE_INVALID -> reduce { copy(code = "", codeError = PaymentCodeError.Invalid) }
            TransfersErrorCodes.CODE_EXPIRED -> reduce { copy(code = "", codeError = PaymentCodeError.Expired) }
            TransfersErrorCodes.INSUFFICIENT_FUNDS -> refuse(PersonTransferError.InsufficientFunds)
            TransfersErrorCodes.RECIPIENT_CURRENCY -> refuse(PersonTransferError.PersonCurrency)
            TransfersErrorCodes.REQUEST_CLOSED -> refuse(PersonTransferError.RequestClosed)
            TransfersErrorCodes.HOLD_REFUSED -> refuse(PersonTransferError.NotForSale)
            else -> showError(error)
        }
    }

    private fun refuse(error: PersonTransferError) {
        refusal = error
        toConfirm = null
        updateForm { copy(isCodeStep = false, code = "", codeError = null) }
    }

    private fun BankAccount.toOption() = AccountOption(
        id = id.value,
        name = name,
        balance = moneyFormatter.formatAbsolute(balance),
        currencyCode = currency.code,
    )
}

private fun FixedAmount.toMoney() = Money(minor, Currency(currencyCode, fractionDigits))
