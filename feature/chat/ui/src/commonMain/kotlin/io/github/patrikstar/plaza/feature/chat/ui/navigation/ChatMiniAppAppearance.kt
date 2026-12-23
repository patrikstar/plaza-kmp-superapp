package io.github.patrikstar.plaza.feature.chat.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.MiniAppAppearance
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatMiniApp
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.chat_mini_app_title
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_chat

/** Chat's icon on the main screen (ADR-041); assemblers pass it to `bankingEntries()`. */
public val chatMiniAppAppearance: MiniAppAppearance = MiniAppAppearance(
    id = ChatMiniApp.ID,
    title = Res.string.chat_mini_app_title,
    icon = Res.drawable.ic_chat,
    tint = PlazaTint.Indigo,
)
