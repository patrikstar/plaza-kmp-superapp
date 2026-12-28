package io.github.patrikstar.plaza.feature.accounts.presentation.cardpayment

import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.TransactionId
import io.github.patrikstar.plaza.feature.accounts.api.TransactionKind
import io.github.patrikstar.plaza.feature.accounts.domain.AccountsRepository
import io.github.patrikstar.plaza.feature.accounts.presentation.history.dayHeader
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import io.github.patrikstar.plaza.feature.split.api.OpenSplit
import io.github.patrikstar.plaza.feature.split.api.SplitBankPaymentsSource
import kotlinx.coroutines.flow.combine
import org.koin.core.annotation.InjectedParam

/** The sheet of a card payment, from which it can be split with a group (ADR-054). Split replaces the sheet. */
public class CardPaymentViewModel internal constructor(
    @InjectedParam private val transactionId: String,
    repository: AccountsRepository,
    splitPayments: SplitBankPaymentsSource,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
    private val openSplit: OpenSplit,
) : MviViewModel<CardPaymentUiState, CardPaymentIntent, CardPaymentEffect>(CardPaymentUiState()) {

    private var payment: BankPayment? = null
    private var expense: BankPaymentInSplit.Expense? = null

    init {
        combine(
            repository.observeTransaction(TransactionId(transactionId)),
            splitPayments.observeBankPayments(),
        ) { transaction, inSplit -> transaction to inSplit[transactionId] }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { (transaction, inSplit) ->
                    if (transaction == null || transaction.kind != TransactionKind.CardPayment) {
                        showNotFound()
                    } else {
                        show(transaction, inSplit as? BankPaymentInSplit.Expense)
                    }
                },
            )
    }

    override fun onIntent(intent: CardPaymentIntent) {
        when (intent) {
            CardPaymentIntent.SplitClicked -> split()
            CardPaymentIntent.CloseClicked -> navigator.back()
        }
    }

    private fun show(transaction: BankTransaction, expense: BankPaymentInSplit.Expense?) {
        // The ledger has money out as negative; a payment is what was spent.
        val spent = -transaction.amount
        payment = BankPayment(transactionId, transaction.title, spent)
        this.expense = expense
        reduce {
            CardPaymentUiState(
                isLoading = false,
                merchant = transaction.title,
                amount = moneyFormatter.formatAbsolute(spent),
                cardLast4 = transaction.cardLast4.orEmpty(),
                day = dayHeader(transaction.occurredAt.date, today()),
                hour = transaction.occurredAt.hour,
                minute = transaction.occurredAt.minute,
                splitGroupName = expense?.groupName,
            )
        }
    }

    private fun split() {
        val payment = payment ?: return
        navigator.back()
        expense?.let { openSplit.group(it.groupId) } ?: openSplit.share(payment)
    }
}
