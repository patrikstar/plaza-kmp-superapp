package io.github.patrikstar.plaza.feature.auth.presentation.intro

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AppEntry
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.OpenAppSettings
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.PostSignInNavigation

/** Root screen of the signed-out app: Back leaves the app. */
public class IntroViewModel internal constructor(
    private val repository: AuthRepository,
    private val navigator: Navigator,
    private val openSettings: OpenAppSettings,
    private val postSignInNavigation: PostSignInNavigation,
) : MviViewModel<IntroUiState, IntroIntent, IntroEffect>(IntroUiState) {

    override fun onIntent(intent: IntroIntent) {
        when (intent) {
            IntroIntent.LogInClicked -> navigator.navigate(AuthRoute.SignIn)
            IntroIntent.SignUpClicked -> navigator.navigate(AuthRoute.SignUp)
            IntroIntent.DemoClicked -> launchWithLoading {
                if (repository.hasWaitingData()) showDialog(IntroDialog.ConfirmDemo) else startDemo()
            }
            IntroIntent.DemoConfirmed -> {
                dismiss<IntroDialog.ConfirmDemo>()
                launchWithLoading { startDemo() }
            }
            IntroIntent.SettingsClicked -> openSettings.open()
        }
    }

    private suspend fun startDemo() {
        repository.startDemo()
            .onSuccess { postSignInNavigation.open(AppEntry.Demo) }
            .onError(::showError)
    }
}
