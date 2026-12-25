package io.github.patrikstar.plaza.server.chat

import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

internal class ConversationRecord(val id: UUID, val version: Long, val members: List<MemberRecord>) {
    fun member(userId: UUID): MemberRecord = members.first { it.userId == userId }

    fun other(userId: UUID): MemberRecord = members.first { it.userId != userId }
}

/** @property knowsEmail whether they added the other one by email, and so may see it. */
internal class MemberRecord(val userId: UUID, val isListed: Boolean, val readUpTo: Long, val knowsEmail: Boolean)

internal data class MessageRecord(
    val id: UUID,
    val conversationId: UUID,
    val senderId: UUID,
    val text: String,
    val sentAt: Long,
    val version: Long,
    val replyToId: UUID?,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val transferId: UUID? = null,
)

internal class ReactionRecord(val messageId: UUID, val userId: UUID, val emoji: String)

internal class ChatStore(private val database: Database) {
    /**
     * Runs [block] as one transaction: if it throws, nothing it wrote is kept. JDBC blocks its thread, so it runs on the
     * IO dispatcher and not on Ktor's threads.
     */
    suspend fun <R> transaction(block: ChatRecords.() -> R): R = withContext(Dispatchers.IO) {
        transaction(database) { ChatRecords.block() }
    }
}

/** Works inside a [ChatStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object ChatRecords {

    /** The conversation of these two, made if there is none; its id. */
    fun conversationBetween(one: UUID, other: UUID): UUID {
        // As text: PostgreSQL orders UUIDs like this, Java's compareTo doesn't.
        val (first, second) = listOf(one, other).sortedBy(UUID::toString)
        val newId = UUID.randomUUID()
        val isNew = Conversations.insertIgnore {
            it[id] = newId
            it[firstUserId] = first
            it[secondUserId] = second
            it[version] = 0
        }.insertedCount > 0
        if (!isNew) {
            return Conversations.select(Conversations.id)
                .where { (Conversations.firstUserId eq first) and (Conversations.secondUserId eq second) }
                .single()[Conversations.id]
        }
        Members.batchInsert(listOf(first, second)) { member ->
            this[Members.conversationId] = newId
            this[Members.userId] = member
            this[Members.isListed] = false
            this[Members.readUpTo] = 0
            this[Members.knowsEmail] = false
        }
        return newId
    }

    /** The conversations [userId] has in their list. */
    fun listedConversations(userId: UUID): List<ConversationRecord> {
        val ids = Members.select(Members.conversationId)
            .where { (Members.userId eq userId) and (Members.isListed eq true) }
            .map { it[Members.conversationId] }
        return Conversations.selectAll().where { Conversations.id inList ids }.toConversations()
    }

    /** `null` when there is none, or [userId] isn't in it. */
    fun findConversation(id: UUID, userId: UUID): ConversationRecord? =
        Conversations.selectAll().where { Conversations.id eq id }.toConversations().forMember(userId)

    /** Like [findConversation]; nobody else can change the conversation until the transaction ends. */
    fun lockConversation(id: UUID, userId: UUID): ConversationRecord? =
        Conversations.selectAll().where { Conversations.id eq id }.forUpdate().toConversations().forMember(userId)

    fun updateVersion(id: UUID, version: Long) {
        Conversations.update({ Conversations.id eq id }) { it[Conversations.version] = version }
    }

    fun list(conversationId: UUID, userId: UUID) {
        Members.update({ isMember(conversationId, userId) }) { it[isListed] = true }
    }

    fun rememberEmail(conversationId: UUID, userId: UUID) {
        Members.update({ isMember(conversationId, userId) }) { it[knowsEmail] = true }
    }

    fun updateReadUpTo(conversationId: UUID, userId: UUID, readUpTo: Long) {
        Members.update({ isMember(conversationId, userId) }) { it[Members.readUpTo] = readUpTo }
    }

    fun findMessage(id: UUID): MessageRecord? =
        Messages.selectAll().where { Messages.id eq id }.singleOrNull()?.toMessage()

    /** Changed after [version], in the order they changed. */
    fun messagesAfter(conversationId: UUID, version: Long, limit: Int): List<MessageRecord> = Messages.selectAll()
        .where { (Messages.conversationId eq conversationId) and (Messages.version greater version) }
        .orderBy(Messages.version, SortOrder.ASC)
        .limit(limit)
        .map { it.toMessage() }

    /** `0` when nobody has written yet. */
    fun lastSentAt(conversationId: UUID): Long {
        val last = Messages.sentAt.max()
        return Messages.select(last).where { Messages.conversationId eq conversationId }.single()[last] ?: 0
    }

    /** `false` if there is a message with this id already, in any conversation. */
    fun addMessage(message: MessageRecord): Boolean = Messages.insertIgnore {
        it[id] = message.id
        it.set(message)
    }.insertedCount > 0

    fun updateMessage(message: MessageRecord) {
        Messages.update({ Messages.id eq message.id }) { it.set(message) }
    }

    fun reactions(messageIds: Collection<UUID>): List<ReactionRecord> =
        Reactions.selectAll().where { Reactions.messageId inList messageIds }
            .map { ReactionRecord(it[Reactions.messageId], it[Reactions.userId], it[Reactions.emoji]) }

    fun putReaction(reaction: ReactionRecord) {
        Reactions.upsert {
            it[messageId] = reaction.messageId
            it[userId] = reaction.userId
            it[emoji] = reaction.emoji
        }
    }

    fun deleteReaction(messageId: UUID, userId: UUID) {
        Reactions.deleteWhere { (Reactions.messageId eq messageId) and (Reactions.userId eq userId) }
    }

    fun deleteReactions(messageId: UUID) {
        Reactions.deleteWhere { Reactions.messageId eq messageId }
    }

    private fun isMember(conversationId: UUID, userId: UUID) =
        (Members.conversationId eq conversationId) and (Members.userId eq userId)

    private fun List<ConversationRecord>.forMember(userId: UUID): ConversationRecord? =
        singleOrNull()?.takeIf { conversation -> conversation.members.any { it.userId == userId } }

    private fun Query.toConversations(): List<ConversationRecord> {
        val versions = associate { it[Conversations.id] to it[Conversations.version] }
        val members = Members.selectAll().where { Members.conversationId inList versions.keys }.groupBy(
            keySelector = { it[Members.conversationId] },
            valueTransform = {
                MemberRecord(it[Members.userId], it[Members.isListed], it[Members.readUpTo], it[Members.knowsEmail])
            },
        )
        return versions.map { (id, version) -> ConversationRecord(id, version, members.getValue(id)) }
    }

    private fun UpdateBuilder<*>.set(message: MessageRecord) {
        this[Messages.conversationId] = message.conversationId
        this[Messages.senderId] = message.senderId
        this[Messages.text] = message.text
        this[Messages.sentAt] = message.sentAt
        this[Messages.version] = message.version
        this[Messages.replyToId] = message.replyToId
        this[Messages.isEdited] = message.isEdited
        this[Messages.isDeleted] = message.isDeleted
        this[Messages.transferId] = message.transferId
    }

    private fun ResultRow.toMessage() = MessageRecord(
        id = this[Messages.id],
        conversationId = this[Messages.conversationId],
        senderId = this[Messages.senderId],
        text = this[Messages.text],
        sentAt = this[Messages.sentAt],
        version = this[Messages.version],
        replyToId = this[Messages.replyToId],
        isEdited = this[Messages.isEdited],
        isDeleted = this[Messages.isDeleted],
        transferId = this[Messages.transferId],
    )
}

private object Conversations : Table("chat_conversation") {
    val id = javaUUID("id")
    val firstUserId = javaUUID("first_user_id")
    val secondUserId = javaUUID("second_user_id")
    val version = long("version")
}

private object Members : Table("chat_member") {
    val conversationId = javaUUID("conversation_id")
    val userId = javaUUID("user_id")
    val isListed = bool("is_listed")
    val readUpTo = long("read_up_to")
    val knowsEmail = bool("knows_email")
}

private object Messages : Table("chat_message") {
    val id = javaUUID("id")
    val conversationId = javaUUID("conversation_id")
    val senderId = javaUUID("sender_id")
    val text = text("text")
    val sentAt = long("sent_at")
    val version = long("version")
    val replyToId = javaUUID("reply_to_id").nullable()
    val isEdited = bool("is_edited")
    val isDeleted = bool("is_deleted")
    val transferId = javaUUID("transfer_id").nullable()
}

private object Reactions : Table("chat_reaction") {
    val messageId = javaUUID("message_id")
    val userId = javaUUID("user_id")
    val emoji = text("emoji")

    // Tells `upsert` what a repeated reaction replaces.
    override val primaryKey = PrimaryKey(messageId, userId)
}
