package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import io.github.patrikstar.plaza.feature.banking.domain.PaymentCode
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The one-time codes of large payments (ADR-030), one per payment key, kept in memory: a code doesn't outlive the
 * process, like an SMS code wouldn't outlive its few minutes. Lock-free (ADR-024): one immutable map, compare-and-set.
 */
internal class PaymentCodes(
    private val clock: Clock,
    private val newCode: () -> String,
) {
    private class Issued(val code: String, val expiresAt: Instant, val attemptsLeft: Int)

    private val issued = MutableStateFlow<Map<String, Issued>>(emptyMap())

    /** A new code for [key]; it replaces an older one, with fresh attempts. */
    fun issue(key: String): PaymentCode {
        val code = newCode()
        val now = clock.now()
        issued.update { all ->
            all.filterValues { it.expiresAt > now } +
                (key to Issued(code, now + LIFETIME, BankingErrorCodes.MAX_CODE_ATTEMPTS))
        }
        return PaymentCode(length = code.length, demoCode = code)
    }

    /**
     * `null` when [code] is [key]'s code; otherwise the error code. A wrong code spends an attempt; the last wrong
     * attempt spends the code. The code stays valid until [consume]: a payment that then fails (low balance) can be
     * sent again with it.
     */
    fun check(key: String, code: String?): String? {
        if (code == null) return BankingErrorCodes.CODE_REQUIRED
        val now = clock.now()
        while (true) {
            val all = issued.value
            val current = all[key]?.takeIf { it.expiresAt > now } ?: return BankingErrorCodes.CODE_EXPIRED
            if (current.code == code) return null
            val left = current.attemptsLeft - 1
            val next = if (left > 0) all + (key to Issued(current.code, current.expiresAt, left)) else all - key
            if (issued.compareAndSet(all, next)) return BankingErrorCodes.CODE_INVALID
        }
    }

    /** The payment was sent: its code can't be used again. */
    fun consume(key: String) {
        issued.update { it - key }
    }

    private companion object {
        val LIFETIME = 5.minutes
    }
}
