package br.com.discordtranslator

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/** Covers the recognized source text with its translation in the same screen region. */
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
            val left = sourceBounds.left.coerceIn(0, max(0, screenWidth - dp(40)))
            val top = sourceBounds.top.coerceIn(0, max(0, screenHeight - dp(24)))
            val width = min(max(dp(40), sourceBounds.width()), screenWidth - left).coerceAtLeast(dp(40))
            val height = min(max(dp(24), sourceBounds.height()), screenHeight - top).coerceAtLeast(dp(24))
            val label = TextView(context).apply {
                text = translation
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(3), dp(1), dp(3), dp(1))
                maxLines = 4
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                includeFontPadding = false
                setAutoSizeTextTypeUniformWithConfiguration(8, 13, 1, TypedValue.COMPLEX_UNIT_SP)
                background = GradientDrawable().apply {
                    setColor(0xF5232529.toInt())
                    cornerRadius = dp(2).toFloat()
                    setStroke(dp(1), 0xFF5865F2.toInt())
                }
                contentDescription = "Tradução sobre o texto original: $translation"
            }
            val params = WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = left
                y = top
            }
            try {
                windowManager.addView(label, params)
                active[id] = label to Rect(left, top, left + width, top + height)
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
