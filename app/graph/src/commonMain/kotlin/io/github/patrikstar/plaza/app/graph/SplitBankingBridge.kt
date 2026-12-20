package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.banking.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.FixedAmount
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.feature.split.presentation.navigation.PayThroughBanking
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitDebtPayment

/**
 * A Split debt paid through Banking (ADR-030). Neither feature knows the other: Split asks for a payment, Banking
 * sends it with an opaque reference and reports it back when the recipient's bank completes it, and only here the
 * reference means "this debt in this group".
 */
internal object SplitBankingBridge {
    private const val PREFIX = "split"
    private const val SEPARATOR = ':'

    /** Closes the settle-up sheet and opens Banking's send screen over the group, filled in. */
    fun payThroughBanking(navigator: Navigator): PayThroughBanking = PayThroughBanking { payment ->
        navigator.back()
        navigator.navigate(
            BankingRoute.SendMoney(
                recipientName = payment.toName,
                amount = FixedAmount(
                    minor = payment.amount.amountMinor,
                    currencyCode = payment.amount.currency.code,
                    fractionDigits = payment.amount.currency.fractionDigits,
                ),
                purpose = "Split · ${payment.groupName}",
                reference = reference(payment),
            ),
        )
    }

    /**
     * Records the settlement under the payment's id, so a payment reported twice settles once. A reference that isn't
     * Split's, or a group or member deleted meanwhile, has nothing left to do; any other failure asks again later.
     */
    fun settleDebts(groups: GroupRepository): CompletedPaymentHandler = CompletedPaymentHandler { payment ->
        val parts = payment.reference.split(SEPARATOR)
        if (parts.size != PARTS || parts[0] != PREFIX) return@CompletedPaymentHandler true
        val (_, groupId, fromId, toId) = parts
        val outcome = groups.settleUp(
            id = SettlementId(payment.paymentId),
            groupId = GroupId(groupId),
            from = MemberId(fromId),
            to = MemberId(toId),
            amount = payment.amount,
        )
        outcome is Outcome.Success || (outcome as Outcome.Failure).error.code == CommonErrorCodes.NOT_FOUND
    }

    /** `split:<group>:<from>:<to>`; Split's ids are UUIDs, without the separator. */
    fun reference(payment: SplitDebtPayment): String =
        listOf(PREFIX, payment.groupId, payment.fromMemberId, payment.toMemberId).joinToString(SEPARATOR.toString())

    private const val PARTS = 4
}
