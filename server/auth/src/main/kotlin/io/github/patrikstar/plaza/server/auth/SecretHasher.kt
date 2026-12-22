package io.github.patrikstar.plaza.server.auth

import com.password4j.Argon2Function
import com.password4j.Password
import com.password4j.types.Argon2

/**
 * Hashes for secrets people type: passwords and codes. Slow on purpose (Argon2id, the minimum OWASP recommends), so a
 * stolen database doesn't give them away.
 */
internal interface SecretHasher {
    fun hash(secret: String): String
    fun matches(secret: String, hash: String): Boolean
}

internal object Argon2Hasher : SecretHasher {
    private val argon2 = Argon2Function.getInstance(
        MEMORY_KIB,
        ITERATIONS,
        PARALLELISM,
        HASH_BYTES,
        Argon2.ID,
    )

    override fun hash(secret: String): String = Password.hash(secret).addRandomSalt(SALT_BYTES).with(argon2).result

    /** The hash carries its own parameters, so raising ours keeps old hashes valid. */
    override fun matches(secret: String, hash: String): Boolean =
        Password.check(secret, hash).with(Argon2Function.getInstanceFromHash(hash))

    private const val MEMORY_KIB = 19_456
    private const val ITERATIONS = 2
    private const val PARALLELISM = 1
    private const val HASH_BYTES = 32
    private const val SALT_BYTES = 16
}
