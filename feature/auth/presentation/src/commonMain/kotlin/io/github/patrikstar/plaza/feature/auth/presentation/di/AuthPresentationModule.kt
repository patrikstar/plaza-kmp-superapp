package io.github.patrikstar.plaza.feature.auth.presentation.di

import io.github.patrikstar.plaza.feature.auth.presentation.changepassword.ChangePasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword.ForgotPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.intro.IntroViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.newpassword.NewPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. `PostSignInNavigation`
 * and `OpenAppSettings` are bound by the app graph, which knows the other features.
 */
public val authPresentationModule: Module = module {
    viewModel<IntroViewModel>()
    viewModel<SignInViewModel>()
    viewModel<SignUpViewModel>()
    viewModel<VerifyCodeViewModel>()
    viewModel<ForgotPasswordViewModel>()
    viewModel<NewPasswordViewModel>()
    viewModel<ChangePasswordViewModel>()
}
