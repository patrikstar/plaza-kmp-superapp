package io.github.patrikstar.plaza.feature.kyc.presentation.status

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationStatus
import io.github.patrikstar.plaza.feature.kyc.domain.IdentityApplication
import io.github.patrikstar.plaza.feature.kyc.domain.KycRepository
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycRoute
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.OpenBank

/** Follows the application, so the bank's answer shows by itself. */
public class KycStatusViewModel internal constructor(
    private val repository: KycRepository,
    private val navigator: Navigator,
    private val openBank: OpenBank,
) : MviViewModel<KycStatusUiState, KycStatusIntent, KycStatusEffect>(KycStatusUiState()) {

    init {
        repository.observeApplication().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { application -> reduce { application.toState() } },
        )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: KycStatusIntent) {
        when (intent) {
            KycStatusIntent.FillInClicked -> when (currentState.status) {
                KycStatusUi.NotStarted, KycStatusUi.Started, KycStatusUi.Rejected -> navigator.navigate(KycRoute.Form)
                KycStatusUi.InReview, KycStatusUi.Approved, null -> Unit
            }
            KycStatusIntent.OpenBankClicked -> openBank.open()
            KycStatusIntent.BackClicked -> navigator.back()
        }
    }

    private fun IdentityApplication.toState() = KycStatusUiState(
        status = when (status) {
            ApplicationStatus.Draft ->
                if (details.isUntouched) KycStatusUi.NotStarted else KycStatusUi.Started
            ApplicationStatus.InReview -> KycStatusUi.InReview
            ApplicationStatus.Approved -> KycStatusUi.Approved
            ApplicationStatus.Rejected -> KycStatusUi.Rejected
        },
        fullName = "${details.firstName} ${details.lastName}".trim(),
        documentEnding = if (status == ApplicationStatus.Approved) details.documentNumber else "",
    )
}
