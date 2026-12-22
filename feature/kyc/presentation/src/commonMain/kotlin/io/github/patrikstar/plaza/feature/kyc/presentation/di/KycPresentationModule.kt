package io.github.patrikstar.plaza.feature.kyc.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycFormViewModel
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycMiniApp
import io.github.patrikstar.plaza.feature.kyc.presentation.status.KycStatusViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. Needs `Today` and `OpenBank` from the app graph. */
public val kycPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { KycMiniApp } bind MiniApp::class
    viewModel<KycStatusViewModel>()
    viewModel<KycFormViewModel>()
}
