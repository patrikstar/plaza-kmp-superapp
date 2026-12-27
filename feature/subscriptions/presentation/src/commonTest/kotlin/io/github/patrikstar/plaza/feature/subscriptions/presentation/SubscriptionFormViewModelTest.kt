package io.github.patrikstar.plaza.feature.subscriptions.presentation

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.subscriptions.domain.BillingPeriod
import io.github.patrikstar.plaza.feature.subscriptions.domain.Charge
import io.github.patrikstar.plaza.feature.subscriptions.domain.ChargeProblem
import io.github.patrikstar.plaza.feature.subscriptions.domain.ChargeStatus
import io.github.patrikstar.plaza.feature.subscriptions.domain.ObservePayingCards
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionCategory
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionDraft
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionId
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsErrorCodes
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormDialog
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormEffect
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormIntent
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionNameError
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class SubscriptionFormViewModelTest : MainDispatcherTest() {
    private val repository = FakeSubscriptionsRepository(
        subscription("Gym", inDays = 3, price = uah(950_00), period = BillingPeriod.Year),
    )
    private val accounts = FakeAccounts(card("hryvnias", Currency.UAH), card("euros", Currency.EUR))
    private val navigator = Navigator(Home).apply {
        navigate(SubscriptionsRoute.List)
        navigate(SubscriptionsRoute.Services)
    }

    private fun viewModel(
        route: SubscriptionsRoute.Form,
        currency: Currency = Currency.UAH,
    ): SubscriptionFormViewModel {
        navigator.navigate(route)
        return SubscriptionFormViewModel(
            route,
            repository,
            ObservePayingCards(accounts),
            FakeSettings(currency),
            fixedToday,
            navigator,
        )
    }

    @Test
    fun aServiceNeedsOnlyThePrice() {
        val viewModel = viewModel(SubscriptionsRoute.Form(serviceId = "netflix"), Currency.EUR)
        viewModel.onIntent(SubscriptionFormIntent.AmountChanged("9,99"))
        viewModel.onIntent(SubscriptionFormIntent.SaveClicked)

        assertEquals(
            SubscriptionDraft(
                name = "Netflix",
                price = Money(9_99, Currency.EUR),
                period = BillingPeriod.Month,
                firstOn = today,
                category = SubscriptionCategory.Entertainment,
                serviceId = "netflix",
            ),
            repository.saved.single().second,
        )
        assertEquals(listOf(Home, SubscriptionsRoute.List), navigator.backStack.value)
    }

    @Test
    fun anExistingOneIsChanged() {
        val viewModel = viewModel(SubscriptionsRoute.Form(subscriptionId = "Gym"))
        assertEquals(
            "950" to BillingPeriodUi.Year,
            viewModel.state.value.let {
                it.amount.substringBefore('.') to
                    it.period
            },
        )

        viewModel.onIntent(SubscriptionFormIntent.PeriodSelected(BillingPeriodUi.Quarter))
        viewModel.onIntent(SubscriptionFormIntent.FirstDaySelected(LocalDate(2027, 1, 31).toEpochDays()))
        viewModel.onIntent(SubscriptionFormIntent.SaveClicked)

        val (id, draft) = repository.saved.single()
        assertEquals(SubscriptionId("Gym"), id)
        assertEquals(BillingPeriod.Quarter to LocalDate(2027, 1, 31), draft.period to draft.firstOn)
        assertEquals(uah(950_00), draft.price)
    }

    @Test
    fun errorsShowFromTheFirstTryAndFollowTheTyping() = runTest {
        val viewModel = viewModel(SubscriptionsRoute.Form())
        assertNull(viewModel.state.value.nameError)

        viewModel.effects.test {
            viewModel.onIntent(SubscriptionFormIntent.SaveClicked)
            assertEquals(SubscriptionFormEffect.ScrollToTop, awaitItem())
        }
        assertEquals(SubscriptionNameError.Required, viewModel.state.value.nameError)
        assertEquals(AmountInputError.Required, viewModel.state.value.amountError)

        viewModel.onIntent(SubscriptionFormIntent.NameChanged("x".repeat(61)))
        assertEquals(SubscriptionNameError.TooLong, viewModel.state.value.nameError)
        viewModel.onIntent(SubscriptionFormIntent.AmountChanged("1000001"))
        assertEquals(AmountInputError.TooLarge, viewModel.state.value.amountError)
        viewModel.onIntent(SubscriptionFormIntent.NameChanged("Gym"))
        viewModel.onIntent(SubscriptionFormIntent.AmountChanged("10"))
        viewModel.onIntent(SubscriptionFormIntent.FirstDaySelected(LocalDate(1999, 12, 31).toEpochDays()))
        assertTrue(viewModel.state.value.isDateOutOfRange)

        viewModel.onIntent(SubscriptionFormIntent.SaveClicked)
        assertEquals(emptyList(), repository.saved)
    }

    @Test
    fun asksBeforeChangesAreLost() {
        val viewModel = viewModel(SubscriptionsRoute.Form(name = "Gym"))
        assertFalse(viewModel.state.value.hasChanges, "What it starts with is no change")

        viewModel.onIntent(SubscriptionFormIntent.NameChanged("Gym 2"))
        viewModel.onIntent(SubscriptionFormIntent.BackClicked)
        assertEquals<ScreenDialog?>(SubscriptionFormDialog.ConfirmLeave, viewModel.overlays.value.dialog)

        viewModel.onIntent(SubscriptionFormIntent.LeaveConfirmed)
        assertEquals(SubscriptionsRoute.Services, navigator.current)
    }

    @Test
    fun removingAsksFirst() {
        val viewModel = viewModel(SubscriptionsRoute.Form(subscriptionId = "Gym"))
        viewModel.onIntent(SubscriptionFormIntent.RemoveClicked)
        assertIs<SubscriptionFormDialog.ConfirmRemove>(viewModel.overlays.value.dialog)
        assertEquals(emptyList(), repository.removed)

        viewModel.onIntent(SubscriptionFormIntent.RemoveConfirmed)
        assertEquals(listOf(SubscriptionId("Gym")), repository.removed)
        assertEquals(SubscriptionsRoute.List, navigator.current)
    }

    @Test
    fun onlyACardInTheSameCurrencyPays() {
        val viewModel = viewModel(SubscriptionsRoute.Form(serviceId = "strava"))
        assertEquals(listOf("hryvnias"), viewModel.state.value.cards?.map { it.id })
        viewModel.onIntent(SubscriptionFormIntent.CardSelected("hryvnias"))

        viewModel.onIntent(SubscriptionFormIntent.CurrencySelected("EUR"))
        assertEquals(listOf("euros"), viewModel.state.value.cards?.map { it.id })
        assertNull(viewModel.state.value.cardId)

        viewModel.onIntent(SubscriptionFormIntent.CardSelected("euros"))
        viewModel.onIntent(SubscriptionFormIntent.AmountChanged("10"))
        viewModel.onIntent(SubscriptionFormIntent.SaveClicked)
        assertEquals("euros", repository.saved.single().second.cardId)
    }

    @Test
    fun aCardThatIsGoneIsNotAChange() {
        val charge = Charge(today, ChargeStatus.Failed, ChargeProblem.CardFrozen)
        repository.subscriptions.value =
            listOf(subscription("Gym", inDays = 0).copy(cardId = "hryvnias", charge = charge))
        val viewModel = viewModel(SubscriptionsRoute.Form(subscriptionId = "Gym"))
        assertEquals("hryvnias", viewModel.state.value.cardId)
        assertEquals(ProblemUi(ProblemReasonUi.CardFrozen, isRetried = true), viewModel.state.value.problem)

        accounts.cards.value = emptyList()
        assertNull(viewModel.state.value.cardId)
        assertFalse(viewModel.state.value.hasChanges)
    }

    @Test
    fun aRefusedCardIsSaidSo() {
        repository.error = AppError(SubscriptionsErrorCodes.CARD_UNUSABLE)
        val viewModel = viewModel(SubscriptionsRoute.Form(serviceId = "strava"))
        viewModel.onIntent(SubscriptionFormIntent.AmountChanged("10"))
        viewModel.onIntent(SubscriptionFormIntent.SaveClicked)

        assertEquals<ScreenDialog?>(SubscriptionFormDialog.CardUnusable, viewModel.overlays.value.dialog)
    }

    /** The answer may be lost after the server has saved it: the second try must not add another. */
    @Test
    fun everyTryHasTheSameId() {
        repository.error = AppError(ClientErrorCodes.NO_CONNECTION)
        val route = SubscriptionsRoute.Form(serviceId = "strava")
        val viewModel = viewModel(route)
        viewModel.onIntent(SubscriptionFormIntent.AmountChanged("100"))
        viewModel.onIntent(SubscriptionFormIntent.SaveClicked)
        assertNotNull(viewModel.overlays.value.dialog)
        assertEquals(route, navigator.current)

        repository.error = null
        viewModel.onIntent(SubscriptionFormIntent.SaveClicked)
        assertEquals(1, repository.saved.map { it.first }.distinct().size)
        assertEquals(2, repository.saved.size)
    }

    @Test
    fun oneThatIsGoneIsSaidSo() {
        val viewModel = viewModel(SubscriptionsRoute.Form(subscriptionId = "removed elsewhere"))

        assertNotNull(viewModel.overlays.value.dialog)
        assertEquals(emptyList(), repository.saved)
    }
}
