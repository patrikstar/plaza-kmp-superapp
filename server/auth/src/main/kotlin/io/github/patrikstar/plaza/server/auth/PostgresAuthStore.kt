package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.server.common.inTransaction
import io.github.patrikstar.plaza.shared.kernel.Country
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

internal class PostgresAuthStore(private val database: Database) : AuthStore {

    /** JDBC blocks its thread, so it runs on the IO dispatcher and not on Ktor's threads. */
    override suspend fun <R> transaction(block: AuthRecords.() -> R): R =
        database.inTransaction { PostgresAuthRecords.block() }
}

/** Works inside an Exposed transaction only. The tables are created by `db/migration`, not from these objects. */
private object PostgresAuthRecords : AuthRecords {

    override fun findUser(email: String): UserRecord? =
        Users.selectAll().where { Users.email eq email }.singleOrNull()?.toUser()

    override fun findUser(id: UUID): UserRecord? =
        Users.selectAll().where { Users.id eq id }.singleOrNull()?.toUser()

    override fun findUsers(ids: Collection<UUID>): List<UserRecord> =
        Users.selectAll().where { Users.id inList ids }.map { it.toUser() }

    override fun addUser(user: UserRecord): Boolean = Users.insertIgnore {
        it[id] = user.id
        it[email] = user.email
        it[name] = user.name
        it.set(user.person)
        it[passwordHash] = user.passwordHash
        it[createdAt] = user.createdAt.toColumn()
    }.insertedCount > 0

    override fun lockUser(id: UUID): UserRecord? =
        Users.selectAll().where { Users.id eq id }.forUpdate().singleOrNull()?.toUser()

    override fun updatePerson(userId: UUID, name: String, person: PersonalData) {
        Users.update({ Users.id eq userId }) {
            it[Users.name] = name
            it.set(person)
        }
    }

    override fun updatePassword(userId: UUID, passwordHash: String) {
        Users.update({ Users.id eq userId }) { it[Users.passwordHash] = passwordHash }
    }

    override fun replacePassword(userId: UUID, oldHash: String, newHash: String): Boolean =
        Users.update({ (Users.id eq userId) and (Users.passwordHash eq oldHash) }) { it[passwordHash] = newHash } > 0

    override fun deleteUser(id: UUID) {
        Users.deleteWhere { Users.id eq id }
    }

    override fun findChallenge(id: UUID): ChallengeRecord? =
        Challenges.selectAll().where { Challenges.id eq id }.forUpdate().singleOrNull()?.toChallenge()

    override fun addChallenge(challenge: ChallengeRecord) {
        Challenges.insert {
            it[id] = challenge.id
            it.set(challenge)
        }
    }

    override fun updateChallenge(challenge: ChallengeRecord) {
        Challenges.update({ Challenges.id eq challenge.id }) { it.set(challenge) }
    }

    override fun deleteChallenge(id: UUID) {
        Challenges.deleteWhere { Challenges.id eq id }
    }

    override fun deleteChallenges(email: String) {
        Challenges.deleteWhere { Challenges.email eq email }
    }

    override fun findSession(id: UUID): SessionRecord? =
        Sessions.selectAll().where { Sessions.id eq id }.forUpdate().singleOrNull()?.toSession()

    override fun addSession(session: SessionRecord) {
        Sessions.insert {
            it[id] = session.id
            it.set(session)
        }
    }

    override fun updateSession(session: SessionRecord) {
        Sessions.update({ Sessions.id eq session.id }) { it.set(session) }
    }

    override fun revokeSessions(userId: UUID, time: Instant, except: UUID?) {
        val isActive = (Sessions.userId eq userId) and Sessions.revokedAt.isNull()
        Sessions.update({ if (except == null) isActive else isActive and (Sessions.id neq except) }) {
            it[revokedAt] = time.toColumn()
        }
    }

    override fun findPasswordReset(id: UUID): PasswordResetRecord? =
        PasswordResets.selectAll().where { PasswordResets.id eq id }.forUpdate().singleOrNull()?.let {
            PasswordResetRecord(
                id = it[PasswordResets.id],
                userId = it[PasswordResets.userId],
                tokenHash = it[PasswordResets.tokenHash],
                issuedAt = it[PasswordResets.issuedAt].toInstant(),
            )
        }

    override fun addPasswordReset(reset: PasswordResetRecord) {
        PasswordResets.insert {
            it[id] = reset.id
            it[userId] = reset.userId
            it[tokenHash] = reset.tokenHash
            it[issuedAt] = reset.issuedAt.toColumn()
        }
    }

    override fun deletePasswordResets(userId: UUID) {
        PasswordResets.deleteWhere { PasswordResets.userId eq userId }
    }

    override fun attempts(email: String, kind: AttemptKind, now: Instant): AttemptsRecord {
        // Insert first, then lock: two first attempts at once would otherwise both find nothing to lock.
        Attempts.insertIgnore {
            it[Attempts.email] = email
            it[Attempts.kind] = kind
            it[startedAt] = now.toColumn()
            it[count] = 0
        }
        return Attempts.selectAll().where { isFor(email, kind) }.forUpdate().single().let {
            AttemptsRecord(
                email = it[Attempts.email],
                kind = it[Attempts.kind],
                startedAt = it[Attempts.startedAt].toInstant(),
                count = it[Attempts.count],
            )
        }
    }

    override fun updateAttempts(attempts: AttemptsRecord) {
        Attempts.update({ isFor(attempts.email, attempts.kind) }) {
            it[startedAt] = attempts.startedAt.toColumn()
            it[count] = attempts.count
        }
    }

    override fun deleteAttempts(email: String, kind: AttemptKind) {
        Attempts.deleteWhere { isFor(email, kind) }
    }

    private fun isFor(email: String, kind: AttemptKind): Op<Boolean> =
        (Attempts.email eq email) and (Attempts.kind eq kind)

    override fun deleteChallengesIssuedBefore(time: Instant) {
        Challenges.deleteWhere { issuedAt less time.toColumn() }
    }

    override fun deleteSessionsRefreshedBefore(time: Instant) {
        Sessions.deleteWhere { refreshedAt less time.toColumn() }
    }

    override fun deletePasswordResetsIssuedBefore(time: Instant) {
        PasswordResets.deleteWhere { issuedAt less time.toColumn() }
    }

    override fun deleteAttemptsStartedBefore(time: Instant) {
        Attempts.deleteWhere { startedAt less time.toColumn() }
    }

    private fun UpdateBuilder<*>.set(person: PersonalData) {
        this[Users.firstName] = person.firstName
        this[Users.lastName] = person.lastName
        this[Users.birthDate] = person.birthDate
        this[Users.country] = person.country
        this[Users.phone] = person.phone
    }

    private fun UpdateBuilder<*>.set(challenge: ChallengeRecord) {
        this[Challenges.purpose] = challenge.purpose
        this[Challenges.email] = challenge.email
        val person = challenge.newAccount?.person
        this[Challenges.firstName] = person?.firstName
        this[Challenges.lastName] = person?.lastName
        this[Challenges.birthDate] = person?.birthDate
        this[Challenges.country] = person?.country
        this[Challenges.phone] = person?.phone
        this[Challenges.passwordHash] = challenge.newAccount?.passwordHash
        this[Challenges.codeHash] = challenge.codeHash
        this[Challenges.issuedAt] = challenge.issuedAt.toColumn()
        this[Challenges.failedAttempts] = challenge.failedAttempts
    }

    private fun UpdateBuilder<*>.set(session: SessionRecord) {
        this[Sessions.userId] = session.userId
        this[Sessions.deviceName] = session.deviceName
        this[Sessions.refreshHash] = session.refreshHash
        this[Sessions.previousRefreshHash] = session.previousRefreshHash
        this[Sessions.refreshedAt] = session.refreshedAt.toColumn()
        this[Sessions.revokedAt] = session.revokedAt?.toColumn()
    }

    private fun ResultRow.toUser() = UserRecord(
        id = this[Users.id],
        email = this[Users.email],
        name = this[Users.name],
        person = PersonalData(
            firstName = this[Users.firstName],
            lastName = this[Users.lastName],
            birthDate = this[Users.birthDate],
            country = this[Users.country],
            phone = this[Users.phone],
        ),
        passwordHash = this[Users.passwordHash],
        createdAt = this[Users.createdAt].toInstant(),
    )

    private fun ResultRow.toChallenge(): ChallengeRecord {
        val person = this[Challenges.country]?.let { country ->
            PersonalData(
                firstName = this[Challenges.firstName],
                lastName = this[Challenges.lastName],
                birthDate = this[Challenges.birthDate],
                country = country,
                phone = this[Challenges.phone],
            )
        }
        val passwordHash = this[Challenges.passwordHash]
        return ChallengeRecord(
            id = this[Challenges.id],
            purpose = this[Challenges.purpose],
            email = this[Challenges.email],
            newAccount = if (person != null && passwordHash != null) {
                ChallengeRecord.NewAccount(person, passwordHash)
            } else {
                null
            },
            codeHash = this[Challenges.codeHash],
            issuedAt = this[Challenges.issuedAt].toInstant(),
            failedAttempts = this[Challenges.failedAttempts],
        )
    }

    private fun ResultRow.toSession() = SessionRecord(
        id = this[Sessions.id],
        userId = this[Sessions.userId],
        deviceName = this[Sessions.deviceName],
        refreshHash = this[Sessions.refreshHash],
        previousRefreshHash = this[Sessions.previousRefreshHash],
        refreshedAt = this[Sessions.refreshedAt].toInstant(),
        revokedAt = this[Sessions.revokedAt]?.toInstant(),
    )
}

/** `timestamptz` with an explicit offset: the time zone of the server's machine never matters. */
private fun Instant.toColumn(): OffsetDateTime = atOffset(ZoneOffset.UTC)

private object Users : Table("auth_user") {
    val id = javaUUID("id")
    val email = text("email")
    val name = text("name")
    val firstName = text("first_name").nullable()
    val lastName = text("last_name").nullable()
    val birthDate = date("birth_date").nullable()
    val country = enumerationByName<Country>("country", length = 2)
    val phone = text("phone").nullable()
    val passwordHash = text("password_hash")
    val createdAt = timestampWithTimeZone("created_at")
}

private object Challenges : Table("auth_challenge") {
    val id = javaUUID("id")
    val purpose = enumerationByName<ChallengePurpose>("purpose", length = 10)
    val email = text("email")
    val firstName = text("first_name").nullable()
    val lastName = text("last_name").nullable()
    val birthDate = date("birth_date").nullable()
    val country = enumerationByName<Country>("country", length = 2).nullable()
    val phone = text("phone").nullable()
    val passwordHash = text("password_hash").nullable()
    val codeHash = text("code_hash")
    val issuedAt = timestampWithTimeZone("issued_at")
    val failedAttempts = integer("failed_attempts")
}

private object Sessions : Table("auth_session") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val deviceName = text("device_name")
    val refreshHash = text("refresh_hash")
    val previousRefreshHash = text("previous_refresh_hash").nullable()
    val refreshedAt = timestampWithTimeZone("refreshed_at")
    val revokedAt = timestampWithTimeZone("revoked_at").nullable()
}

private object PasswordResets : Table("auth_password_reset") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val tokenHash = text("token_hash")
    val issuedAt = timestampWithTimeZone("issued_at")
}

private object Attempts : Table("auth_attempts") {
    val email = text("email")
    val kind = enumerationByName<AttemptKind>("kind", length = 10)
    val startedAt = timestampWithTimeZone("started_at")
    val count = integer("count")
}
