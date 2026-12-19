package br.com.discordtranslator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class TranslationCaptureService : Service() {
    companion object {
        const val ACTION_START = "br.com.discordtranslator.START"
        const val ACTION_STOP = "br.com.discordtranslator.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_SOURCE_LANGUAGE = "source_language"
        const val EXTRA_TARGET_LANGUAGE = "target_language"
        private const val CHANNEL_ID = "discord_translator_capture"
        private const val NOTIFICATION_ID = 7031
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var workerThread: HandlerThread? = null
    private var worker: Handler? = null
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val languageId by lazy { LanguageIdentification.getClient(LanguageIdentificationOptions.Builder().build()) }
    private val translators = ConcurrentHashMap<String, Translator>()
    private val busy = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)
    private lateinit var overlay: TranslationOverlay
    private var screenWidth = 0
    private var screenHeight = 0
    private var density = 1
    private var sourceLanguagePreference = "auto"
    private var targetLanguagePreference = "pt"
    private val lastTexts = ConcurrentHashMap<String, Long>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopCapture()
            ACTION_START -> {
                stopping.set(false)
                createNotificationChannel()
                startForeground(NOTIFICATION_ID, buildNotification())
                sourceLanguagePreference = intent.getStringExtra(EXTRA_SOURCE_LANGUAGE) ?: "auto"
                targetLanguagePreference = intent.getStringExtra(EXTRA_TARGET_LANGUAGE) ?: "pt"
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                @Suppress("DEPRECATION")
                val resultData = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
                if (resultData != null) beginCapture(resultCode, resultData)
            }
        }
        return START_NOT_STICKY
    }

    private fun beginCapture(resultCode: Int, data: Intent) {
        if (projection != null) return
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
        density = metrics.densityDpi
        overlay = TranslationOverlay(this, screenWidth, screenHeight)
        workerThread = HandlerThread("screen-ocr-worker").also { it.start() }
        worker = Handler(workerThread!!.looper)

        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)
        val reader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        reader.setOnImageAvailableListener({ source ->
            val image = try { source.acquireLatestImage() } catch (_: Exception) { null }
            if (image != null) handleImage(image)
        }, worker)
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopCapture() }
        }, worker)
        virtualDisplay = projection?.createVirtualDisplay(
            "DiscordTranslatorCapture", screenWidth, screenHeight, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, worker
        )
    }

    private fun handleImage(image: Image) {
        if (!busy.compareAndSet(false, true)) {
            image.close()
            return
        }
        val bitmap = try { imageToBitmap(image) } catch (_: Exception) { null } finally { image.close() }
        if (bitmap == null) {
            busy.set(false)
            return
        }
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val now = System.currentTimeMillis()
                result.textBlocks.forEach { block ->
                    val text = block.text.trim()
                    val bounds = block.boundingBox ?: return@forEach
                    if (text.length < 3 || bounds.width() < 24 || overlay.overlapsOverlay(bounds)) return@forEach
                    val key = text.hashCode().toString() + ":" + (bounds.top / 30) + ":" + (bounds.left / 30)
                    val previous = lastTexts[key] ?: 0L
                    if (now - previous < 6500L) return@forEach
                    lastTexts[key] = now
                    identifyAndTranslate(text, bounds)
                }
                lastTexts.entries.removeIf { now - it.value > 30000L }
            }
            .addOnCompleteListener {
                bitmap.recycle()
                busy.set(false)
            }
    }

    private fun identifyAndTranslate(text: String, bounds: Rect) {
        if (sourceLanguagePreference == "auto") {
            languageId.identifyLanguage(text)
                .addOnSuccessListener { detected ->
                    if (detected == "und") return@addOnSuccessListener
                    translateWithLanguages(text, bounds, detected, targetLanguagePreference)
                }
        } else {
            translateWithLanguages(text, bounds, sourceLanguagePreference, targetLanguagePreference)
        }
    }

    private fun translateWithLanguages(text: String, bounds: Rect, sourceTag: String, targetTag: String) {
        if (sourceTag == targetTag) return
        val source = TranslateLanguage.fromLanguageTag(sourceTag) ?: return
        val target = TranslateLanguage.fromLanguageTag(targetTag) ?: return
        val cacheKey = "$source-$target"
        val translator = translators.getOrPut(cacheKey) {
            Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build())
        }
        translator.downloadModelIfNeeded()
            .continueWithTask { task ->
                if (!task.isSuccessful) throw (task.exception ?: IllegalStateException("Falha ao baixar modelo de tradução"))
                translator.translate(text)
            }
            .addOnSuccessListener { translated ->
                if (translated.isNotBlank() && translated != text && !stopping.get()) {
                    overlay.showTranslation(text, translated, bounds)
                }
            }
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * screenWidth
        val paddedWidth = screenWidth + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, screenHeight, Bitmap.Config.ARGB_8888)
        buffer.rewind()
        padded.copyPixelsFromBuffer(buffer)
        val cropped = Bitmap.createBitmap(padded, 0, 0, screenWidth, screenHeight)
        padded.recycle()
        return cropped
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Tradução de tela", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    @Suppress("DEPRECATION")
    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID)
            else Notification.Builder(this)
        val notification = builder
            .setContentTitle("Discord Translator ativo")
            .setContentText("Analisando a tela e traduzindo inglês ↔ português no aparelho")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
        notification.flags = notification.flags or Notification.FLAG_ONGOING_EVENT
        return notification
    }

    private fun stopCapture() {
        if (!stopping.compareAndSet(false, true)) return
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        val oldProjection = projection
        projection = null
        try { oldProjection?.stop() } catch (_: Exception) {}
        if (::overlay.isInitialized) overlay.clear()
        translators.values.forEach { try { it.close() } catch (_: Exception) {} }
        translators.clear()
        if (workerThread != null) {
            try { recognizer.close() } catch (_: Exception) {}
            try { languageId.close() } catch (_: Exception) {}
        }
        workerThread?.quitSafely()
        workerThread = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }
}
