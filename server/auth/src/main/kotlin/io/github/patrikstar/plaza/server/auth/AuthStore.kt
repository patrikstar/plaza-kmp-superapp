package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.shared.kernel.Country
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The auth tables. A separate interface, so the rules in [AuthService] are tested without a database too. */
internal interface AuthStore {
    /** Runs [block] as one transaction: if it throws, nothing it wrote is kept. */
    suspend fun <R> transaction(block: AuthRecords.() -> R): R
}

/** Reads marked "locks" hold the row until the transaction ends, so two requests can't both act on the same state. */
internal interface AuthRecords {
    fun findUser(email: String): UserRecord?
    fun findUser(id: UUID): UserRecord?
    fun findUsers(ids: Collection<UUID>): List<UserRecord>

    /** `false` if the email is taken. */
    fun addUser(user: UserRecord): Boolean

    /** Locks. */
    fun lockUser(id: UUID): UserRecord?

    fun updatePerson(userId: UUID, name: String, person: PersonalData)

    fun updatePassword(userId: UUID, passwordHash: String)

    /** `false`, and nothing changes, unless the password is still the one of [oldHash]. */
    fun replacePassword(userId: UUID, oldHash: String, newHash: String): Boolean

    /** With all of the user's sessions. */
    fun deleteUser(id: UUID)

    /** Locks. */
    fun findChallenge(id: UUID): ChallengeRecord?
    fun addChallenge(challenge: ChallengeRecord)
    fun updateChallenge(challenge: ChallengeRecord)
    fun deleteChallenge(id: UUID)
    fun deleteChallenges(email: String)

    /** Locks. */
    fun findSession(id: UUID): SessionRecord?
    fun addSession(session: SessionRecord)
    fun updateSession(session: SessionRecord)

    /** All but [except]. */
    fun revokeSessions(userId: UUID, time: Instant, except: UUID? = null)

    /** Locks. */
    fun findPasswordReset(id: UUID): PasswordResetRecord?
    fun addPasswordReset(reset: PasswordResetRecord)
    fun deletePasswordResets(userId: UUID)

    /** Locks; a new record starting at [now] if there is none. */
    fun attempts(email: String, kind: AttemptKind, now: Instant): AttemptsRecord
    fun updateAttempts(attempts: AttemptsRecord)
    fun deleteAttempts(email: String, kind: AttemptKind)

    fun deleteChallengesIssuedBefore(time: Instant)
    fun deleteSessionsRefreshedBefore(time: Instant)
    fun deletePasswordResetsIssuedBefore(time: Instant)
    fun deleteAttemptsStartedBefore(time: Instant)
}

/**
 * What a person said about themselves. Only the [country] is always there: older accounts were not asked for the rest. A
 * plain class: personal data must not get into a log through `toString()`.
 */
internal class PersonalData(
    val firstName: String?,
    val lastName: String?,
    val birthDate: LocalDate?,
    val country: Country,
    val phone: String?,
) {
    /** `null` unless both names are known. */
    val fullName: String? get() = if (firstName != null && lastName != null) "$firstName $lastName" else null
}

/** @property name what others see. */
internal class UserRecord(
    val id: UUID,
    val email: String,
    val name: String,
    val person: PersonalData,
    val passwordHash: String,
    val createdAt: Instant,
)

internal enum class ChallengePurpose { SIGN_IN, SIGN_UP, RESET }

/** @property newAccount what a sign-up creates; `null` for the other purposes, and for a sign-up with an email that is taken. */
internal data class ChallengeRecord(
    val id: UUID,
    val purpose: ChallengePurpose,
    val email: String,
    val newAccount: NewAccount?,
    val codeHash: String,
    val issuedAt: Instant,
    val failedAttempts: Int = 0,
) {
    data class NewAccount(val person: PersonalData, val passwordHash: String)
}

internal data class SessionRecord(
    val id: UUID,
    val userId: UUID,
    val deviceName: String,
    val refreshHash: String,
    val previousRefreshHash: String?,
    val refreshedAt: Instant,
    val revokedAt: Instant?,
)

/** Somebody typed the right code and may now set a new password. */
internal class PasswordResetRecord(val id: UUID, val userId: UUID, val tokenHash: String, val issuedAt: Instant)

internal data class AttemptsRecord(val email: String, val kind: AttemptKind, val startedAt: Instant, val count: Int)
