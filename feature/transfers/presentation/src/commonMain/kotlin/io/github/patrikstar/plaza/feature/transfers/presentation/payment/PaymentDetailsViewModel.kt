package io.github.patrikstar.plaza.feature.transfers.presentation.payment

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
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
    repository: TransfersRepository,
    myAccounts: AccountsSource,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<PaymentDetailsUiState, PaymentDetailsIntent, PaymentDetailsEffect>(PaymentDetailsUiState()) {

    private class Sources(val payment: Payment?, val accounts: List<BankAccount>)

    init {
        combine(
            repository.observePayment(PaymentId(paymentId)),
            myAccounts.observeAccounts(),
            myAccounts.observeClosedAccounts(),
        ) { payment, open, closed -> Sources(payment, open + closed) }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { sources -> sources.payment?.let { show(it, sources.accounts) } ?: showNotFound() },
            )
    }

    override fun onIntent(intent: PaymentDetailsIntent) {
        when (intent) {
            PaymentDetailsIntent.DoneClicked -> navigator.back()
        }
    }

    private fun show(payment: Payment, accounts: List<BankAccount>) {
        reduce {
            copy(
                isLoading = false,
                status = payment.statusUi(),
                amount = moneyFormatter.formatAbsolute(payment.amount),
                recipientName = payment.recipientName,
                recipientAccount = payment.recipientAccount.short,
                fromAccountName = accounts.firstOrNull { it.id == payment.accountId }?.name.orEmpty(),
                purpose = payment.purpose,
                sentAt = payment.sentAt.toUi(),
                settledAt = payment.settledAt?.toUi(),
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
