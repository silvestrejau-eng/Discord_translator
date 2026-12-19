package br.com.discordtranslator

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

class MainActivity : Activity() {
    private val projectionRequest = 4102
    private lateinit var status: TextView
    private lateinit var sourceSpinner: Spinner
    private lateinit var targetSpinner: Spinner

    private val sourceOptions = listOf(
        "Detecção automática" to "auto",
        "Inglês" to "en",
        "Português" to "pt",
        "Espanhol" to "es",
        "Francês" to "fr",
        "Alemão" to "de",
        "Italiano" to "it",
        "Japonês" to "ja",
        "Coreano" to "ko",
        "Chinês" to "zh"
    )
    private val targetOptions = sourceOptions.drop(1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    private fun buildScreen() {
        val prefs = getSharedPreferences("translator_settings", Context.MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 42, 28, 28)
            setBackgroundColor(0xFF202225.toInt())
        }
        val title = TextView(this).apply {
            text = "Discord Translator"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
        }
        val description = TextView(this).apply {
            text = "Traduza mensagens do Discord com idiomas configuráveis."
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(0xFFDCDDDE.toInt())
            setPadding(0, 18, 0, 22)
        }
        val sourceLabel = settingLabel("Idioma de origem")
        sourceSpinner = createSpinner(sourceOptions.map { it.first }).apply {
            setSelection(sourceOptions.indexOfFirst { it.second == prefs.getString("source_language", "auto") }.coerceAtLeast(0))
        }
        val targetLabel = settingLabel("Traduzir para")
        targetSpinner = createSpinner(targetOptions.map { it.first }).apply {
            setSelection(targetOptions.indexOfFirst { it.second == prefs.getString("target_language", "pt") }.coerceAtLeast(0))
        }
        status = TextView(this).apply {
            text = "Status: desligado"
            textSize = 15f
            setTextColor(0xFFB9BBBE.toInt())
            setPadding(0, 18, 0, 18)
        }
        val start = Button(this).apply {
            text = "Ativar tradução"
            setOnClickListener { prepareAndStart() }
        }
        val stop = Button(this).apply {
            text = "Parar tradução"
            setOnClickListener {
                val stopIntent = Intent(this@MainActivity, TranslationCaptureService::class.java)
                    .setAction(TranslationCaptureService.ACTION_STOP)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(stopIntent)
                else startService(stopIntent)
                status.text = "Status: desligado"
            }
        }
        val note = TextView(this).apply {
            text = "A tradução será exibida sobre o texto original. Escolha detecção automática ou um idioma específico. Na primeira utilização, autorize a janela flutuante e a captura de tela. O processamento é feito no aparelho."
            textSize = 13f
            setTextColor(0xFFB9BBBE.toInt())
            setPadding(0, 22, 0, 0)
        }
        root.addView(title)
        root.addView(description)
        root.addView(sourceLabel)
        root.addView(sourceSpinner, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(targetLabel)
        root.addView(targetSpinner, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(status)
        root.addView(start, LinearLayout.LayoutParams(-1, -2))
        root.addView(stop, LinearLayout.LayoutParams(-1, -2))
        root.addView(note)
        setContentView(root)
    }

    private fun settingLabel(value: String) = TextView(this).apply {
        text = value
        textSize = 14f
        setTextColor(0xFFDCDDDE.toInt())
        setPadding(0, 12, 0, 4)
    }

    private fun createSpinner(items: List<String>) = Spinner(this).apply {
        adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, items).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun saveLanguageSettings() {
        val sourceCode = sourceOptions[sourceSpinner.selectedItemPosition].second
        val targetCode = targetOptions[targetSpinner.selectedItemPosition].second
        getSharedPreferences("translator_settings", Context.MODE_PRIVATE).edit()
            .putString("source_language", sourceCode)
            .putString("target_language", targetCode)
            .apply()
    }

    private fun prepareAndStart() {
        saveLanguageSettings()
        if (!Settings.canDrawOverlays(this)) {
            status.text = "Permita a sobreposição e volte ao aplicativo."
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), projectionRequest)
    }

    @Deprecated("MediaProjection consent callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == projectionRequest && resultCode == RESULT_OK && data != null) {
            val prefs = getSharedPreferences("translator_settings", Context.MODE_PRIVATE)
            val serviceIntent = Intent(this, TranslationCaptureService::class.java).apply {
                action = TranslationCaptureService.ACTION_START
                putExtra(TranslationCaptureService.EXTRA_RESULT_CODE, resultCode)
                putExtra(TranslationCaptureService.EXTRA_RESULT_DATA, data)
                putExtra(TranslationCaptureService.EXTRA_SOURCE_LANGUAGE, prefs.getString("source_language", "auto"))
                putExtra(TranslationCaptureService.EXTRA_TARGET_LANGUAGE, prefs.getString("target_language", "pt"))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent)
            else startService(serviceIntent)
            status.text = "Status: tradução ativa. Abra o Discord."
        } else if (requestCode == projectionRequest) {
            status.text = "Captura de tela não autorizada."
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && !Settings.canDrawOverlays(this)) {
            status.text = "Aguardando permissão de sobreposição."
        }
    }
}
