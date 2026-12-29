package br.com.telegramtranslator

import android.content.Context
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

object Translator {
    private const val PREFS = "translator_settings"
    private const val KEY_TARGET = "last_incoming_language"

    fun detectLanguage(text: String, done: (String) -> Unit) {
        LanguageIdentification.getClient().identifyLanguage(text)
            .addOnSuccessListener { done(if (it == "und") "en" else it) }
            .addOnFailureListener { done("en") }
    }

    fun rememberIncomingLanguage(context: Context, language: String) {
        val code = TranslateLanguage.fromLanguageTag(language) ?: return
        if (code != TranslateLanguage.PORTUGUESE) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_TARGET, code).apply()
        }
    }

    fun automaticTarget(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TARGET, TranslateLanguage.ENGLISH) ?: TranslateLanguage.ENGLISH

    fun translate(text: String, target: String = "pt", done: (String) -> Unit) {
        if (text.isBlank()) { done(""); return }
        detectLanguage(text) { sourceCode ->
            val from = TranslateLanguage.fromLanguageTag(sourceCode) ?: TranslateLanguage.ENGLISH
            val to = TranslateLanguage.fromLanguageTag(target) ?: TranslateLanguage.PORTUGUESE
            if (from == to) { done(text); return@detectLanguage }
            val options = TranslatorOptions.Builder().setSourceLanguage(from)
                .setTargetLanguage(to).build()
            val client = Translation.getClient(options)
            client.downloadModelIfNeeded()
                .addOnSuccessListener {
                    client.translate(text).addOnSuccessListener { done(it) }
                        .addOnFailureListener { done("Falha na tradução: ${it.localizedMessage}") }
                }
                .addOnFailureListener { done("Não foi possível baixar o modelo de idioma.") }
        }
    }
}
