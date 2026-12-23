package io.github.patrikstar.plaza.feature.chat.ui.navigation

import io.github.patrikstar.plaza.core.designsystem.component.TabAppearance
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatTab
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.chat_tab_title
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_chat_tab

/** Chat in the bar at the bottom (ADR-045); assemblers pass it to `PlazaApp()`. */
public val chatTabAppearance: TabAppearance = TabAppearance(
    id = ChatTab.ID,
    title = Res.string.chat_tab_title,
    icon = Res.drawable.ic_chat_tab,
)
