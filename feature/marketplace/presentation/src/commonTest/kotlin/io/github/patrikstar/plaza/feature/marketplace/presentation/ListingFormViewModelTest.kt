package io.github.patrikstar.plaza.feature.marketplace.presentation

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.marketplace.domain.DraftPhoto
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingField
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFieldError
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormEffect
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.PickedPhoto
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ListingFormViewModelTest : MainDispatcherTest() {

    private val repository = FakeMarketplaceRepository()
    private val navigator = Navigator(Home).apply { navigate(MarketplaceRoute.Feed) }

    private fun viewModel(listingId: String? = null): ListingFormViewModel {
        val route = MarketplaceRoute.Form(listingId)
        navigator.navigate(route)
        return ListingFormViewModel(route, repository, navigator)
    }

    private fun ListingFormViewModel.pick(count: Int, unreadable: Int = 0) =
        onIntent(ListingFormIntent.PhotosPicked(List(count) { photo(it) }, unreadable))

    private fun ListingFormViewModel.type(field: ListingField, text: String) =
        onIntent(ListingFormIntent.TextChanged(field, text))

    private fun ListingFormViewModel.fillIn() {
        pick(2)
        type(ListingField.Title, " City bike ")
        type(ListingField.Description, "Seven gears")
        type(ListingField.Price, "6500")
        type(ListingField.City, "Lviv")
        onIntent(ListingFormIntent.CategorySelected(CategoryUi.Sport))
    }

    @Test
    fun publishesAndShowsTheListing() {
        val viewModel = viewModel()
        viewModel.fillIn()
        viewModel.onIntent(ListingFormIntent.SaveClicked)

        val (id, draft) = repository.saved.single()
        assertEquals("City bike" to uah(6_500_00), draft.title to draft.price)
        assertEquals(ListingCategory.Sport, draft.category)
        assertEquals(listOf<Byte>(0, 1), draft.photos.map { assertIs<DraftPhoto.New>(it).full.single() })
        assertEquals(
            listOf(Home, MarketplaceRoute.Feed, MarketplaceRoute.Listing(id.value)),
            navigator.backStack.value,
        )
    }

    @Test
    fun showsWhatIsMissingOnlyAfterTheFirstTry() {
        val viewModel = viewModel()
        viewModel.type(ListingField.Title, "x".repeat(81))
        assertEquals(emptyMap(), viewModel.state.value.errors)

        viewModel.onIntent(ListingFormIntent.SaveClicked)
        assertEquals(ListingField.entries.toSet(), viewModel.state.value.errors.keys)
        assertEquals(ListingFieldError.TooLong, viewModel.state.value.errors[ListingField.Title])
        assertEquals(emptyList(), repository.saved)

        viewModel.type(ListingField.Price, "10000000.01")
        assertEquals(ListingFieldError.AmountTooLarge, viewModel.state.value.errors[ListingField.Price])
        viewModel.type(ListingField.Price, "10000000")
        assertNull(viewModel.state.value.errors[ListingField.Price])
    }

    /** It may be out of sight, and then the button would seem to do nothing. */
    @Test
    fun showsTheFirstMistake() = runTest {
        val viewModel = viewModel()
        viewModel.fillIn()
        viewModel.type(ListingField.City, "")
        viewModel.type(ListingField.Price, "0")
        viewModel.effects.test {
            viewModel.onIntent(ListingFormIntent.SaveClicked)
            assertEquals(ListingFormEffect.FieldNeedsFixing(ListingField.Price), awaitItem())

            viewModel.type(ListingField.Price, "1")
            viewModel.onIntent(ListingFormIntent.SaveClicked)
            assertEquals(ListingFormEffect.FieldNeedsFixing(ListingField.City), awaitItem())
        }
    }

    /** The answer to the first try may be lost, and the listing must not be there twice. */
    @Test
    fun everyTryHasTheSameId() {
        val viewModel = viewModel()
        viewModel.fillIn()
        repository.failure = AppError(ClientErrorCodes.TIMEOUT)
        viewModel.onIntent(ListingFormIntent.SaveClicked)
        assertNotNull(viewModel.overlays.value.dialog)
        repository.failure = null
        viewModel.onIntent(ListingFormIntent.SaveClicked)

        assertEquals(2, repository.saved.size)
        assertEquals(1, repository.saved.map { it.first }.distinct().size)
        assertEquals(repository.saved[0].second.photos.map { it.id }, repository.saved[1].second.photos.map { it.id })
    }

    @Test
    fun saysWhichAccountIsNeeded() {
        val viewModel = viewModel()
        viewModel.fillIn()
        viewModel.onIntent(ListingFormIntent.CurrencySelected("EUR"))
        repository.failure = AppError(MarketplaceErrorCodes.ACCOUNT_NEEDED)
        viewModel.onIntent(ListingFormIntent.SaveClicked)

        assertEquals(ListingFormDialog.AccountNeeded("EUR"), viewModel.overlays.value.dialog)
        assertIs<MarketplaceRoute.Form>(navigator.current)
    }

    @Test
    fun takesOnlyAsManyPhotosAsAListingMayHave() {
        val viewModel = viewModel()
        viewModel.pick(5)
        viewModel.pick(5)

        assertEquals(8, viewModel.state.value.photos.size)
        assertFalse(viewModel.state.value.canAddPhotos)
        assertEquals(ListingFormDialog.TooManyPhotos(8), viewModel.overlays.value.dialog)
    }

    @Test
    fun anotherPhotoCanBeTheCover() {
        val viewModel = viewModel()
        viewModel.pick(3)
        val (first, second, third) = viewModel.state.value.photos.map { it.id }

        viewModel.onIntent(ListingFormIntent.CoverSelected(third))
        assertEquals(listOf(third, first, second), viewModel.state.value.photos.map { it.id })
        viewModel.onIntent(ListingFormIntent.PhotoRemoved(third))
        assertEquals(listOf(first, second), viewModel.state.value.photos.map { it.id })
    }

    @Test
    fun saysWhenAPhotoCantBeRead() {
        val viewModel = viewModel()
        viewModel.pick(1, unreadable = 1)

        assertEquals(1, viewModel.state.value.photos.size)
        assertEquals(ListingFormDialog.PhotosUnreadable, viewModel.overlays.value.dialog)
    }

    @Test
    fun editsMine() {
        repository.listings[BIKE.id] = BIKE.copy(isMine = true)
        val viewModel = viewModel(BIKE.id.value)
        assertEquals(
            "City bike" to "6500",
            viewModel.state.value.title to viewModel.state.value.price.substringBefore("."),
        )
        assertFalse(viewModel.state.value.hasChanges)

        viewModel.type(ListingField.Price, "6000")
        viewModel.pick(1)
        viewModel.onIntent(ListingFormIntent.SaveClicked)

        val (id, draft) = repository.saved.single()
        assertEquals(BIKE.id to uah(6_000_00), id to draft.price)
        assertEquals(listOf(DraftPhoto.Kept("1"), DraftPhoto.Kept("2")), draft.photos.take(2))
        assertEquals(MarketplaceRoute.Feed, navigator.current)
    }

    @Test
    fun somebodyElsesCantBeEdited() {
        repository.listings[BIKE.id] = BIKE
        val viewModel = viewModel(BIKE.id.value)

        assertTrue(viewModel.state.value.isLoading)
        assertNotNull(viewModel.overlays.value.dialog)
    }

    @Test
    fun asksBeforeLosingChanges() {
        val viewModel = viewModel()
        viewModel.type(ListingField.Title, "Bike")
        viewModel.onIntent(ListingFormIntent.BackClicked)
        assertEquals(ListingFormDialog.ConfirmLeave, viewModel.overlays.value.dialog)
        assertIs<MarketplaceRoute.Form>(navigator.current)

        viewModel.type(ListingField.Title, "")
        viewModel.onIntent(ListingFormIntent.BackClicked)
        assertEquals(MarketplaceRoute.Feed, navigator.current, "Nothing is left to lose")
    }

    private fun photo(number: Int) = PickedPhoto(byteArrayOf(number.toByte()), byteArrayOf(number.toByte()))
}
