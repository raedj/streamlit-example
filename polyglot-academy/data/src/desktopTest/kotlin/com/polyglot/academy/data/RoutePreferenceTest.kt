package com.polyglot.academy.data

import com.polyglot.academy.core.ai.AiCapability
import com.polyglot.academy.core.ai.RoutePreference
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The per-feature route preference (ADVISORY_BOARD REC-015) is saved and reaches the router. */
class RoutePreferenceTest {
    private val clock = FixedTimeSource(1_761_300_000_000L)
    private val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
    private val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())

    @Test
    fun aFeaturePreferenceIsSavedAndUsedOnlyForThatFeature() = runBlocking<Unit> {
        assertEquals(RoutePreference.AS_CHOSEN, app.providers.routingContext(capability = AiCapability.TRANSLATION).preference)
        app.providers.setRoutePreference(AiCapability.TRANSLATION, RoutePreference.LOCAL_ONLY)
        assertEquals(RoutePreference.LOCAL_ONLY, app.providers.routingContext(capability = AiCapability.TRANSLATION).preference)
        assertEquals(RoutePreference.AS_CHOSEN, app.providers.routingContext(capability = AiCapability.CHAT).preference)
        app.providers.setRoutePreference(AiCapability.TRANSLATION, RoutePreference.AS_CHOSEN)
        assertTrue(store.currentSettings().aiRoutePreferences.isEmpty(), "as chosen is the default and is not stored")
    }
}
