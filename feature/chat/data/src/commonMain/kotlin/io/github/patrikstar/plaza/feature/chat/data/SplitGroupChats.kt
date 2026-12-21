package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.chat.database.ChatContactEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatConversationEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatParticipantEntity
import io.github.patrikstar.plaza.feature.chat.database.saveContacts
import io.github.patrikstar.plaza.feature.chat.database.saveConversations
import io.github.patrikstar.plaza.feature.chat.database.saveParticipants
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.split.api.SplitGroupMembers
import io.github.patrikstar.plaza.feature.split.api.SplitMembersSource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Gives every Split group a chat with the same people (ADR-031), and every person in one a contact. Split stays the
 * owner of who is in a group; Chat follows it.
 */
internal class SplitGroupChats(
    private val source: SplitMembersSource,
    private val dao: ChatDao,
    private val transactions: DatabaseTransactions,
    private val newId: () -> String,
) {
    /** Follows Split as long as the app lives. */
    suspend fun run() {
        ignoringFailure {
            source.observeGroupMembers().distinctUntilChanged().collect { groups -> ignoringFailure { store(groups) } }
        }
    }

    /** For a chat opened from a group made a moment ago, which [run] may not have reached yet. */
    suspend fun update() = store(source.observeGroupMembers().first())

    private suspend fun store(groups: List<SplitGroupMembers>) = transactions.write {
        val known = dao.splitContacts().associate { it.splitMemberId to it.id }
        val contacts = groups.flatMap { it.members }.distinctBy { it.id }.map { member ->
            ChatContactEntity(id = known[member.id] ?: newId(), name = member.name, splitMemberId = member.id)
        }
        val contactIds = contacts.associate { it.splitMemberId to it.id }
        dao.saveContacts(contacts)
        dao.saveConversations(
            groups.map { ChatConversationEntity(it.conversationId(), groupTitle = it.groupName, contactId = null) },
        )
        dao.saveParticipants(
            groups.flatMap { group ->
                group.members.map { member ->
                    ChatParticipantEntity(group.conversationId(), contactIds.getValue(member.id), member.isRemoved)
                }
            },
        )
    }

    private fun SplitGroupMembers.conversationId(): String = ConversationId.splitGroup(groupId).value
}
