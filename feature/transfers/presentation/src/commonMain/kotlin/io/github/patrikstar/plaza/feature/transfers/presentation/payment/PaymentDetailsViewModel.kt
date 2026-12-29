package io.github.patrikstar.plaza.feature.transfers.presentation.payment

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import io.github.patrikstar.plaza.feature.split.api.OpenSplit
import io.github.patrikstar.plaza.feature.split.api.SplitBankPaymentsSource
import io.github.patrikstar.plaza.feature.transfers.domain.Payment
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentId
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentStatus
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersRepository
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.number
import org.koin.core.annotation.InjectedParam

/** A payment and its live status (ADR-030): opened right after sending, and from the history. */
public class PaymentDetailsViewModel internal constructor(
    @InjectedParam private val paymentId: String,
    private val repository: TransfersRepository,
    myAccounts: AccountsSource,
    splitPayments: SplitBankPaymentsSource,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
    private val openSplit: OpenSplit,
) : MviViewModel<PaymentDetailsUiState, PaymentDetailsIntent, PaymentDetailsEffect>(PaymentDetailsUiState()) {

    private class Sources(
        val payment: Payment?,
        val accounts: List<BankAccount>,
        val inSplit: BankPaymentInSplit?,
    )

    private var payment: Payment? = null
    private var expense: BankPaymentInSplit.Expense? = null

    init {
        combine(
            repository.observePayment(PaymentId(paymentId)),
            myAccounts.observeAccounts(),
            myAccounts.observeClosedAccounts(),
            splitPayments.observeBankPayments(),
        ) { payment, open, closed, inSplit -> Sources(payment, open + closed, inSplit[paymentId]) }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { sources -> sources.payment?.let { show(it, sources) } ?: showNotFound() },
            )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: PaymentDetailsIntent) {
        when (intent) {
            PaymentDetailsIntent.DoneClicked -> navigator.back()
            PaymentDetailsIntent.SplitClicked -> split()
        }
    }

    private fun split() {
        val payment = payment ?: return
        val expense = expense
        when {
            expense != null -> openSplit.group(expense.groupId)
            currentState.canSplit -> openSplit.share(
                BankPayment(paymentId, payment.purpose ?: payment.recipientName, payment.amount),
            )
        }
    }

    private fun show(payment: Payment, sources: Sources) {
        val expense = sources.inSplit as? BankPaymentInSplit.Expense
        this.payment = payment
        this.expense = expense
        reduce {
            copy(
                isLoading = false,
                status = payment.statusUi(),
                amount = moneyFormatter.formatAbsolute(payment.amount),
                recipientName = payment.recipientName,
                recipientAccount = payment.recipientAccount.short,
                fromAccountName = sources.accounts.firstOrNull { it.id == payment.accountId }?.name.orEmpty(),
                purpose = payment.purpose,
                sentAt = payment.sentAt.toUi(),
                settledAt = payment.settledAt?.toUi(),
                // Money that may still come back isn't spent; a debt paid with it would count twice.
                canSplit = payment.status == PaymentStatus.Completed && sources.inSplit == null,
                splitGroupName = expense?.groupName,
            )
        }
    }
}

private fun Payment.statusUi(): PaymentStatusUi = when (status) {
    PaymentStatus.Pending -> if (isHeld) PaymentStatusUi.Held else PaymentStatusUi.Pending
    PaymentStatus.Completed -> PaymentStatusUi.Completed
    PaymentStatus.Rejected -> when (rejection) {
        PaymentRejection.AccountClosed, null -> PaymentStatusUi.RejectedAccountClosed
        PaymentRejection.Returned -> PaymentStatusUi.Returned
    }
}

internal fun LocalDateTime.toUi() = LocalTimeUi(year, month.number, day, hour, minute)
