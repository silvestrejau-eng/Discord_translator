package br.com.discordtranslator

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/** Draws translated text in a non-interactive overlay, positioned immediately below OCR text. */
class TranslationOverlay(
    private val context: Context,
    private val screenWidth: Int,
    private val screenHeight: Int
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val active = ConcurrentHashMap<String, Pair<TextView, Rect>>()
    private val density = context.resources.displayMetrics.density

    fun showTranslation(source: String, translation: String, sourceBounds: Rect) {
        val id = source.hashCode().toString() + ":" + (sourceBounds.top / 30) + ":" + (sourceBounds.left / 30)
        mainHandler.post {
            remove(id)
            val left = sourceBounds.left.coerceIn(0, max(0, screenWidth - dp(100)))
            val top = sourceBounds.bottom + dp(5)
            if (top <= sourceBounds.top || top >= screenHeight - dp(36)) return@post
            val availableWidth = max(dp(120), screenWidth - left - dp(12))
            val label = TextView(context).apply {
                text = translation
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(dp(9), dp(5), dp(9), dp(5))
                maxLines = 3
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                includeFontPadding = true
                background = GradientDrawable().apply {
                    setColor(0xEE313338.toInt())
                    cornerRadius = dp(7).toFloat()
                    setStroke(dp(1), 0xFF5865F2.toInt())
                }
                contentDescription = "Tradução: $translation"
            }
            val params = WindowManager.LayoutParams(
                min(availableWidth, screenWidth - dp(12)),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = left
                y = top.coerceAtMost(screenHeight - dp(36))
            }
            try {
                windowManager.addView(label, params)
                val estimatedHeight = dp(48)
                active[id] = label to Rect(left, top, left + params.width, min(screenHeight, top + estimatedHeight))
                mainHandler.postDelayed({ remove(id) }, 9000L)
            } catch (_: Exception) {
                // Overlay permission may have been revoked while the service was running.
            }
        }
    }

    fun overlapsOverlay(bounds: Rect): Boolean {
        return active.values.any { (_, overlayBounds) ->
            val expanded = Rect(overlayBounds).apply { inset(-dp(5), -dp(5)) }
            Rect.intersects(expanded, bounds)
        }
    }

    fun clear() {
        mainHandler.post {
            active.keys.toList().forEach { remove(it) }
        }
    }

    private fun remove(id: String) {
        val view = active.remove(id)?.first ?: return
        try { windowManager.removeView(view) } catch (_: Exception) {}
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
