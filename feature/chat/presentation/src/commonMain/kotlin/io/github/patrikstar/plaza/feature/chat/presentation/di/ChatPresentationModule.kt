package io.github.patrikstar.plaza.feature.chat.presentation.di

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.feature.chat.presentation.chats.ChatsViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatBadge
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatMiniApp
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Lives in this module because the constructors are `internal`. Needs `Today` from the app graph. */
public val chatPresentationModule: Module = module {
    // An object: nothing to construct, so the classic `single { }` (the plugin's `single<T>()` needs a constructor).
    single { ChatMiniApp } bind MiniApp::class
    single<ChatBadge>() bind MiniAppBadge::class
    viewModel<ChatsViewModel>()
    viewModel<NewChatViewModel>()
    viewModel<ConversationViewModel>()
}
