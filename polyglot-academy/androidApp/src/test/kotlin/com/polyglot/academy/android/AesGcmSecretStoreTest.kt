package com.polyglot.academy.android

import com.polyglot.academy.core.repo.SecretRead
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.test.Test
import kotlin.test.assertEquals

/** T6 on the JVM: the Android Keystore is replaced by a key source that behaves like it (a new key replaces the old one). */
class AesGcmSecretStoreTest {
    private class MapPrefs : SecretPrefs {
        val map = ConcurrentHashMap<String, String>()
        override fun get(key: String) = map[key]
        override fun put(key: String, value: String) { map[key] = value }
        override fun remove(key: String) { map.remove(key) }
        override fun keys() = map.keys.toSet()
    }

    /** Like the Keystore: making a key takes a moment, and a key made later replaces the earlier one. */
    private class SlowKeystore(private val bothLookedUp: CountDownLatch? = null) : KeySource {
        @Volatile var key: SecretKey? = null
        override fun existing(): SecretKey? = key.also { bothLookedUp?.countDown() }
        override fun create(): SecretKey {
            bothLookedUp?.await(300, TimeUnit.MILLISECONDS)
            return KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { key = it }
        }
    }

    @Test fun savesAndReadsBack() = runBlocking {
        val store = AesGcmSecretStore(MapPrefs(), SlowKeystore(), "test")
        store.put("a", "مفتاح-١٢٣ key")
        assertEquals("مفتاح-١٢٣ key", store.get("a"))
        assertEquals(SecretRead.Missing, store.read("b"))
        store.remove("a")
        assertEquals(SecretRead.Missing, store.read("a"))
    }

    @Test fun twoFirstSavesAtTheSameMomentBothStayReadable() = runBlocking {
        repeat(5) {
            val store = AesGcmSecretStore(MapPrefs(), SlowKeystore(CountDownLatch(2)), "test")
            listOf("openai" to "first-value", "gemini" to "second-value").map { (k, v) -> async(Dispatchers.IO) { store.put(k, v) } }.awaitAll()
            assertEquals("first-value", store.get("openai"))
            assertEquals("second-value", store.get("gemini"))
        }
    }

    @Test fun aValueTheDeviceCanNoLongerDecryptIsUnreadableNotMissing() = runBlocking {
        val keystore = SlowKeystore(); val prefs = MapPrefs()
        val store = AesGcmSecretStore(prefs, keystore, "test")
        store.put("openai", "value")
        keystore.create() // the device key was reset
        assertEquals(SecretRead.Unreadable, store.read("openai"))
        assertEquals(null, store.get("openai"))
        prefs.put("broken", "not base64 !!")
        assertEquals(SecretRead.Unreadable, store.read("broken"))
    }
}
