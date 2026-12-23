package io.github.patrikstar.plaza.feature.auth.presentation.di

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.feature.auth.presentation.account.AccountViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount.DeleteAccountViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.editprofile.EditProfileViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword.ForgotPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.intro.IntroViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountTab
import io.github.patrikstar.plaza.feature.auth.presentation.newpassword.NewPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/**
 * Lives in this module because the ViewModel constructors are `internal`. `PostSignInNavigation`,
 * `OpenAppSettings` and `IdentityState` are bound by the app graph, which knows the other features.
 */
public val authPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }`.
    single { AccountTab } bind AppTab::class
    viewModel<IntroViewModel>()
    viewModel<AccountViewModel>()
    viewModel<EditProfileViewModel>()
    viewModel<SignInViewModel>()
    viewModel<SignUpViewModel>()
    viewModel<VerifyCodeViewModel>()
    viewModel<ForgotPasswordViewModel>()
    viewModel<NewPasswordViewModel>()
    viewModel<DeleteAccountViewModel>()
}
