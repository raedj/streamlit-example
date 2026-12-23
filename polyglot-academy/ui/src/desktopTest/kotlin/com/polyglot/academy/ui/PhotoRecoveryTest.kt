package com.polyglot.academy.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.ui.navigation.Route
import com.polyglot.academy.ui.navigation.Tab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

/** ENG-12: a photo the camera returns after Android closed the app is opened for import, not lost. */
@OptIn(ExperimentalTestApi::class)
class PhotoRecoveryTest {
    private fun androidx.compose.ui.test.ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    @Test fun aPhotoThatCameBackAfterTheAppWasClosedOpensForImport() = runDesktopComposeUiTest(800, 1700) {
        val app = TestApp(); app.profile(learn = LanguageCode.ARABIC)
        val recovered = MutableStateFlow<ByteArray?>(null)
        val camera = object : com.polyglot.academy.ui.app.PlatformUi by com.polyglot.academy.ui.platform.DesktopPlatformUi() {
            override val canTakePhoto = true
            override val recoveredPhoto: StateFlow<ByteArray?> get() = recovered
            override fun clearRecoveredPhoto() { recovered.value = null }
        }
        // The restored screen is the library, where the learner had tapped "Take a photo".
        setContent { AppUnderTest(app, listOf(Route.TabRoot(Tab.ME), Route.Library), camera) }
        waitForText("Take a photo")
        recovered.value = PhotoTestImages.jpeg(200, 100)
        waitForText("Crop the photo")
        assertEquals(200 to 100, com.polyglot.academy.ui.feature.me.PendingPhoto.bytes?.let { PhotoTestImages.size(it) })
        assertEquals(null, recovered.value, "the photo is handed over once")
    }
}
