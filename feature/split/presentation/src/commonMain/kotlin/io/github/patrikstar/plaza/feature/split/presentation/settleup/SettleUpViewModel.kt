package io.github.patrikstar.plaza.feature.split.presentation.settleup

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.presentation.details.toPersonUi
import io.github.patrikstar.plaza.feature.split.presentation.navigation.PayThroughBanking
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitDebtPayment
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.parseAmount
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.take
import org.koin.core.annotation.InjectedParam

/** Like the other sheets, a snapshot of the group taken when it opens (ADR-018). */
public class SettleUpViewModel internal constructor(
    @InjectedParam private val route: SplitRoute.SettleUp,
    private val repository: GroupRepository,
    private val payThroughBanking: PayThroughBanking,
    private val navigator: Navigator,
) : MviViewModel<SettleUpUiState, SettleUpIntent, SettleUpEffect>(SettleUpUiState()) {

    private val fromId = MemberId(route.fromId)
    private val toId = MemberId(route.toId)
    private var currency: Currency? = null
    private var groupName = ""
    private var toName = ""
    private var iPay = false
    private var amountTouched = false
    private var isSaving = false

    init {
        repository.observeGroupDetails(GroupId(route.groupId)).take(1).observeScreenContent(
            onBack = { navigator.back() },
            onValue = { details ->
                val hasBoth = details != null && listOf(fromId, toId).all { id -> details.members.any { it.id == id } }
                if (details == null || !hasBoth || fromId == toId) {
                    showNotFound()
                } else {
                    currency = details.group.currency
                    groupName = details.group.name
                    toName = details.member(toId).name
                    iPay = details.member(fromId).isMe
                    val suggested = details.suggestedAmount()
                    amountTouched = suggested != null
                    updateForm {
                        copy(
                            isLoading = false,
                            from = details.member(fromId).toPersonUi(),
                            to = details.member(toId).toPersonUi(),
                            amount = suggested?.let(AmountParser::toInput).orEmpty(),
                            currencyCode = details.group.currency.code,
                        )
                    }
                }
            },
        )
    }

    override fun onIntent(intent: SettleUpIntent) {
        when (intent) {
            is SettleUpIntent.AmountChanged -> {
                amountTouched = true
                updateForm { copy(amount = intent.amount) }
            }
            SettleUpIntent.SaveClicked -> save()
            SettleUpIntent.PayThroughBankingClicked -> payThroughBanking()
            SettleUpIntent.CloseClicked -> navigator.back()
        }
    }

    /** What [fromId] pays [toId] in the group's plan; `null` when the plan has no such transfer. */
    private fun GroupDetails.suggestedAmount(): Money? =
        suggestedTransfers().firstOrNull { it.from == fromId && it.to == toId }?.amount

    private fun save() {
        if (isSaving || currentState.isLoading) return
        val amount = parsedAmount()
        if (amount == null) {
            amountTouched = true
            updateForm { this }
            return
        }
        isSaving = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.settleUp(GroupId(route.groupId), fromId, toId, amount)
                    .onSuccess { navigator.back() }
                    .onError { error ->
                        val groupWasDeleted = error.code == CommonErrorCodes.NOT_FOUND
                        if (groupWasDeleted) showNotFound() else showError(error)
                    }
            } finally {
                isSaving = false
                updateForm { this }
            }
        }
    }

    /** Nothing is recorded here: the settlement follows the payment, once the recipient's bank completes it. */
    private fun payThroughBanking() {
        if (!iPay || isSaving || currentState.isLoading) return
        val amount = parsedAmount()
        if (amount == null) {
            amountTouched = true
            updateForm { this }
            return
        }
        payThroughBanking.open(
            SplitDebtPayment(
                groupId = route.groupId,
                groupName = groupName,
                fromMemberId = fromId.value,
                toMemberId = toId.value,
                toName = toName,
                amount = amount,
            ),
        )
    }

    private fun SettleUpUiState.parse(): AmountParseResult? = currency?.let { parseAmount(amount, it) }

    private fun parsedAmount(): Money? = (currentState.parse() as? AmountParseResult.Valid)?.money

    private fun updateForm(change: SettleUpUiState.() -> SettleUpUiState) {
        reduce {
            val form = change()
            val parsed = form.parse()
            form.copy(
                amountError = (parsed as? AmountParseResult.Invalid)?.error.takeIf { amountTouched },
                canSave = !form.isLoading && parsed is AmountParseResult.Valid && !isSaving,
                canPayThroughBanking = iPay && !form.isLoading && parsed is AmountParseResult.Valid && !isSaving,
            )
        }
    }
}
