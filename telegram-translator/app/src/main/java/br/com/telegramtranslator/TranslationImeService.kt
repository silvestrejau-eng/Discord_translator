package br.com.telegramtranslator

import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.EditText

class TranslationImeService : InputMethodService() {
    private lateinit var draft: EditText

    override fun onCreateInputView(): View {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
        }
        draft = EditText(this).apply { hint = "Digite sua mensagem"; minLines = 2 }
        layout.addView(draft)
        layout.addView(Button(this).apply {
            text = "Traduzir automaticamente e inserir"
            setOnClickListener {
                val input = draft.text.toString()
                val target = Translator.automaticTarget(this@TranslationImeService)
                Translator.translate(input, target) { translated ->
                    android.os.Handler(mainLooper).post {
                        currentInputConnection?.commitText(translated, 1)
                        draft.setText("")
                    }
                }
            }
        })
        layout.addView(Button(this).apply {
            text = "Inserir texto original"
            setOnClickListener {
                currentInputConnection?.commitText(draft.text, 1)
                draft.setText("")
            }
        })
        return layout
    }
}
