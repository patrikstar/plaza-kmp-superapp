package io.github.patrikstar.plaza.feature.kyc.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Route

/** The identity check among the mini-apps (ADR-022, ADR-037). [ID] is also the key of its appearance in `kycMiniAppAppearance`. */
public object KycMiniApp : MiniApp {
    public const val ID: String = "kyc"

    override val id: String = ID
    override val entryRoute: Route = KycRoute.Status
    override val order: Int = 60
}
