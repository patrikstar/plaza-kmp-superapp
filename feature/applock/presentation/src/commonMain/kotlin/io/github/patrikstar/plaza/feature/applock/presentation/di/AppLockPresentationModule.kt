package io.github.patrikstar.plaza.feature.applock.presentation.di

import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.offer.LockOfferViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.pin.EnterPinViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.settings.LockSettingsViewModel
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the ViewModel constructors are `internal`. Needs `AppLock` from the app graph. */
public val appLockPresentationModule: Module = module {
    viewModel<LockViewModel>()
    viewModel<LockOfferViewModel>()
    viewModel<EnterPinViewModel>()
    viewModel<LockSettingsViewModel>()
}
