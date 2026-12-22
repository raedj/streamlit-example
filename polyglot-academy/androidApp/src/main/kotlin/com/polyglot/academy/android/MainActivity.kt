package com.polyglot.academy.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.polyglot.academy.ui.app.PickedFile
import com.polyglot.academy.ui.app.PlatformUi
import com.polyglot.academy.ui.app.PolyglotApp
import com.polyglot.academy.ui.feature.me.CropRect
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity(), PlatformUi {
    private var permissionResult: CompletableDeferred<Boolean>? = null
    private var pickResult: CompletableDeferred<Uri?>? = null
    private var createResult: CompletableDeferred<Uri?>? = null

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { permissionResult?.complete(it) }
    // The system picker grants access to the chosen file only; no storage permission is needed.
    private val pickLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { pickResult?.complete(it) }
    private val createLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { createResult?.complete(it) }
    private var photoResult: CompletableDeferred<Boolean>? = null
    // The system camera app writes the photo into the app's cache; no camera permission is declared or needed.
    private val photoLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val waiting = photoResult
        // Nothing waits when Android closed this activity, or the whole app, while the camera was open (ENG-12):
        // the photo is still in the camera file, so it is handed to the app instead of being lost.
        if (waiting != null) waiting.complete(taken) else if (taken) recoverPhoto()
    }
    private val recovered = kotlinx.coroutines.flow.MutableStateFlow<ByteArray?>(null)
    override val recoveredPhoto: kotlinx.coroutines.flow.StateFlow<ByteArray?> get() = recovered
    override fun clearRecoveredPhoto() { recovered.value = null }

    private fun cameraFile() = File(cacheDir, "camera").resolve("photo.jpg")

    private fun recoverPhoto() {
        lifecycleScope.launch(Dispatchers.Default) {
            val file = cameraFile()
            try { if (file.exists()) recovered.value = AndroidImages.fromCamera(file) } finally { file.delete() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as PolyglotApplication
        // A notification or the widget can open the due reviews or the next lesson directly (ADVISORY_BOARD REC-019).
        val start = if (savedInstanceState == null) com.polyglot.academy.ui.navigation.DeepLink.stack(intent?.getStringExtra(com.polyglot.academy.ui.navigation.DeepLink.EXTRA)) else null
        setContent {
            // Test tags become resource ids, so the benchmark finds the tabs whatever the language (ENG-19).
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.semantics { testTagsAsResourceId = true }) {
                PolyglotApp(app.services, this@MainActivity, start)
            }
        }
        if (BuildConfig.DEBUG) frames = FrameTiming.start(this)
    }

    private var frames: FrameTiming? = null
    override fun screenShown(name: String) { if (frames != null) FrameTiming.screen(window.decorView, name) }

    /** Leaving the app is when progress has usually changed, so the widget is brought up to date. */
    override fun onStop() {
        super.onStop()
        frames?.log()
        StudyWidget.refresh(this)
        // The backup file follows the data when the learner leaves, not at every start of the process (ENG-09).
        if (!isChangingConfigurations) (application as PolyglotApplication).let { app -> app.appScope.launch { app.backup.onAppHidden() } }
    }

    private suspend fun request(permission: String): Boolean {
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) return true
        val d = CompletableDeferred<Boolean>().also { permissionResult = it }
        permissionLauncher.launch(permission)
        return d.await()
    }

    override suspend fun requestMicrophonePermission() = request(Manifest.permission.RECORD_AUDIO)
    override suspend fun requestNotificationPermission() = if (Build.VERSION.SDK_INT >= 33) request(Manifest.permission.POST_NOTIFICATIONS) else true

    override fun notificationsAllowed() = androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()

    /** "Remove animations" in Android's accessibility settings sets the animator scale to 0 (MOT-04). */
    override fun systemReducesMotion() =
        android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    override val canPickFiles = true
    override suspend fun pickFile(): PickedFile? {
        val d = CompletableDeferred<Uri?>().also { pickResult = it }
        pickLauncher.launch(arrayOf("text/plain", "text/markdown", "application/json", "application/x-subrip", "text/vtt", "application/pdf", "image/*", "audio/*", "video/*", "application/octet-stream"))
        val uri = d.await() ?: return null
        return withContext(Dispatchers.IO) {
            var name = "file"; var size = 0L
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) { name = c.getString(0) ?: name; size = c.getLong(1) }
            }
            val mime = contentResolver.getType(uri) ?: "application/octet-stream"
            val lower = name.lowercase()
            val json = mime == "application/json" || lower.endsWith(".json")
            val textual = json || mime.startsWith("text/") || lower.endsWith(".srt") || lower.endsWith(".vtt") || lower.endsWith(".txt") || lower.endsWith(".md")
            // Read text in a bounded way; binary formats are not loaded into memory.
            val limit = if (json) 50L * 1024 * 1024 else 5L * 1024 * 1024
            val text = if (textual && size in 1..limit) contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } else null
            val pdf = mime == "application/pdf" || lower.endsWith(".pdf")
            // PDFs and photos are kept as bytes: PDF text is extracted on device, photos can be read with AI on request.
            val binaryLimit = if (pdf) 50L * 1024 * 1024 else if (mime.startsWith("image/")) 20L * 1024 * 1024 else 0L
            val bytes = if (size in 1..binaryLimit) contentResolver.openInputStream(uri)?.use { it.readBytes() } else null
            // Audio and video are copied into the app's cache (the decoder needs a file) for transcription on the
            // device; the copy is deleted after transcription and whenever the app starts.
            val media = mime.startsWith("audio/") || mime.startsWith("video/")
            val path = if (media && size in 1..1024L * 1024 * 1024) File(cacheDir, "media").apply { mkdirs() }.resolve("m${System.nanoTime()}")
                .also { f -> contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } } }.path else null
            PickedFile(name, mime, size, text, bytes, path)
        }
    }

    override suspend fun saveExport(fileName: String, content: String): String? {
        val d = CompletableDeferred<Uri?>().also { createResult = it }
        createLauncher.launch(fileName)
        val uri = d.await() ?: return null
        withContext(Dispatchers.IO) { contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) } }
        return uri.lastPathSegment ?: fileName
    }

    override fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    override val appVersion: String get() = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"

    /** The answer cues: a static AudioTrack on the sonification stream, so system sound settings apply and media is not interrupted. */
    override fun playPcm(samples: ShortArray, sampleRate: Int) {
        runCatching {
            val track = android.media.AudioTrack.Builder()
                .setAudioAttributes(android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(android.media.AudioFormat.Builder().setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.setNotificationMarkerPosition(samples.size)
            track.setPlaybackPositionUpdateListener(object : android.media.AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: android.media.AudioTrack) { t.release() }
                override fun onPeriodicNotification(t: android.media.AudioTrack) {}
            })
            track.play()
        }
    }
    // Noto Nastaliq Urdu, SIL Open Font License 1.1 (docs/licenses/OFL-NotoNastaliqUrdu.txt).
    override fun deleteLocalFile(path: String) { File(path).delete() }

    override val canTakePhoto: Boolean get() =
        packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) &&
            Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(packageManager) != null

    override suspend fun takePhoto(): ByteArray? {
        val file = withContext(Dispatchers.IO) { cameraFile().apply { parentFile?.mkdirs(); delete() } }
        val d = CompletableDeferred<Boolean>().also { photoResult = it }
        photoLauncher.launch(FileProvider.getUriForFile(this, "$packageName.files", file))
        val taken = try { d.await() } finally { photoResult = null }
        // The full-size camera file is removed at once; only the scaled copy stays, in memory.
        return withContext(Dispatchers.Default) { try { if (taken) AndroidImages.fromCamera(file) else null } finally { file.delete() } }
    }

    override fun decodeImage(bytes: ByteArray): ImageBitmap? = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()

    override suspend fun editImage(bytes: ByteArray, crop: CropRect, quarterTurns: Int): ByteArray? =
        withContext(Dispatchers.Default) { runCatching { AndroidImages.edit(bytes, crop, quarterTurns) }.getOrNull() }

    override val urduFont =androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(R.font.noto_nastaliq_urdu))
}

/** Opens the app at [link] (see DeepLink), on a fresh task so the stack starts from the home screen. */
internal fun openAppIntent(context: android.content.Context, link: String?): Intent =
    Intent(context, MainActivity::class.java).apply {
        if (link != null) {
            putExtra(com.polyglot.academy.ui.navigation.DeepLink.EXTRA, link)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
    }
