package com.example.cardadvisor.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceAnnouncer(context: Context) {
    private var ready = false
    private var pendingText: String? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            val res = tts.setLanguage(Locale.SIMPLIFIED_CHINESE)
            ready = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            if (!ready) tts.language = Locale.getDefault()
            ready = true
            pendingText?.let { speak(it, fast = false) }
            pendingText = null
        }
    }

    fun speak(text: String, fast: Boolean) {
        if (text.isBlank()) return
        if (!ready) {
            pendingText = text
            return
        }
        tts.setSpeechRate(if (fast) 1.28f else 1.06f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "advisor_utt")
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
