package com.example.core

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Multilingual Voice Guidance (TTS) and Hands-Free Speech Recognition helper
 * supporting English, Hindi, and Gujarati for destination search, turn-by-turn
 * audio cues, and distress-phrase SOS activation.
 */
class VoiceAndTtsAssistant(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready: Boolean = false
    private var currentLangCode: String = "en"

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                applyLanguage(currentLangCode)
            }
        }
    }

    fun applyLanguage(langCode: String) {
        currentLangCode = langCode
        if (!ready) return
        val locale = when (langCode) {
            "hi" -> Locale.forLanguageTag("hi-IN")
            "gu" -> Locale.forLanguageTag("gu-IN")
            else -> Locale.forLanguageTag("en-IN")
        }
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.US)
        }
    }

    fun speak(message: String, langCode: String = currentLangCode) {
        if (!ready || message.isBlank()) return
        applyLanguage(langCode)
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "safeher_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }

    companion object {
        private val DISTRESS_KEYWORDS = listOf(
            "help",
            "sos",
            "emergency",
            "save me",
            "danger",
            "bachao",
            "madad",
            "बचाओ",
            "मदद",
            "મદદ",
            "બચાવો"
        )

        fun isDistressVoiceCommand(spokenText: String): Boolean {
            val lower = spokenText.lowercase(Locale.ROOT)
            return DISTRESS_KEYWORDS.any { keyword -> lower.contains(keyword) }
        }

        fun buildSpeechRecognitionIntent(languageCode: String, prompt: String): Intent {
            val localeTag = when (languageCode) {
                "hi" -> "hi-IN"
                "gu" -> "gu-IN"
                else -> "en-IN"
            }
            return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            }
        }
    }
}
