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
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycRoute
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.COMPLETE
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.FakeKycRepository
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.Home
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.datetime.LocalDate

class KycFormViewModelTest : MainDispatcherTest() {

    private val repository = FakeKycRepository()
    private val navigator = Navigator(Home).apply {
        navigate(KycRoute.Status)
        navigate(KycRoute.Form)
    }

    private fun viewModel(draft: PersonDetails = PersonDetails()): KycFormViewModel {
        repository.application.value = IdentityApplication(ApplicationStatus.Draft, draft)
        return KycFormViewModel(repository, { TODAY }, navigator)
    }

    @Test
    fun walksThroughEveryStepAndSends() {
        val viewModel = viewModel()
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
        viewModel.type(KycField.Country, "Ukraine")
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
        assertEquals(IdentityApplication(ApplicationStatus.InReview, expected), repository.application.value)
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

    private fun KycFormViewModel.goOn() = onIntent(KycFormIntent.ContinueClicked)
}
