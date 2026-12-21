package com.polyglot.academy.ui.platform

import com.polyglot.academy.core.ai.NetworkState
import com.polyglot.academy.core.device.DeviceInfo
import com.polyglot.academy.core.media.ExtractionSupport
import com.polyglot.academy.core.model.MaterialType
import com.polyglot.academy.core.repo.InMemorySecretStore
import com.polyglot.academy.core.repo.SecretStore
import com.polyglot.academy.core.service.PlatformServices
import com.polyglot.academy.core.speech.SpeechRecognizerService
import com.polyglot.academy.core.speech.SpeechSynthesizerService
import com.polyglot.academy.core.speech.UnavailableSpeechRecognizer
import com.polyglot.academy.core.speech.UnavailableSpeechSynthesizer
import com.polyglot.academy.ui.app.PickedFile
import com.polyglot.academy.ui.app.PlatformUi
import com.polyglot.academy.ui.feature.me.CropRect
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Platform services for the JVM desktop verification harness. It is NOT the product: platform
 * speech recognition/TTS and reminders are unavailable, and secrets are kept in memory only. Raw
 * microphone capture and playback (for pronunciation scoring and realtime voice) use javax.sound.
 */
class DesktopPlatformServices(
    override val recognizer: SpeechRecognizerService = UnavailableSpeechRecognizer,
    override val synthesizer: SpeechSynthesizerService = UnavailableSpeechSynthesizer,
    override val secrets: SecretStore = InMemorySecretStore(),
    var networkState: NetworkState = NetworkState.ONLINE,
) : PlatformServices {
    override fun network() = networkState
    override fun deviceInfo(): DeviceInfo {
        val rt = Runtime.getRuntime()
        val home = File(System.getProperty("user.home"))
        return DeviceInfo(
            totalRamMb = rt.maxMemory() / (1024 * 1024), availableStorageMb = home.usableSpace / (1024 * 1024), osApiLevel = 0,
            cpuCores = rt.availableProcessors(), is64Bit = System.getProperty("os.arch").contains("64"), isLowRamDevice = false,
            batteryPercent = null, isPowerSaveMode = false, thermalThrottled = false, hasMicrophone = false, platformName = "Desktop JVM (verification harness)",
        )
    }
    override val extractionSupport: Map<MaterialType, ExtractionSupport> = emptyMap()
    override suspend fun scheduleReminder(enabled: Boolean, hour: Int, minute: Int, days: Set<Int>): Boolean = !enabled
    override val platformName = "Desktop JVM (verification harness)"

    // The desktop edition has no trial button; kept in memory so tests of the trial edition can use it.
    private var notes: String? = null
    override fun trialNotes(): String? = notes
    override fun saveTrialNotes(notes: String?) { this.notes = notes?.takeIf { it.isNotBlank() } }
    override val audioCapture: com.polyglot.academy.core.speech.AudioCapture = DesktopAudioCapture
    override val audioOutput: com.polyglot.academy.core.speech.AudioOutput = DesktopAudioOutput
}

class DesktopPlatformUi(private val exportDir: File = File(System.getProperty("user.home"))) : PlatformUi {
    override val canPickFiles = true
    override suspend fun pickFile(): PickedFile? = withContext(Dispatchers.IO) {
        val dialog = java.awt.FileDialog(null as java.awt.Frame?, "Import", java.awt.FileDialog.LOAD)
        dialog.isVisible = true
        val f = dialog.files.firstOrNull() ?: return@withContext null
        val name = f.name.lowercase()
        val json = name.endsWith(".json")
        val textual = json || name.endsWith(".txt") || name.endsWith(".md") || name.endsWith(".srt") || name.endsWith(".vtt")
        val mime = when {
            json -> "application/json"; name.endsWith(".srt") -> "application/x-subrip"; name.endsWith(".vtt") -> "text/vtt"; textual -> "text/plain"
            name.endsWith(".pdf") -> "application/pdf"; else -> java.nio.file.Files.probeContentType(f.toPath()) ?: "application/octet-stream"
        }
        val pdf = mime == "application/pdf"
        PickedFile(f.name, mime, f.length(), if (textual && f.length() < (if (json) 50L else 5L) * 1024 * 1024) f.readText() else null,
            if ((pdf && f.length() <= 50L * 1024 * 1024) || (mime.startsWith("image/") && f.length() <= 20L * 1024 * 1024)) f.readBytes() else null)
    }
    override suspend fun requestMicrophonePermission() = false
    override suspend fun requestNotificationPermission() = false
    override suspend fun saveExport(fileName: String, content: String): String = withContext(Dispatchers.IO) {
        val f = File(exportDir, fileName); f.writeText(content); f.absolutePath
    }
    override fun openAppSettings() {}
    override val appVersion = "0.1.0-dev (desktop harness)"
    override fun decodeImage(bytes: ByteArray): androidx.compose.ui.graphics.ImageBitmap? =
        runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
    override suspend fun editImage(bytes: ByteArray, crop: CropRect, quarterTurns: Int): ByteArray? =
        withContext(Dispatchers.Default) { runCatching { SkiaImages.edit(bytes, crop, quarterTurns) }.getOrNull() }
    override fun playPcm(samples: ShortArray, sampleRate: Int) {
        val bytes = ByteArray(samples.size * 2)
        samples.forEachIndexed { i, v -> bytes[2 * i] = (v.toInt() and 0xFF).toByte(); bytes[2 * i + 1] = (v.toInt() shr 8).toByte() }
        // On its own thread: a sound card that is slow to open must not hold up the screen.
        Thread {
            runCatching { DesktopAudioOutput.open(sampleRate)?.let { sink -> sink.write(bytes); Thread.sleep(samples.size * 1000L / sampleRate + 80); sink.close() } }
        }.apply { isDaemon = true }.start()
    }
}

/** Turning and cropping with Skia, as the Android build does with Bitmap. */
object SkiaImages {
    fun edit(bytes: ByteArray, crop: CropRect, quarterTurns: Int): ByteArray? {
        val image = org.jetbrains.skia.Image.makeFromEncoded(bytes)
        val turns = ((quarterTurns % 4) + 4) % 4
        val tw = if (turns % 2 == 1) image.height else image.width
        val th = if (turns % 2 == 1) image.width else image.height
        val (x, y, w, h) = crop.pixels(tw, th).toList()
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        surface.canvas.apply {
            translate(-x.toFloat(), -y.toFloat())
            when (turns) {
                1 -> { translate(tw.toFloat(), 0f); rotate(90f) }
                2 -> { translate(tw.toFloat(), th.toFloat()); rotate(180f) }
                3 -> { translate(0f, th.toFloat()); rotate(270f) }
            }
            drawImage(image, 0f, 0f)
        }
        return surface.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 92)?.bytes
    }
}
