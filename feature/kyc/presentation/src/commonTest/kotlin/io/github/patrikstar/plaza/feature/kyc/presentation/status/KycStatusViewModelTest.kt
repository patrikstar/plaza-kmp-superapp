package io.github.patrikstar.plaza.feature.kyc.presentation.status

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationStatus
import io.github.patrikstar.plaza.feature.kyc.domain.IdentityApplication
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycRoute
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.COMPLETE
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.FakeKycRepository
import io.github.patrikstar.plaza.feature.kyc.presentation.testing.Home
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class KycStatusViewModelTest : MainDispatcherTest() {

    private val repository = FakeKycRepository()
    private val navigator = Navigator(Home).apply { navigate(KycRoute.Status) }
    private var bankOpened = 0

    // Not before the main dispatcher is replaced: it loads at once.
    private val viewModel by lazy { KycStatusViewModel(repository, navigator) { bankOpened++ } }
    private val state get() = viewModel.state.value

    @Test
    fun followsTheApplicationToTheAnswer() {
        assertEquals(KycStatusUi.NotStarted, state.status)

        val fromSignUp = PersonDetails("Olena", "Koval", LocalDate(1990, 12, 31))
        repository.application.value = IdentityApplication(ApplicationStatus.Draft, fromSignUp)
        assertEquals(KycStatusUi.NotStarted, state.status)

        val begun = fromSignUp.copy(taxNumber = "1234567890")
        repository.application.value = IdentityApplication(ApplicationStatus.Draft, begun)
        assertEquals(KycStatusUi.Started, state.status)

        repository.application.value = IdentityApplication(ApplicationStatus.InReview, COMPLETE)
        assertEquals(KycStatusUi.InReview to "", state.status to state.documentEnding)

        val approved = COMPLETE.copy(taxNumber = "7890", documentNumber = "6789")
        repository.application.value = IdentityApplication(ApplicationStatus.Approved, approved)
        assertEquals(KycStatusUiState(KycStatusUi.Approved, "Olena Koval", "6789"), state)

        viewModel.onIntent(KycStatusIntent.OpenBankClicked)
        assertEquals(1, bankOpened)
    }

    @Test
    fun theFormOpensOnlyWhileSomethingCanBeChanged() {
        repository.application.value = IdentityApplication(ApplicationStatus.InReview, COMPLETE)
        viewModel.onIntent(KycStatusIntent.FillInClicked)
        assertEquals(KycRoute.Status, navigator.current)

        repository.application.value = IdentityApplication(ApplicationStatus.Rejected, COMPLETE)
        viewModel.onIntent(KycStatusIntent.FillInClicked)
        assertEquals(KycRoute.Form, navigator.current)
    }
}
