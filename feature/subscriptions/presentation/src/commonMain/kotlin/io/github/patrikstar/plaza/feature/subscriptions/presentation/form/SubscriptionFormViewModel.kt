package io.github.patrikstar.plaza.feature.subscriptions.presentation.form

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.subscriptions.domain.ObservePayingCards
import io.github.patrikstar.plaza.feature.subscriptions.domain.PayingCard
import io.github.patrikstar.plaza.feature.subscriptions.domain.Subscription
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionDraft
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionId
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionRules
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionService
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsErrorCodes
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsRepository
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.feature.subscriptions.presentation.toDomain
import io.github.patrikstar.plaza.feature.subscriptions.presentation.toMark
import io.github.patrikstar.plaza.feature.subscriptions.presentation.toUi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.koin.core.annotation.InjectedParam

/** A new subscription, or changes to one of mine (ADR-052). */
public class SubscriptionFormViewModel internal constructor(
    @InjectedParam private val route: SubscriptionsRoute.Form,
    private val repository: SubscriptionsRepository,
    observeCards: ObservePayingCards,
    private val settings: AppSettingsSource,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<SubscriptionFormUiState, SubscriptionFormIntent, SubscriptionFormEffect>(
    SubscriptionFormUiState(
        isEditing = route.subscriptionId != null,
        currencies = SubscriptionRules.currencies.map { it.code },
    ),
) {
    /** The same for every try, so a subscription whose answer was lost isn't added twice. */
    private val id = SubscriptionId(route.subscriptionId ?: Uuid.random().toString())
    private var original = currentState.toContent()
    private var allCards: List<PayingCard>? = null
    private var showsErrors = false
    private var isWorking = false

    init {
        flow { emit(load()) }.observeScreenContent(
            onBack = { navigator.back() },
            onValue = { loaded ->
                if (loaded == null) {
                    showNotFound()
                } else {
                    val shown = loaded.withCards()
                    reduce { shown }
                    original = shown.toContent()
                }
            },
        )
        observeCards()
            // Everything else works without them.
            .catch { }
            .onEach(::showCards)
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: SubscriptionFormIntent) {
        when (intent) {
            is SubscriptionFormIntent.NameChanged -> change { copy(name = intent.name) }
            is SubscriptionFormIntent.AmountChanged -> change { copy(amount = intent.amount) }
            is SubscriptionFormIntent.CurrencySelected -> change {
                copy(currencyCode = intent.currencyCode).withCards()
            }
            is SubscriptionFormIntent.PeriodSelected -> change { copy(period = intent.period) }
            is SubscriptionFormIntent.FirstDaySelected ->
                change { copy(firstOn = LocalDate.fromEpochDays(intent.epochDay).toFormDate()) }
            is SubscriptionFormIntent.CategorySelected -> change { copy(category = intent.category) }
            is SubscriptionFormIntent.CardSelected -> change { copy(cardId = intent.cardId) }
            SubscriptionFormIntent.SaveClicked -> save()
            SubscriptionFormIntent.RemoveClicked ->
                showDialog(SubscriptionFormDialog.ConfirmRemove(original.name))
            SubscriptionFormIntent.RemoveConfirmed -> send { repository.remove(id) }
            SubscriptionFormIntent.BackClicked ->
                if (currentState.hasChanges) showDialog(SubscriptionFormDialog.ConfirmLeave) else navigator.back()
            SubscriptionFormIntent.LeaveConfirmed -> navigator.back()
        }
    }

    /** `null` if the subscription is gone, maybe removed on another device, or the service is. */
    private suspend fun load(): SubscriptionFormUiState? = when {
        route.subscriptionId != null ->
            repository.observeSubscriptions().first().firstOrNull { it.id == id }?.let(::existing)
        route.serviceId != null ->
            repository.observeServices().first().firstOrNull { it.id == route.serviceId }?.let { new(it) }
        else -> new(service = null)
    }

    private fun existing(subscription: Subscription) = currentState.copy(
        isLoading = false,
        mark = subscription.service?.toMark(),
        name = subscription.name,
        amount = AmountParser.toInput(subscription.price),
        currencyCode = subscription.price.currency.code,
        period = subscription.period.toUi(),
        firstOn = subscription.firstOn.toFormDate(),
        category = subscription.category.toUi(),
        cardId = subscription.cardId,
        problem = subscription.problemOn(today())?.toUi(),
    )

    private suspend fun new(service: SubscriptionService?): SubscriptionFormUiState {
        val currency = settings.settings.first().defaultCurrency
        return currentState.copy(
            isLoading = false,
            mark = service?.toMark(),
            name = service?.name ?: route.name,
            currencyCode = (
                SubscriptionRules.currencies.firstOrNull { it == currency }
                    ?: SubscriptionRules.currencies.first()
                ).code,
            firstOn = today().toFormDate(),
            category = service?.category?.toUi() ?: currentState.category,
        )
    }

    /** One that is gone meanwhile is no change of the user's. */
    private fun showCards(cards: List<PayingCard>) {
        allCards = cards
        if (currentState.isLoading) return
        val hadChanges = currentState.hasChanges
        reduce { withCards() }
        if (!hadChanges) original = currentState.toContent()
    }

    /** Only a card in the same currency can pay. */
    private fun SubscriptionFormUiState.withCards(): SubscriptionFormUiState {
        val cards = allCards?.filter { it.currency.code == currencyCode }?.map { CardItem(it.id, it.number, it.name) }
            ?: return this
        return copy(cards = cards, cardId = cardId?.takeIf { id -> cards.any { it.id == id } })
    }

    private fun change(transform: SubscriptionFormUiState.() -> SubscriptionFormUiState) = reduce {
        val changed = transform()
        val checked = if (showsErrors) changed.withErrors() else changed
        checked.copy(hasChanges = changed.toContent() != original)
    }

    private fun save() {
        showsErrors = true
        change { this }
        if (currentState.nameError != null || currentState.amountError != null) {
            emit(SubscriptionFormEffect.ScrollToTop)
        }
        val draft = currentState.toDraft() ?: return
        send { repository.save(id, draft) }
    }

    private fun send(request: suspend () -> Outcome<Unit>) {
        if (isWorking) return
        isWorking = true
        launchWithLoading {
            try {
                request()
                    // Also over the catalogue, which a new one was chosen from.
                    .onSuccess { navigator.navigate(SubscriptionsRoute.List) }
                    .onError { error ->
                        if (error.code == SubscriptionsErrorCodes.CARD_UNUSABLE) {
                            showDialog(SubscriptionFormDialog.CardUnusable)
                        } else {
                            showError(error)
                        }
                    }
            } finally {
                isWorking = false
            }
        }
    }

    /** `null` while something is missing or wrong. */
    private fun SubscriptionFormUiState.toDraft(): SubscriptionDraft? {
        if (nameError != null || isDateOutOfRange) return null
        return SubscriptionDraft(
            name = name.trim(),
            price = (parseAmount() as? AmountParseResult.Valid)?.money ?: return null,
            period = period.toDomain(),
            firstOn = LocalDate.fromEpochDays(firstOn?.epochDay ?: return null),
            category = category.toDomain(),
            serviceId = mark?.serviceId,
            cardId = cardId,
        )
    }
}

/** What the user fills in, to tell whether anything has changed. */
private data class FormContent(
    val name: String,
    val amount: String,
    val currencyCode: String,
    val period: Any,
    val firstOn: Long?,
    val category: Any,
    val cardId: String?,
)

private fun SubscriptionFormUiState.toContent() =
    FormContent(name, amount, currencyCode, period, firstOn?.epochDay, category, cardId)

private fun SubscriptionFormUiState.withErrors() = copy(
    nameError = when {
        name.isBlank() -> SubscriptionNameError.Required
        name.trim().length > SubscriptionRules.MAX_NAME_LENGTH -> SubscriptionNameError.TooLong
        else -> null
    },
    amountError = (parseAmount() as? AmountParseResult.Invalid)?.error,
    isDateOutOfRange = firstOn != null && firstOn.year !in SubscriptionRules.firstYears,
)

private fun SubscriptionFormUiState.parseAmount(): AmountParseResult {
    val parsed = AmountParser.parse(amount, SubscriptionRules.currencies.first { it.code == currencyCode })
    val isTooLarge =
        parsed is AmountParseResult.Valid && parsed.money.amountMinor > SubscriptionRules.MAX_AMOUNT_MINOR
    return if (isTooLarge) AmountParseResult.Invalid(AmountInputError.TooLarge) else parsed
}

private fun LocalDate.toFormDate() = FormDate(toEpochDays(), day, month.number, year)
