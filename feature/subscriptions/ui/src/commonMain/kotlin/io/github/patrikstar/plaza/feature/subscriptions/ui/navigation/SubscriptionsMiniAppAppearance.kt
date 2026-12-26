package io.github.patrikstar.plaza.feature.subscriptions.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsMiniApp
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.Res
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.ic_subscriptions
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.subscriptions_title

/** The icon of subscriptions on the main screen (ADR-041); assemblers pass it to `bankingEntries()`. */
public val subscriptionsMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = SubscriptionsMiniApp.ID,
    title = Res.string.subscriptions_title,
    icon = Res.drawable.ic_subscriptions,
    tint = PlazaTint.Sky,
)
