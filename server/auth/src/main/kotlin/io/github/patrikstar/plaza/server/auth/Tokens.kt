package io.github.patrikstar.plaza.server.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import io.github.patrikstar.plaza.server.common.parseUuid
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
 * A secret for the app to bring back, `<record id>.<random secret>`: a refresh token, or the permission to set a new
 * password. The id finds the record even when the secret is an old one, which is how a stolen refresh token is noticed.
 * The database keeps only [hash]; a fast one is enough for 256 random bits.
 */
internal class SecretToken private constructor(val recordId: UUID, private val secret: String) {

    val value: String get() = "$recordId$SEPARATOR$secret"

    val hash: String
        get() = MessageDigest.getInstance("SHA-256").digest(secret.encodeToByteArray()).let(encoder::encodeToString)

    companion object {
        private const val SEPARATOR = '.'
        private const val SECRET_BYTES = 32
        private val encoder = Base64.getUrlEncoder().withoutPadding()

        fun create(recordId: UUID, random: SecureRandom): SecretToken =
            SecretToken(recordId, ByteArray(SECRET_BYTES).also(random::nextBytes).let(encoder::encodeToString))

        /** `null` if [value] doesn't look like one. */
        fun parse(value: String): SecretToken? {
            val recordId = parseUuid(value.substringBefore(SEPARATOR, missingDelimiterValue = "")) ?: return null
            return SecretToken(recordId, value.substringAfter(SEPARATOR))
        }
    }
}
