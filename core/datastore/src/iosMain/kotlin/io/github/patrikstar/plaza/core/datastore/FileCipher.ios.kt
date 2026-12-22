package io.github.patrikstar.plaza.core.datastore

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.refTo
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFNumberIntType
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Security.SecItemCopyMatching
import platform.Security.SecKeyCopyPublicKey
import platform.Security.SecKeyCreateDecryptedData
import platform.Security.SecKeyCreateEncryptedData
import platform.Security.SecKeyCreateRandomKey
import platform.Security.SecKeyRef
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrApplicationTag
import platform.Security.kSecAttrIsPermanent
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPrivate
import platform.Security.kSecAttrKeySizeInBits
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeECSECPrimeRandom
import platform.Security.kSecClass
import platform.Security.kSecClassKey
import platform.Security.kSecKeyAlgorithmECIESEncryptionCofactorX963SHA256AESGCM
import platform.Security.kSecPrivateKeyAttrs
import platform.Security.kSecReturnRef

public actual fun deviceFileCipher(keyName: String): FileCipher = KeychainFileCipher(keyName)

/**
 * ECIES with AES-GCM: a new AES key per encryption, itself encrypted for a P-256 key pair in the Keychain. The system
 * offers no plain AES-GCM to Kotlin (CryptoKit is Swift only), and this algorithm notices changed bytes just as well.
 */
@OptIn(ExperimentalForeignApi::class)
private class KeychainFileCipher(private val keyName: String) : FileCipher {

    private val algorithm = kSecKeyAlgorithmECIESEncryptionCofactorX963SHA256AESGCM

    override fun encrypt(plain: ByteArray): ByteArray = (savedKey() ?: newKey()).use { privateKey ->
        checkNotNull(SecKeyCopyPublicKey(privateKey)) { "No public key for '$keyName'" }.use { publicKey ->
            plain.toCFData().use { data ->
                val encrypted = SecKeyCreateEncryptedData(publicKey, algorithm, data, null)
                checkNotNull(encrypted) { "Can't encrypt with '$keyName'" }.use { it.toByteArray() }
            }
        }
    }

    override fun decrypt(encrypted: ByteArray): ByteArray =
        checkNotNull(savedKey()) { "No key '$keyName'" }.use { privateKey ->
            encrypted.toCFData().use { data ->
                val plain = SecKeyCreateDecryptedData(privateKey, algorithm, data, null)
                checkNotNull(plain) { "Can't decrypt with '$keyName'" }.use { it.toByteArray() }
            }
        }

    private fun savedKey(): SecKeyRef? = withTag { tag ->
        withDictionary(
            kSecClass to kSecClassKey,
            kSecAttrKeyType to kSecAttrKeyTypeECSECPrimeRandom,
            kSecAttrKeyClass to kSecAttrKeyClassPrivate,
            kSecAttrApplicationTag to tag,
            kSecReturnRef to kCFBooleanTrue,
        ) { query ->
            memScoped {
                val found = alloc<CFTypeRefVar>()
                when (val status = SecItemCopyMatching(query, found.ptr)) {
                    errSecSuccess -> {
                        val key: SecKeyRef? = found.value?.reinterpret()
                        key
                    }
                    errSecItemNotFound -> null
                    // A locked Keychain must not look like a missing key: a new one would make the file unreadable.
                    else -> error("Keychain status $status for '$keyName'")
                }
            }
        }
    }

    private fun newKey(): SecKeyRef = withTag { tag ->
        withDictionary(
            kSecAttrIsPermanent to kCFBooleanTrue,
            kSecAttrApplicationTag to tag,
            kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        ) { privateKeyAttributes ->
            keySize().use { size ->
                withDictionary(
                    kSecAttrKeyType to kSecAttrKeyTypeECSECPrimeRandom,
                    kSecAttrKeySizeInBits to size,
                    kSecPrivateKeyAttrs to privateKeyAttributes,
                ) { attributes -> checkNotNull(SecKeyCreateRandomKey(attributes, null)) { "Can't make '$keyName'" } }
            }
        }
    }

    private fun <R> withTag(block: (CFDataRef) -> R): R = keyName.encodeToByteArray().toCFData().use(block)

    private fun keySize(): CFTypeRef = memScoped {
        val bits = alloc<IntVar>().apply { value = KEY_BITS }
        checkNotNull(CFNumberCreate(null, kCFNumberIntType, bits.ptr))
    }

    private companion object {
        const val KEY_BITS = 256
    }
}

/** Core Foundation objects from a `Create` or `Copy` function are ours to release. */
@OptIn(ExperimentalForeignApi::class)
private inline fun <T : CFTypeRef, R> T.use(block: (T) -> R): R = try {
    block(this)
} finally {
    CFRelease(this)
}

@OptIn(ExperimentalForeignApi::class)
private fun <R> withDictionary(vararg entries: Pair<CFStringRef?, CFTypeRef?>, block: (CFDictionaryRef) -> R): R {
    val dictionary = CFDictionaryCreateMutable(
        null,
        0,
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr,
    )
    return checkNotNull(dictionary).use {
        entries.forEach { (key, value) -> CFDictionaryAddValue(it, key, value) }
        block(it)
    }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalUnsignedTypes::class)
private fun ByteArray.toCFData(): CFDataRef {
    // An empty array has no first element to point at.
    val bytes = if (isEmpty()) null else asUByteArray().refTo(0)
    return checkNotNull(CFDataCreate(null, bytes, size.toLong()))
}

@OptIn(ExperimentalForeignApi::class)
private fun CFDataRef.toByteArray(): ByteArray {
    val size = CFDataGetLength(this).toInt()
    return CFDataGetBytePtr(this)?.readBytes(size) ?: ByteArray(0)
}
