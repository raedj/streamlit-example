package com.polyglot.academy.ui

import com.polyglot.academy.ui.i18n.ArabicStrings
import com.polyglot.academy.ui.i18n.EnglishStrings
import com.polyglot.academy.ui.i18n.K
import kotlin.test.Test
import kotlin.test.assertTrue

/** BUG-12: on a phone the local-server help suggests only addresses Android lets the app reach. */
class LocalServerHelpTest {
    @Test fun phoneHelpNamesOnlyAddressesThePhoneAllows() {
        for (table in listOf(EnglishStrings.table, ArabicStrings.table)) {
            val text = table.getValue(K.PROV_LOCAL_404_PHONE)
            val plain = Regex("""http://([^:/\s)]+)""").findAll(text).map { it.groupValues[1] }.toList()
            assertTrue(plain.isNotEmpty() && plain.all { it == "127.0.0.1" || it == "localhost" }, text)
            assertTrue("https://" in text, text)
        }
    }
}
