package io.github.patrikstar.plaza.feature.auth.presentation.di

import io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount.DeleteAccountViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. `PostSignInNavigation` is bound by the app
 * graph, which knows where the app goes after sign-in.
 */
public val authPresentationModule: Module = module {
    viewModel<SignInViewModel>()
    viewModel<SignUpViewModel>()
    viewModel<VerifyCodeViewModel>()
    viewModel<DeleteAccountViewModel>()
}
