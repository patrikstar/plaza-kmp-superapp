package io.github.patrikstar.plaza.feature.applock.data

import io.github.patrikstar.plaza.feature.applock.domain.ActionMark
import io.github.patrikstar.plaza.feature.applock.domain.LockProtection
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * The lock file's schema (the format rules of ADR-025): field numbers are the format, never reused or renumbered, every
 * field has a default. The file is encrypted.
 *
 * The PIN is not hashed: with 10,000 possible values a hash protects nothing once the file can be read. A plain class, not a
 * data class: a generated `toString()` would put the PIN into any log line that mentions it.
 *
 * @property pin empty when there is none.
 * @property lastActionAt epoch milliseconds, `0` when unknown.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal class StoredLock(
    @ProtoNumber(1) val pin: String = "",
    @ProtoNumber(2) val failedAttempts: Int = 0,
    @ProtoNumber(3) val isBiometricsOn: Boolean = false,
    @ProtoNumber(4) val lastActionUptime: Long = 0,
    @ProtoNumber(5) val lastActionAt: Long = 0,
) {
    val attemptsLeft: Int get() = (LockProtection.MAX_ATTEMPTS - failedAttempts).coerceAtLeast(0)

    fun toProtection() = LockProtection(
        hasPin = pin.isNotEmpty(),
        isBiometricsOn = isBiometricsOn,
        attemptsLeft = attemptsLeft,
    )

    fun toActionMark(): ActionMark? = if (lastActionAt == 0L) {
        null
    } else {
        ActionMark(lastActionUptime.milliseconds, Instant.fromEpochMilliseconds(lastActionAt))
    }

    fun withPin(pin: String) = StoredLock(pin, failedAttempts = 0, isBiometricsOn, lastActionUptime, lastActionAt)

    fun withFailedAttempts(count: Int) = StoredLock(pin, count, isBiometricsOn, lastActionUptime, lastActionAt)

    fun withBiometrics(isOn: Boolean) = StoredLock(pin, failedAttempts, isOn, lastActionUptime, lastActionAt)

    fun withoutPin() = StoredLock(lastActionUptime = lastActionUptime, lastActionAt = lastActionAt)

    fun withLastAction(mark: ActionMark) = StoredLock(
        pin,
        failedAttempts,
        isBiometricsOn,
        lastActionUptime = mark.uptime.inWholeMilliseconds,
        lastActionAt = mark.at.toEpochMilliseconds(),
    )

    companion object {
        val Empty = StoredLock()
    }
}
