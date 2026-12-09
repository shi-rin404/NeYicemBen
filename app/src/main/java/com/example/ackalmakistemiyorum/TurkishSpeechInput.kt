package com.example.ackalmakistemiyorum

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class TurkishSpeechInput(private val context: Context) {
    var listening by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var recognizer: SpeechRecognizer? = null

    fun showError(message: String) {
        error = message
    }

    fun start(onText: (String) -> Unit) {
        if (listening) return
        error = null

        try {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                error = "Bu cihazda konuşma tanıma hizmeti bulunamadı."
                return
            }
            val session = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = session
            session.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onResults(results: Bundle?) {
                    if (recognizer !== session) return
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }?.trim()
                    release()
                    if (text == null) {
                        error = "Söylediklerin anlaşılamadı. Tekrar dene."
                    } else {
                        onText(text)
                    }
                }

                override fun onError(errorCode: Int) {
                    if (recognizer !== session) return
                    release()
                    error = when (errorCode) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Sesli giriş için mikrofon izni gerekiyor."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Konuşma algılanamadı. Tekrar dene."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                        SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                            "Konuşma tanıma hizmetine ulaşılamadı. Bağlantını kontrol et."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "Konuşma tanıma hizmetinde Türkçe kullanılamıyor."
                        else -> "Sesli giriş tamamlanamadı. Tekrar dene."
                    }
                }
            })
            listening = true
            session.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        } catch (_: SecurityException) {
            release()
            error = "Sesli giriş için mikrofon izni gerekiyor."
        } catch (_: RuntimeException) {
            release()
            error = "Konuşma tanıma hizmeti başlatılamadı."
        }
    }

    fun cancel() {
        release()
        error = null
    }

    private fun release() {
        val session = recognizer
        recognizer = null
        listening = false
        session?.destroy()
    }
}
