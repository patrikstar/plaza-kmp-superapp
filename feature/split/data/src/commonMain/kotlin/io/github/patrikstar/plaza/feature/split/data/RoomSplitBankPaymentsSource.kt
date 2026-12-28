package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import io.github.patrikstar.plaza.feature.split.api.SplitBankPaymentsSource
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal class RoomSplitBankPaymentsSource(private val dao: SplitDao) : SplitBankPaymentsSource {
    override fun observeBankPayments(): Flow<Map<String, BankPaymentInSplit>> =
        combine(dao.observeSettlementIds(), dao.observeBankPayments()) { settlementIds, expenses ->
            settlementIds.associateWith { BankPaymentInSplit.SettledDebt } +
                expenses.associate {
                    it.bankPaymentId to BankPaymentInSplit.Expense(it.groupId, it.groupName, it.expenseId)
                }
        }.distinctUntilChanged()
}
