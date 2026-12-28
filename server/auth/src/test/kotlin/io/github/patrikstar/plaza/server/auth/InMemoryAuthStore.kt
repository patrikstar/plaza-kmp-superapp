package io.github.patrikstar.plaza.server.auth

import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One transaction at a time, undone if it throws: what the rules of [AuthService] rely on. */
internal class InMemoryAuthStore : AuthStore {
    private val mutex = Mutex()
    private var records = InMemoryAuthRecords()

    override suspend fun <R> transaction(block: AuthRecords.() -> R): R = mutex.withLock {
        val changed = records.copy()
        changed.block().also { records = changed }
    }
}

private class InMemoryAuthRecords(
    private val users: MutableMap<UUID, UserRecord> = mutableMapOf(),
    private val challenges: MutableMap<UUID, ChallengeRecord> = mutableMapOf(),
    private val sessions: MutableMap<UUID, SessionRecord> = mutableMapOf(),
    private val passwordResets: MutableMap<UUID, PasswordResetRecord> = mutableMapOf(),
    private val attempts: MutableMap<Pair<String, AttemptKind>, AttemptsRecord> = mutableMapOf(),
) : AuthRecords {
    fun copy() = InMemoryAuthRecords(
        users.toMutableMap(),
        challenges.toMutableMap(),
        sessions.toMutableMap(),
        passwordResets.toMutableMap(),
        attempts.toMutableMap(),
    )

    override fun findUser(email: String): UserRecord? = users.values.find { it.email == email }

    override fun findUser(id: UUID): UserRecord? = users[id]

    override fun findUsers(ids: Collection<UUID>): List<UserRecord> = ids.mapNotNull(users::get)

    override fun addUser(user: UserRecord): Boolean {
        if (findUser(user.email) != null) return false
        users[user.id] = user
        return true
    }

    override fun lockUser(id: UUID): UserRecord? = users[id]

    override fun updatePerson(userId: UUID, name: String, person: PersonalData) {
        users.computeIfPresent(userId) { _, user ->
            UserRecord(user.id, user.email, name, person, user.passwordHash, user.createdAt)
        }
    }

    override fun updatePassword(userId: UUID, passwordHash: String) {
        users.computeIfPresent(userId) { _, user ->
            UserRecord(user.id, user.email, user.name, user.person, passwordHash, user.createdAt)
        }
    }

    override fun replacePassword(userId: UUID, oldHash: String, newHash: String): Boolean {
        if (users[userId]?.passwordHash != oldHash) return false
        updatePassword(userId, newHash)
        return true
    }

    override fun deleteUser(id: UUID) {
        users -= id
        passwordResets.values.removeAll { it.userId == id }
        sessions.values.removeAll { it.userId == id }
    }

    override fun findChallenge(id: UUID): ChallengeRecord? = challenges[id]

    override fun addChallenge(challenge: ChallengeRecord) {
        challenges[challenge.id] = challenge
    }

    override fun updateChallenge(challenge: ChallengeRecord) {
        challenges[challenge.id] = challenge
    }

    override fun deleteChallenge(id: UUID) {
        challenges -= id
    }

    override fun deleteChallenges(email: String) {
        challenges.values.removeAll { it.email == email }
    }

    override fun findSession(id: UUID): SessionRecord? = sessions[id]

    override fun addSession(session: SessionRecord) {
        sessions[session.id] = session
    }

    override fun updateSession(session: SessionRecord) {
        sessions[session.id] = session
    }

    override fun revokeSessions(userId: UUID, time: Instant, except: UUID?) {
        sessions.replaceAll { id, session ->
            val isRevoked = session.userId == userId && session.revokedAt == null && id != except
            if (isRevoked) session.copy(revokedAt = time) else session
        }
    }

    override fun findPasswordReset(id: UUID): PasswordResetRecord? = passwordResets[id]

    override fun addPasswordReset(reset: PasswordResetRecord) {
        passwordResets[reset.id] = reset
    }

    override fun deletePasswordResets(userId: UUID) {
        passwordResets.values.removeAll { it.userId == userId }
    }

    override fun attempts(email: String, kind: AttemptKind, now: Instant): AttemptsRecord =
        attempts.getOrPut(email to kind) { AttemptsRecord(email, kind, now, count = 0) }

    override fun updateAttempts(attempts: AttemptsRecord) {
        this.attempts[attempts.email to attempts.kind] = attempts
    }

    override fun deleteAttempts(email: String, kind: AttemptKind) {
        attempts -= email to kind
    }

    override fun deleteChallengesIssuedBefore(time: Instant) {
        challenges.values.removeAll { it.issuedAt < time }
    }

    override fun deleteSessionsRefreshedBefore(time: Instant) {
        sessions.values.removeAll { it.refreshedAt < time }
    }

    override fun deletePasswordResetsIssuedBefore(time: Instant) {
        passwordResets.values.removeAll { it.issuedAt < time }
    }

    override fun deleteAttemptsStartedBefore(time: Instant) {
        attempts.values.removeAll { it.startedAt < time }
    }
}
