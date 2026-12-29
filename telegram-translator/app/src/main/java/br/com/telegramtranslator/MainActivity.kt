package br.com.telegramtranslator

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 40, 32, 32)
        }
        layout.addView(TextView(this).apply {
            text = "Telegram Translator\\n\\nTradução automática experimental para Telegram Web."
            textSize = 18f
        })
        layout.addView(Button(this).apply {
            text = "1. Autorizar janela flutuante"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")))
                }
            }
        })
        layout.addView(Button(this).apply {
            text = "2. Ativar acessibilidade"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        layout.addView(Button(this).apply {
            text = "3. Ativar teclado tradutor"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showInputMethodPicker()
            }
        })
        layout.addView(TextView(this).apply {
            text = "\\nUso: abra web.telegram.org no Chrome. A tradução detecta texto acessível na tela e apresenta um painel flutuante. O teclado traduz o texto digitado para o último idioma estrangeiro detectado."
            textSize = 14f
        })
        setContentView(layout)
    }
}
