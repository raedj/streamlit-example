package com.polyglot.academy.ui.app

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.polyglot.academy.core.model.AppSettings
import com.polyglot.academy.core.model.LearnerProfile
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.ui.navigation.Navigator
import kotlinx.coroutines.CancellationException

/** A file chosen through the platform picker. Text is decoded by the platform when the type is textual. */
/** A picked file: [text] for text formats, [bytes] for PDFs (other binaries carry neither). */
class PickedFile(val name: String, val mimeType: String, val sizeBytes: Long, val text: String?, val bytes: ByteArray? = null,
    /** A private copy of an audio or video file, for transcription on the device. */
    val localPath: String? = null)

/** UI-side platform hooks (permission dialogs, file picker, saving exports). */
interface PlatformUi {
    val canPickFiles: Boolean
    suspend fun pickFile(): PickedFile?
    suspend fun requestMicrophonePermission(): Boolean
    suspend fun requestNotificationPermission(): Boolean
    /** Whether notifications can be shown now. Never asks the learner anything. */
    fun notificationsAllowed(): Boolean = true
    /** Whether the system has animations turned off (MOT-04). Never asks anything; false where there is no such setting. */
    fun systemReducesMotion(): Boolean = false
    /** Saves an export and returns a human-readable location, or null if the user cancelled. */
    suspend fun saveExport(fileName: String, content: String): String?
    fun openAppSettings()
    val appVersion: String
    /** Nastaliq font for Urdu learning content; null uses the platform default (Naskh-style). */
    val urduFont: androidx.compose.ui.text.font.FontFamily? get() = null
    /** Deletes a private file the platform made (a copy of picked audio or video). */
    fun deleteLocalFile(path: String) {}
    /** True when a camera app can take a photo for import. */
    val canTakePhoto: Boolean get() = false
    /** Takes a photo with the system camera app: JPEG bytes, upright and scaled for reading text, or null if cancelled. */
    suspend fun takePhoto(): ByteArray? = null
    /**
     * A photo the camera app returned after Android had closed this screen or the whole app meanwhile (ENG-12),
     * so the request that waited for it is gone; the app opens it for import instead of dropping it.
     */
    val recoveredPhoto: kotlinx.coroutines.flow.StateFlow<ByteArray?> get() = NoRecoveredPhoto
    fun clearRecoveredPhoto() {}
    /** The screen now on top, by its route's name; debug builds group frame timing by it (MOT-06). */
    fun screenShown(name: String) {}
    /** Decodes an image for display, or null when the format is not readable. */
    fun decodeImage(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? = null
    /** Turns the image [quarterTurns] times clockwise, then keeps [crop] of the turned image; JPEG bytes, or null on failure. */
    suspend fun editImage(bytes: ByteArray, crop: com.polyglot.academy.ui.feature.me.CropRect, quarterTurns: Int): ByteArray? = null
    /** Plays a short mono 16-bit sound (the answer cues) without waiting for it; silent where unsupported. */
    fun playPcm(samples: ShortArray, sampleRate: Int) {}
}

private val NoRecoveredPhoto: kotlinx.coroutines.flow.StateFlow<ByteArray?> = kotlinx.coroutines.flow.MutableStateFlow(null)

object NoopPlatformUi : PlatformUi {
    override val canPickFiles = false
    override suspend fun pickFile(): PickedFile? = null
    override suspend fun requestMicrophonePermission() = false
    override suspend fun requestNotificationPermission() = false
    override suspend fun saveExport(fileName: String, content: String): String? = null
    override fun openAppSettings() {}
    override val appVersion = "dev"
}

/**
 * What every screen reaches through [LocalApp]. One instance lives as long as the app; the profile and settings
 * are read from state, so a change recomposes only what reads them, not the whole tree (ARC-04).
 */
@Stable
class AppScope(
    val services: AppServices,
    val nav: Navigator,
    val platformUi: PlatformUi,
    val snackbar: SnackbarHostState,
    private val profileState: androidx.compose.runtime.State<LearnerProfile?>,
    private val settingsState: androidx.compose.runtime.State<AppSettings?>,
) {
    val profile: LearnerProfile get() = checkNotNull(profileState.value)
    val settings: AppSettings get() = checkNotNull(settingsState.value)
}

val LocalApp = staticCompositionLocalOf<AppScope> { error("AppScope not provided") }

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val error: Throwable) : Load<Nothing>
}

@Stable
class Loader<T>(private val trigger: () -> Unit) {
    var state: Load<T> by mutableStateOf(Load.Loading)
        internal set
    fun reload() = trigger()
}

/**
 * Loads data off the composition, keyed so it reloads when inputs change; failures become a retryable
 * state. The block runs on [kotlinx.coroutines.Dispatchers.Default]: building a language's curriculum or
 * word list the first time is enough work to freeze the screen if done on the main thread.
 */
@Composable
fun <T> rememberLoader(vararg keys: Any?, block: suspend () -> T): Loader<T> {
    var generation by remember { mutableIntStateOf(0) }
    val loader = remember(*keys) { Loader<T> { generation++ } }
    LaunchedEffect(loader, generation) {
        if (loader.state !is Load.Ready) loader.state = Load.Loading
        loader.state = try { Load.Ready(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { block() }) }
            catch (e: CancellationException) { throw e } catch (e: Throwable) { Load.Failed(e) }
    }
    return loader
}
