package br.com.telegramtranslator

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.view.ViewGroup
import android.graphics.Color
import android.view.View
import android.content.Context

class TelegramAccessibilityService : AccessibilityService() {
    private var overlay: TextView? = null
    private var lastText = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.packageName?.toString() != "com.android.chrome") return
        val root = rootInActiveWindow ?: return
        val collected = StringBuilder()
        collectText(root, collected)
        val candidate = collected.toString().trim().lines()
            .filter { it.length in 3..500 }
            .distinct().takeLast(6).joinToString("\\n")
        if (candidate.isBlank() || candidate == lastText) return
        lastText = candidate
        Translator.detectLanguage(candidate) { language ->
            Translator.rememberIncomingLanguage(this, language)
            Translator.translate(candidate, "pt") { translated ->
                android.os.Handler(mainLooper).post { showOverlay(translated) }
            }
        }
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: StringBuilder) {
        if (node == null || out.length > 3500) return
        node.text?.toString()?.let { if (it.isNotBlank()) out.append(it).append("\\n") }
        for (i in 0 until node.childCount) collectText(node.getChild(i), out)
    }

    private fun showOverlay(translated: String) {
        if (!android.provider.Settings.canDrawOverlays(this)) return
        val view = overlay ?: TextView(this).also {
            it.setTextColor(Color.WHITE)
            it.setBackgroundColor(0xEE202124.toInt())
            it.setPadding(24, 18, 24, 18)
            it.textSize = 14f
            it.maxLines = 8
            it.setOnClickListener { v -> v.visibility = View.GONE }
            overlay = it
        }
        view.text = "TRADUÇÃO PARA PORTUGUÊS\\n$translated\\n\\nToque para ocultar"
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        try {
            if (view.parent == null) {
                val type = if (Build.VERSION.SDK_INT >= 26)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT
                ).apply { gravity = Gravity.BOTTOM; y = 100 }
                wm.addView(view, params)
            } else view.visibility = View.VISIBLE
        } catch (_: Exception) { }
    }

    override fun onInterrupt() {}
    override fun onDestroy() {
        overlay?.let {
            try { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it) }
            catch (_: Exception) {}
        }
        overlay = null
        super.onDestroy()
    }
}
