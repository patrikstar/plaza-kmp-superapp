package io.github.patrikstar.plaza.feature.banking.presentation.card

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankCard
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.toFace
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

/**
 * A card's details (ADR-029): the number and CVV on request, hidden again after [REVEAL_DURATION]; freeze and unfreeze.
 * Leaving the screen clears this ViewModel, so the details are hidden the next time it opens.
 */
public class CardDetailsViewModel internal constructor(
    @InjectedParam private val cardId: String,
    private val repository: BankingRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<CardDetailsUiState, CardDetailsIntent, CardDetailsEffect>(CardDetailsUiState()) {

    private class Sources(val card: BankCard?, val accounts: List<BankAccount>)

    private var card: BankCard? = null
    private var hideJob: Job? = null
    private var isSaving = false

    init {
        combine(repository.observeCard(CardId(cardId)), repository.observeAccounts(), ::Sources)
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { sources -> sources.card?.let { show(it, sources.accounts) } ?: showNotFound() },
            )
    }

    override fun onIntent(intent: CardDetailsIntent) {
        when (intent) {
            CardDetailsIntent.RevealToggled -> if (currentState.isRevealed) hide() else reveal()
            CardDetailsIntent.FreezeToggled -> toggleFreeze()
            CardDetailsIntent.HistoryClicked -> card?.let {
                navigator.navigate(BankingRoute.AccountHistory(it.accountId.value))
            }
            CardDetailsIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(card: BankCard, accounts: List<BankAccount>) {
        this.card = card
        val account = accounts.firstOrNull { it.id == card.accountId }
        reduce {
            copy(
                isLoading = false,
                face = card.toFace(isRevealed),
                accountName = account?.name.orEmpty(),
                currencyCode = account?.balance?.currency?.code.orEmpty(),
                balance = account?.balance?.let(moneyFormatter::formatAbsolute).orEmpty(),
            )
        }
    }

    private fun reveal() {
        val card = card ?: return
        reduce { copy(isRevealed = true, face = card.toFace(isRevealed = true)) }
        hideJob?.cancel()
        hideJob = viewModelScope.launch {
            delay(REVEAL_DURATION)
            hide()
        }
    }

    private fun hide() {
        hideJob?.cancel()
        hideJob = null
        reduce { copy(isRevealed = false, face = card?.toFace(isRevealed = false)) }
    }

    private fun toggleFreeze() {
        val card = card ?: return
        if (isSaving) return
        isSaving = true
        val freeze = !card.isFrozen
        launchWithLoading {
            try {
                repository.setCardFrozen(card.id, freeze)
                    .onSuccess { emit(CardDetailsEffect.FreezeChanged(freeze)) }
                    .onError(::showError)
            } finally {
                isSaving = false
            }
        }
    }

    internal companion object {
        /** Long enough to type the number somewhere, short enough not to stay on a screen left open. */
        val REVEAL_DURATION: Duration = 30.seconds
    }
}
