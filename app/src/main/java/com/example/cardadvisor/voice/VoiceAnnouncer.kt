
package com.example.cardadvisor.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceAnnouncer(context: Context) {

    private var ready = false

    private var destroyed = false

    private var pendingText: String? = null

    private var pendingFast: Boolean = false

    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(context.applicationContext) { status ->

            if (destroyed) return@TextToSpeech

            if (status == TextToSpeech.SUCCESS) {

                val result = tts.setLanguage(
                    Locale.SIMPLIFIED_CHINESE
                )

                val zhAvailable =
                    result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED

                if (!zhAvailable) {
                    tts.setLanguage(Locale.getDefault())
                }

                ready = true

                pendingText?.let { text ->
                    speak(text, pendingFast)
                }

                pendingText = null

            } else {
                ready = false
            }
        }
    }

    fun speak(text: String, fast: Boolean) {

        if (text.isBlank() || destroyed) return

        if (!ready) {
            pendingText = text
            pendingFast = fast
            return
        }

        tts.setSpeechRate(
            if (fast) 1.28f else 1.06f
        )

        tts.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "advisor_utt"
        )
    }

    fun shutdown() {

        if (destroyed) return

        destroyed = true

        ready = false

        pendingText = null

        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
    }
}
