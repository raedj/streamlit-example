package com.polyglot.academy.android

import com.polyglot.academy.core.repo.SecretRead
import com.polyglot.academy.core.repo.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Where the encrypted values are kept (a private SharedPreferences file on Android). */
interface SecretPrefs {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
    fun keys(): Set<String>
}

/** The device key: the one already made, or a new one (which replaces any other under the same name). */
interface KeySource {
    fun existing(): SecretKey?
    fun create(): SecretKey
}

/**
 * Secrets encrypted with AES-256-GCM (12-byte IV, then ciphertext and tag, in Base64).
 * ENG-15: the device key is looked up or made under a lock, so two first saves at the same
 * moment cannot each make a key and leave the first value undecryptable; and a value that is
 * there but can no longer be decrypted reads as [SecretRead.Unreadable], not as "no key".
 */
class AesGcmSecretStore(
    private val prefs: SecretPrefs,
    private val keys: KeySource,
    override val protectionDescription: String,
) : SecretStore {
    private val lock = Any()

    private fun key(): SecretKey = synchronized(lock) { keys.existing() ?: keys.create() }

    override suspend fun read(key: String): SecretRead = withContext(Dispatchers.IO) {
        val stored = prefs.get(key) ?: return@withContext SecretRead.Missing
        runCatching {
            val bytes = Base64.getDecoder().decode(stored)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
        }.fold({ SecretRead.Present(it) }, { SecretRead.Unreadable })
    }

    override suspend fun get(key: String): String? = (read(key) as? SecretRead.Present)?.value

    override suspend fun put(key: String, value: String) = withContext(Dispatchers.IO) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        prefs.put(key, Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))))
    }

    override suspend fun remove(key: String) = withContext(Dispatchers.IO) { prefs.remove(key) }
    override suspend fun keys(): Set<String> = prefs.keys()
}
