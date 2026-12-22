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
    private val attempts: MutableMap<String, AttemptsRecord> = mutableMapOf(),
) : AuthRecords {
    fun copy() = InMemoryAuthRecords(
        users.toMutableMap(),
        challenges.toMutableMap(),
        sessions.toMutableMap(),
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

    override fun deleteUser(id: UUID) {
        users -= id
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

    override fun findSession(id: UUID): SessionRecord? = sessions[id]

    override fun addSession(session: SessionRecord) {
        sessions[session.id] = session
    }

    override fun updateSession(session: SessionRecord) {
        sessions[session.id] = session
    }

    override fun attempts(email: String, now: Instant): AttemptsRecord =
        attempts.getOrPut(email) { AttemptsRecord(email, now, count = 0) }

    override fun updateAttempts(attempts: AttemptsRecord) {
        this.attempts[attempts.email] = attempts
    }

    override fun deleteChallengesIssuedBefore(time: Instant) {
        challenges.values.removeAll { it.issuedAt < time }
    }

    override fun deleteSessionsRefreshedBefore(time: Instant) {
        sessions.values.removeAll { it.refreshedAt < time }
    }

    override fun deleteAttemptsStartedBefore(time: Instant) {
        attempts.values.removeAll { it.startedAt < time }
    }
}
