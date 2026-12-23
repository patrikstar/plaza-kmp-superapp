package io.github.patrikstar.plaza.feature.chat.presentation.di

import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.feature.chat.presentation.chats.ChatsViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatTab
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the constructors are `internal`. Needs `Today` from the app graph. */
public val chatPresentationModule: Module = module {
    single<ChatTab>() bind AppTab::class
    viewModel<ChatsViewModel>()
    viewModel<NewChatViewModel>()
    viewModel<ConversationViewModel>()
}
