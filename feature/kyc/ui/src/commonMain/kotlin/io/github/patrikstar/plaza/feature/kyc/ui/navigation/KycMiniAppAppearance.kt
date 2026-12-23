package io.github.patrikstar.plaza.feature.kyc.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycMiniApp
import io.github.patrikstar.plaza.feature.kyc.ui.resources.Res
import io.github.patrikstar.plaza.feature.kyc.ui.resources.ic_kyc
import io.github.patrikstar.plaza.feature.kyc.ui.resources.kyc_mini_app_title

/** The identity check's icon on the main screen (ADR-041); assemblers pass it to `bankingEntries()`. */
public val kycMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = KycMiniApp.ID,
    title = Res.string.kyc_mini_app_title,
    icon = Res.drawable.ic_kyc,
    tint = PlazaTint.Pink,
)
