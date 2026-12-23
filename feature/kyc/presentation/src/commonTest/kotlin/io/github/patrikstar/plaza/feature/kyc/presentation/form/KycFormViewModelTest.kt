package io.github.patrikstar.plaza.feature.kyc.presentation.form

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationStatus
import io.github.patrikstar.plaza.feature.kyc.domain.DocumentType
import io.github.patrikstar.plaza.feature.kyc.domain.IdentityApplication
import io.github.patrikstar.plaza.feature.kyc.domain.KycErrorCodes
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import io.github.patrikstar.plaza.feature.kyc.domain.PhotoKind
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycRoute
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.COMPLETE
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.FakeKycRepository
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.Home
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.TODAY
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

class KycFormViewModelTest : MainDispatcherTest() {

    private val repository = FakeKycRepository()
    private val navigator = Navigator(Home).apply {
        navigate(KycRoute.Status)
        navigate(KycRoute.Form)
    }

    private fun viewModel(
        draft: PersonDetails = PersonDetails(),
        photos: Set<PhotoKind> = PhotoKind.entries.toSet(),
    ): KycFormViewModel {
        repository.application.value = IdentityApplication(ApplicationStatus.Draft, draft, photos)
        return KycFormViewModel(repository, { TODAY }, navigator)
    }

    @Test
    fun walksThroughEveryStepAndSends() {
        val viewModel = viewModel(PersonDetails(country = Country.UA), photos = emptySet())
        assertEquals(KycStep.Personal, viewModel.step)

        viewModel.type(KycField.FirstName, " Olena ")
        viewModel.type(KycField.LastName, "Koval")
        viewModel.type(KycField.TaxNumber, "123 456 7890")
        viewModel.pick(KycField.BirthDate, LocalDate(1990, 12, 31))
        viewModel.goOn()
        assertEquals(KycStep.Document, viewModel.step)
        assertEquals("Olena" to "1234567890", repository.saved.last().let { it.firstName to it.taxNumber })

        viewModel.onIntent(KycFormIntent.DocumentTypeSelected(KycDocumentType.Passport))
        viewModel.type(KycField.DocumentNumber, "ab 123456")
        viewModel.pick(KycField.DocumentExpiresOn, TODAY)
        viewModel.goOn()
        viewModel.photograph(KycPhotoKind.DocumentFront)
        viewModel.photograph(KycPhotoKind.Selfie)
        viewModel.goOn()
        assertEquals("UA", viewModel.state.value.countryCode)
        viewModel.type(KycField.City, "Lviv")
        viewModel.type(KycField.Street, "Rynok 1")
        viewModel.type(KycField.PostalCode, "79000")
        viewModel.goOn()
        assertEquals(KycStep.Currency, viewModel.step)
        viewModel.onIntent(KycFormIntent.CurrencySelected("EUR"))
        viewModel.goOn()
        assertEquals(KycStep.Review, viewModel.step)

        viewModel.goOn()
        assertEquals(KycRoute.Form, navigator.current, "Not without the consent")
        viewModel.onIntent(KycFormIntent.ConsentChanged(true))
        viewModel.goOn()

        assertEquals(KycRoute.Status, navigator.current)
        val expected = COMPLETE.copy(
            documentType = DocumentType.Passport,
            documentNumber = "AB123456",
            documentExpiresOn = TODAY,
        )
        val photos = setOf(PhotoKind.DocumentFront, PhotoKind.Selfie)
        assertEquals(IdentityApplication(ApplicationStatus.InReview, expected, photos), repository.application.value)
    }

    @Test
    fun mistakesShowOnlyAfterContinueAndThenFollowTheTyping() {
        val viewModel = viewModel()
        viewModel.type(KycField.FirstName, "Олена")
        assertEquals(emptyMap(), viewModel.state.value.errors)

        viewModel.pick(KycField.BirthDate, LocalDate(2008, 12, 23))
        viewModel.type(KycField.TaxNumber, "123")
        viewModel.goOn()

        assertEquals(
            mapOf(
                KycField.FirstName to KycFieldError.NotLatin,
                KycField.LastName to KycFieldError.Required,
                KycField.BirthDate to KycFieldError.TooYoung,
                KycField.TaxNumber to KycFieldError.TaxNumberFormat,
            ),
            viewModel.state.value.errors,
        )
        assertEquals(emptyList(), repository.saved)

        viewModel.type(KycField.FirstName, "Olena")
        assertFalse(KycField.FirstName in viewModel.state.value.errors)
    }

    @Test
    fun continuesWhereTheDraftEnds() {
        assertEquals(KycStep.Address, viewModel(COMPLETE.copy(city = "", currency = null)).step)
        // The first currency is only preselected: the user hasn't seen that step.
        val withoutCurrency = viewModel(COMPLETE.copy(currency = null))
        assertEquals(KycStep.Currency to "UAH", withoutCurrency.step to withoutCurrency.state.value.currencyCode)
        assertEquals(KycStep.Review, viewModel(COMPLETE).step)
    }

    @Test
    fun theCountryIsTheProfilesAndSuggestsTheCurrency() {
        val viewModel = viewModel(COMPLETE.copy(country = Country.DE, currency = null))
        assertEquals("DE" to "EUR", viewModel.state.value.let { it.countryCode to it.currencyCode })

        fun move(country: Country) =
            repository.application.update { it.copy(details = it.details.copy(country = country)) }
        move(Country.UA)
        assertEquals("UA" to "UAH", viewModel.state.value.let { it.countryCode to it.currencyCode })

        viewModel.onIntent(KycFormIntent.CurrencySelected("USD"))
        move(Country.DE)
        assertEquals("DE" to "USD", viewModel.state.value.let { it.countryCode to it.currencyCode })
    }

    @Test
    fun aSuggestedCurrencyIsSavedOnlyWithItsStep() {
        val viewModel = viewModel(COMPLETE.copy(city = "", currency = null))
        viewModel.type(KycField.City, "Lviv")
        viewModel.goOn()
        assertEquals(null, repository.saved.last().currency)

        viewModel.goOn()
        assertEquals(Currency.UAH, repository.saved.last().currency)
        assertEquals(KycStep.Review, viewModel.step)
    }

    @Test
    fun doesNotGoOnWithoutThePhotos() {
        val viewModel = viewModel(COMPLETE, photos = setOf(PhotoKind.Selfie))
        assertEquals(KycStep.Photos, viewModel.step)
        assertEquals(KycPhotoKind.entries, viewModel.state.value.photos.map { it.kind })

        viewModel.goOn()
        assertEquals(KycStep.Photos, viewModel.step)
        assertEquals(listOf(true, true, false), viewModel.state.value.photos.map { it.isMissing })

        viewModel.photograph(KycPhotoKind.DocumentFront)
        viewModel.photograph(KycPhotoKind.DocumentBack)
        viewModel.goOn()
        assertEquals(KycStep.Address, viewModel.step)
    }

    @Test
    fun thePictureStaysInTheCameraWhenItIsNotSent() {
        val viewModel = viewModel(COMPLETE, photos = emptySet())
        viewModel.onIntent(KycFormIntent.PhotoClicked(KycPhotoKind.Selfie))
        repository.failure = AppError(ClientErrorCodes.NO_CONNECTION)

        viewModel.onIntent(KycFormIntent.PhotoConfirmed(PHOTO))
        assertEquals(KycPhotoKind.Selfie, viewModel.state.value.camera)

        viewModel.onIntent(KycFormIntent.PhotoConfirmed(PHOTO))
        assertEquals(null, viewModel.state.value.camera)
        assertEquals(setOf(PhotoKind.Selfie), repository.application.value.photos)
    }

    @Test
    fun backClosesTheCameraFirst() {
        val viewModel = viewModel(COMPLETE, photos = emptySet())
        viewModel.onIntent(KycFormIntent.PhotoClicked(KycPhotoKind.Selfie))

        viewModel.onIntent(KycFormIntent.BackClicked)

        assertEquals(null to KycStep.Photos, viewModel.state.value.camera to viewModel.step)
    }

    @Test
    fun anotherDocumentNeedsNewPhotosOfIt() {
        val viewModel = viewModel(COMPLETE)
        viewModel.onIntent(KycFormIntent.EditClicked(KycStep.Document))
        viewModel.onIntent(KycFormIntent.DocumentTypeSelected(KycDocumentType.Passport))
        viewModel.type(KycField.DocumentNumber, "AB123456")
        // Not saved yet: the server still thinks of the other document.
        viewModel.onIntent(KycFormIntent.BackClicked)
        viewModel.onIntent(KycFormIntent.ConsentChanged(true))

        viewModel.goOn()
        assertEquals(KycStep.Photos, viewModel.step)
        viewModel.photograph(KycPhotoKind.DocumentFront)
        viewModel.goOn()
        viewModel.goOn()

        assertEquals(KycRoute.Status, navigator.current)
        assertEquals(setOf(PhotoKind.DocumentFront, PhotoKind.Selfie), repository.application.value.photos)
    }

    @Test
    fun aCorrectionLeadsBackToTheReview() {
        val viewModel = viewModel(COMPLETE)

        viewModel.onIntent(KycFormIntent.EditClicked(KycStep.Personal))
        viewModel.type(KycField.LastName, "Bondar")
        viewModel.goOn()
        assertEquals(KycStep.Review, viewModel.step)

        viewModel.onIntent(KycFormIntent.EditClicked(KycStep.Address))
        viewModel.type(KycField.City, "")
        viewModel.onIntent(KycFormIntent.BackClicked)
        assertEquals(KycStep.Review, viewModel.step)

        viewModel.onIntent(KycFormIntent.ConsentChanged(true))
        viewModel.goOn()
        assertEquals(KycStep.Address, viewModel.step)
        assertEquals(mapOf(KycField.City to KycFieldError.Required), viewModel.state.value.errors)
    }

    @Test
    fun backWalksTheStepsAndThenLeaves() {
        val viewModel = viewModel(COMPLETE.copy(documentNumber = ""))
        assertEquals(KycStep.Document, viewModel.step)

        viewModel.onIntent(KycFormIntent.BackClicked)
        assertEquals(KycStep.Personal, viewModel.step)
        viewModel.onIntent(KycFormIntent.BackClicked)
        assertEquals(KycRoute.Status, navigator.current)
    }

    @Test
    fun withoutTheServerTheStepStays() {
        val viewModel = viewModel(COMPLETE.copy(currency = null))
        repository.failure = AppError(ClientErrorCodes.NO_CONNECTION)
        viewModel.goOn()
        assertEquals(KycStep.Currency, viewModel.step)
        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)

        viewModel.goOn()
        assertEquals(KycStep.Review, viewModel.step)
    }

    @Test
    fun anApplicationSentElsewhereClosesTheForm() {
        val viewModel = viewModel(COMPLETE.copy(currency = null))
        repository.failure = AppError(KycErrorCodes.NOT_EDITABLE)

        viewModel.goOn()

        assertEquals(KycRoute.Status, navigator.current)
    }

    private val KycFormViewModel.step get() = state.value.step

    private fun KycFormViewModel.type(field: KycField, text: String) = onIntent(KycFormIntent.TextChanged(field, text))

    private fun KycFormViewModel.pick(field: KycField, date: LocalDate) =
        onIntent(KycFormIntent.DateSelected(field, date.toEpochDays()))

    private fun KycFormViewModel.photograph(kind: KycPhotoKind) {
        onIntent(KycFormIntent.PhotoClicked(kind))
        onIntent(KycFormIntent.PhotoConfirmed(PHOTO))
    }

    private fun KycFormViewModel.goOn() = onIntent(KycFormIntent.ContinueClicked)
}

private val PHOTO = byteArrayOf(1)
