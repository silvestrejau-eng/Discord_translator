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
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val projectionRequest = 4102
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    private fun buildScreen() {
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
            text = "Tradução automática abaixo das mensagens\nInglês ↔ Português • processamento local"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(0xFFDCDDDE.toInt())
            setPadding(0, 22, 0, 28)
        }
        status = TextView(this).apply {
            text = "Status: desligado"
            textSize = 15f
            setTextColor(0xFFB9BBBE.toInt())
            setPadding(0, 8, 0, 24)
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
            text = "Na primeira utilização, autorize a janela flutuante e a captura de tela. Se o Android oferecer a opção, compartilhe somente a janela do Discord. O Android mostrará uma notificação enquanto a tradução estiver ativa. O conteúdo é analisado no aparelho; nenhum texto é enviado a um servidor de tradução."
            textSize = 13f
            setTextColor(0xFFB9BBBE.toInt())
            setPadding(0, 26, 0, 0)
        }
        root.addView(title)
        root.addView(description)
        root.addView(status)
        root.addView(start, LinearLayout.LayoutParams(-1, -2))
        root.addView(stop, LinearLayout.LayoutParams(-1, -2))
        root.addView(note)
        setContentView(root)
    }

    private fun prepareAndStart() {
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
            val serviceIntent = Intent(this, TranslationCaptureService::class.java).apply {
                action = TranslationCaptureService.ACTION_START
                putExtra(TranslationCaptureService.EXTRA_RESULT_CODE, resultCode)
                putExtra(TranslationCaptureService.EXTRA_RESULT_DATA, data)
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
