package io.github.patrikstar.plaza.server.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Instant
import java.util.Base64
import java.util.UUID
import kotlin.time.toJavaDuration

/**
 * Access tokens: signed JWTs, checked without the database. That makes every request cheap, and means a deleted
 * account's token works until it expires, [AuthRules.ACCESS_TOKEN_LIFETIME] at most.
 */
internal class AccessTokens(secret: String, private val clock: Clock) {
    private val algorithm = Algorithm.HMAC256(secret)

    val verifier: JWTVerifier =
        (JWT.require(algorithm).withIssuer(ISSUER) as JWTVerifier.BaseVerification).build(clock)

    fun create(userId: UUID, now: Instant): String = JWT.create()
        .withIssuer(ISSUER)
        .withSubject(userId.toString())
        .withIssuedAt(now)
        .withExpiresAt(now + AuthRules.ACCESS_TOKEN_LIFETIME.toJavaDuration())
        .sign(algorithm)

    private companion object {
        const val ISSUER = "plaza"
    }
}

/**
 * A refresh token, `<session id>.<random secret>`. The id finds the session even when the secret is an old one, which
 * is how a stolen token is noticed. The database keeps only [hash]; a fast one is enough for 256 random bits.
 */
internal class RefreshToken private constructor(val sessionId: UUID, private val secret: String) {

    val value: String get() = "$sessionId$SEPARATOR$secret"

    val hash: String
        get() = MessageDigest.getInstance("SHA-256").digest(secret.encodeToByteArray()).let(encoder::encodeToString)

    companion object {
        private const val SEPARATOR = '.'
        private const val SECRET_BYTES = 32
        private val encoder = Base64.getUrlEncoder().withoutPadding()

        fun create(sessionId: UUID, random: SecureRandom): RefreshToken =
            RefreshToken(sessionId, ByteArray(SECRET_BYTES).also(random::nextBytes).let(encoder::encodeToString))

        /** `null` if [value] doesn't look like a refresh token. */
        fun parse(value: String): RefreshToken? {
            val sessionId = parseUuid(value.substringBefore(SEPARATOR, missingDelimiterValue = "")) ?: return null
            return RefreshToken(sessionId, value.substringAfter(SEPARATOR))
        }
    }
}

internal fun parseUuid(value: String): UUID? = try {
    UUID.fromString(value)
} catch (_: IllegalArgumentException) {
    null
}
