package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.feature.chat.api.DirectChats
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.ContactId

/** Chat's conversations for the other features. */
internal class RepositoryDirectChats(private val repository: ChatRepository) : DirectChats {
    override suspend fun open(personId: String): Outcome<String> =
        repository.openDirectChat(ContactId(personId)).map { it.value }
}
