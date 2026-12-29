package io.github.patrikstar.plaza.server.split

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * What a group's QR code holds: a secret and nothing about the group. The database keeps only [hash]; a fast one is enough for
 * 128 random bits.
 */
@JvmInline
internal value class JoinCode(val value: String) {
    val hash: String
        get() = MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray()).let(encoder::encodeToString)

    companion object {
        private const val RANDOM_BYTES = 16
        private val encoder = Base64.getUrlEncoder().withoutPadding()

        fun create(random: SecureRandom): JoinCode =
            JoinCode(ByteArray(RANDOM_BYTES).also(random::nextBytes).let(encoder::encodeToString))
    }
}
