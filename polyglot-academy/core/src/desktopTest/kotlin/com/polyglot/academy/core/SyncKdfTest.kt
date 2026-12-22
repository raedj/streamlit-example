package com.polyglot.academy.core

import com.polyglot.academy.core.sync.SyncEnvelope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** ENG-18 (S-4): new sync files use 600,000 PBKDF2 rounds; files written with the old count still open. */
class SyncKdfTest {
    @Test fun newFilesUseTheOwaspCountAndOldFilesStillOpen() {
        val sealed = SyncEnvelope.seal("{\"a\":1}", "a long passphrase")
        assertEquals(600_000, Json.parseToJsonElement(sealed.decodeToString()).jsonObject["iterations"]!!.jsonPrimitive.content.toInt())
        val old = SyncEnvelope.seal("{\"a\":2}", "a long passphrase", iterations = 210_000)
        assertEquals("{\"a\":2}", SyncEnvelope.open(old, "a long passphrase"))
    }
}
