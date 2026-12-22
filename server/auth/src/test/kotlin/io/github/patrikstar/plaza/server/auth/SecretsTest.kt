package io.github.patrikstar.plaza.server.auth

import com.auth0.jwt.exceptions.JWTVerificationException
import com.auth0.jwt.exceptions.TokenExpiredException
import io.github.patrikstar.plaza.server.common.Argon2Hasher
import java.security.SecureRandom
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SecretsTest {

    private val issuedAt = Instant.parse("2026-12-22T10:00:00Z")
    private val userId = UUID.randomUUID()

    @Test
    fun argon2MatchesOnlyTheSameSecret() {
        val hash = Argon2Hasher.hash("correct horse")

        assertTrue(hash.startsWith("\$argon2id\$"))
        assertTrue(Argon2Hasher.matches("correct horse", hash))
        assertFalse(Argon2Hasher.matches("correct horsf", hash))
        assertNotEquals(hash, Argon2Hasher.hash("correct horse"))
    }

    @Test
    fun anAccessTokenNamesItsUserForFifteenMinutes() {
        val token = tokensAt(issuedAt).create(userId, issuedAt)

        assertEquals(userId.toString(), tokensAt(issuedAt.plusSeconds(899)).verifier.verify(token).subject)
        assertFailsWith<TokenExpiredException> { tokensAt(issuedAt.plusSeconds(901)).verifier.verify(token) }
    }

    @Test
    fun anAccessTokenOfAnotherServerIsRefused() {
        val token = tokensAt(issuedAt, secret = "the secret of a different server").create(userId, issuedAt)

        assertFailsWith<JWTVerificationException> { tokensAt(issuedAt).verifier.verify(token) }
    }

    @Test
    fun aRefreshTokenSurvivesBeingSent() {
        val token = RefreshToken.create(userId, SecureRandom())

        val parsed = assertNotNullToken(token.value)

        assertEquals(token.sessionId, parsed.sessionId)
        assertEquals(token.hash, parsed.hash)
        assertFalse(token.value.contains(token.hash))
    }

    private fun assertNotNullToken(value: String): RefreshToken = checkNotNull(RefreshToken.parse(value))

    private fun tokensAt(now: Instant, secret: String = "a secret that is only for these tests") =
        AccessTokens(secret, Clock.fixed(now, ZoneOffset.UTC))
}
