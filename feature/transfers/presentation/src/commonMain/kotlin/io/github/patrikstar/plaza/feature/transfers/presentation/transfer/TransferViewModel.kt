package io.github.patrikstar.plaza.feature.transfers.presentation.transfer

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.accounts.api.AccountsRoute
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.domain.TransferBetweenAccounts
import io.github.patrikstar.plaza.feature.transfers.domain.TransferKey
import io.github.patrikstar.plaza.feature.transfers.domain.TransferQuote
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

/**
 * The transfer sheet (ADR-018, ADR-029). Accounts are a snapshot taken when the sheet opens. Every change of the
 * inputs asks for a new quote (converted at the server's rate when the currencies differ); Send moves exactly the quote on
 * screen. The idempotency key is made once per sheet, so a double tap or a retry can't send twice.
 */
public class TransferViewModel internal constructor(
    @InjectedParam private val route: TransfersRoute.BetweenAccounts,
    myAccounts: AccountsSource,
    private val transfer: TransferBetweenAccounts,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<TransferUiState, TransferIntent, TransferEffect>(TransferUiState()) {

    private val key = TransferKey(Uuid.random().toString())
    private var accounts: List<BankAccount> = emptyList()
    private var amountTouched = false
    private var quote: TransferQuote? = null
    private var quoteJob: Job? = null
    private var isSending = false

    /** A tap that arrives while the sheet is closing sends nothing more (the key would make it a no-op anyway). */
    private var isSent = false

    /** The source of the last try whose answer never came: the money may have moved. */
    private var unansweredFromId: String? = null

    init {
        // Also savings: money moves between them and the current accounts here only (ADR-055).
        combine(myAccounts.observeAccounts(), myAccounts.observeSavings()) { current, savings ->
            current + savings.map { it.account }
        }.take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = ::show,
        )
    }

    override fun onIntent(intent: TransferIntent) {
        when (intent) {
            is TransferIntent.FromSelected -> if (accounts.any { it.id.value == intent.accountId }) {
                updateForm {
                    val to = toId.takeIf { it != intent.accountId } ?: likelyTarget(intent.accountId)
                    copy(fromId = intent.accountId, toId = to)
                }
            }
            is TransferIntent.ToSelected -> if (intent.accountId != currentState.fromId &&
                accounts.any { it.id.value == intent.accountId }
            ) {
                updateForm { copy(toId = intent.accountId) }
            }
            is TransferIntent.AmountChanged -> {
                amountTouched = true
                updateForm { copy(amount = intent.amount) }
            }
            TransferIntent.SendClicked -> send()
            TransferIntent.CloseClicked -> navigator.back()
        }
    }

    private fun show(accounts: List<BankAccount>) {
        this.accounts = accounts
        val from = route.fromAccountId?.takeIf { id -> accounts.any { it.id.value == id } }
            ?: accounts.firstOrNull()?.id?.value
        updateForm {
            copy(
                isLoading = false,
                accounts = accounts.map { it.toOption(moneyFormatter) },
                fromId = from,
                toId = from?.let(::likelyTarget),
            )
        }
    }

    /** Savings and the current account in the same currency are for each other; otherwise the first of the others. */
    private fun likelyTarget(fromId: String): String? {
        val from = accounts.firstOrNull { it.id.value == fromId }
        val others = accounts - setOfNotNull(from)
        val pair = others.firstOrNull { it.currency == from?.currency && it.kind != from.kind }
        return (pair ?: others.firstOrNull())?.id?.value
    }

    /** Applies [change], shows the amount's error if the user may see it, and asks for a quote when it is valid. */
    private fun updateForm(change: TransferUiState.() -> TransferUiState) {
        reduce(change)
        quoteJob?.cancel()
        quote = null
        val state = currentState
        val from = accounts.firstOrNull { it.id.value == state.fromId }
        val to = accounts.firstOrNull { it.id.value == state.toId }
        val parsed = from?.let { AmountParser.parse(state.amount, it.currency) }
        reduce {
            copy(
                currencyCode = from?.currency?.code.orEmpty(),
                amountError = (parsed as? AmountParseResult.Invalid)?.error?.takeIf { amountTouched },
                receive = null,
                rate = null,
                isRateChanged = false,
                error = null,
                isQuoting = false,
                canSend = false,
            )
        }
        val amount = (parsed as? AmountParseResult.Valid)?.money ?: return
        if (to == null) return
        reduce { copy(isQuoting = true) }
        quoteJob = viewModelScope.launch {
            val outcome = transfer.quote(from, to, amount)
            reduce { copy(isQuoting = false) }
            when (outcome) {
                is Outcome.Success -> showQuote(outcome.value)
                is Outcome.Failure -> showQuoteError(outcome.error)
            }
        }
    }

    private fun showQuote(quote: TransferQuote) {
        this.quote = quote
        reduce {
            copy(
                receive = moneyFormatter.formatAbsolute(quote.credit),
                rate = quote.rate?.let { "1 ${it.from.code} = ${it.toPlainString()} ${it.to.code}" },
                canSend = true,
            )
        }
    }

    /** The form's own errors, or a rate that couldn't be loaded: the only other way a valid quote fails. */
    private fun showQuoteError(error: AppError) {
        reduce { copy(error = error.toFormError() ?: TransferError.RateUnavailable) }
    }

    private fun send() {
        val state = currentState
        val quote = quote
        val from = state.fromId
        val to = state.toId
        if (isSending || isSent || !state.canSend || quote == null || from == null || to == null) return
        isSending = true
        launchWithLoading {
            try {
                val fromAccount = accounts.first { it.id.value == from }
                val toAccount = accounts.first { it.id.value == to }
                transfer.send(key, fromAccount.id, toAccount.id, quote)
                    .onSuccess {
                        isSent = true
                        navigator.back()
                    }
                    .onError { error ->
                        // The balance changed since the sheet opened (a transfer elsewhere): say so in the form.
                        val formError = error.toFormError()
                        when {
                            error.code == TransfersErrorCodes.RATE_CHANGED -> showNewRate()
                            formError != null -> reduce { copy(error = formError, canSend = false) }
                            error.code == TransfersErrorCodes.IDEMPOTENCY_CONFLICT ->
                                openMade(unansweredFromId ?: from)
                            else -> {
                                unansweredFromId = from
                                showError(error)
                            }
                        }
                    }
            } finally {
                isSending = false
            }
        }
    }

    /**
     * An earlier try went through, but its answer was lost, and the form has changed since. A new key would move money
     * twice: show the transfer that was made, the newest in the history of [fromId].
     */
    private fun openMade(fromId: String) {
        isSent = true
        navigator.back()
        navigator.navigate(AccountsRoute.AccountHistory(fromId))
    }

    /** Never sends by itself: another amount would arrive than the one the user agreed to. */
    private fun showNewRate() {
        updateForm { this }
        reduce { copy(isRateChanged = true) }
    }

    private fun AppError.toFormError(): TransferError? = when (code) {
        TransfersErrorCodes.INSUFFICIENT_FUNDS -> TransferError.InsufficientFunds
        TransfersErrorCodes.AMOUNT_TOO_SMALL -> TransferError.AmountTooSmall
        else -> null
    }
}
