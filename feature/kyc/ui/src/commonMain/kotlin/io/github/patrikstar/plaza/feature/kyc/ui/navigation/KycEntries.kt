package io.github.patrikstar.plaza.feature.kyc.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycRoute
import io.github.patrikstar.plaza.feature.kyc.ui.form.KycFormRoute
import io.github.patrikstar.plaza.feature.kyc.ui.status.KycStatusRoute

/** Every `KycRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.kycEntries() {
    entry<KycRoute.Status> { KycStatusRoute() }
    entry<KycRoute.Form> { KycFormRoute() }
}
