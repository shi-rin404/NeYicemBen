package com.example.ackalmakistemiyorum

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

private const val MODEL = "vosk-model-small-tr-0.3"
private const val RATE = 16000
private val audioWorker = Executors.newSingleThreadExecutor()

// Reuse the native model between sessions.
private var cachedModel: Model? = null
@Synchronized
internal fun loadModel(context: Context): Model {
    cachedModel?.let { return it }
    val root = context.noBackupFilesDir
    val target = File(root, MODEL)
    if (!target.exists()) {
        val staging = File(root, "$MODEL.tmp").apply { mkdirs() }
        ZipInputStream(context.assets.open("$MODEL.zip")).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val file = File(staging, entry.name.removePrefix("$MODEL/"))
                check(file.canonicalPath.startsWith(staging.canonicalPath + File.separator))
                file.parentFile?.mkdirs()
                file.outputStream().use { zip.copyTo(it) }
            }
        }
        check(staging.renameTo(target))
    }
    return Model(target.absolutePath).also { cachedModel = it }
}

internal class TurkishSpeechInput(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var session = 0
    @Volatile private var stopping = false
    var listening by mutableStateOf(false)
        private set
    var status by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun showError(message: String) { error = message }

    fun start(onText: (String) -> Unit) {
        if (listening) return
        val id = ++session
        stopping = false
        listening = true
        error = null
        status = "Türkçe model hazırlanıyor… Dinleme başlayınca konuş."
        fun update(block: () -> Unit) {
            main.post { if (session == id) block() }
        }
        audioWorker.execute {
            var heard = false
            fun result(json: String) {
                val text = JSONObject(json).optString("text").trim()
                if (text.isNotBlank()) {
                    heard = true
                    update { onText(text) }
                }
            }
            try {
                val model = loadModel(app)
                if (id != session || stopping) return@execute
                Recognizer(model, RATE.toFloat()).use { decoder ->
                    record(id, decoder, ::result) { partial ->
                        update { if (!stopping) status = partial.ifEmpty { "Dinleniyor…" } }
                    }
                    if (id == session) result(decoder.finalResult)
                }
                if (!heard) update { error = "Konuşma algılanmadı. Tekrar deneyebilirsin." }
            } catch (e: Exception) {
                android.util.Log.e("OfflineSpeech", "Dikte başlatılamadı", e)
                update { error = "Model veya mikrofon açılamadı. Depolama alanını ve izni kontrol et." }
            } catch (e: LinkageError) {
                update { error = "Bu cihazda çevrimdışı ses motoru yüklenemedi." }
            } finally {
                update { listening = false; status = "" }
            }
        }
    }

    @SuppressLint("MissingPermission") // MealForm requests RECORD_AUDIO before start.
    private fun record(id: Int, decoder: Recognizer, result: (String) -> Unit, partial: (String) -> Unit) {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val format = AudioFormat.ENCODING_PCM_16BIT
        val minimum = AudioRecord.getMinBufferSize(RATE, channel, format)
        check(minimum > 0)
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, channel, format,
            maxOf(minimum, RATE * 2))
        try {
            if (id != session || stopping) return
            mic.startRecording()
            check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            partial("")
            val buffer = ShortArray(RATE / 10)
            while (id == session && !stopping) {
                val count = mic.read(buffer, 0, buffer.size)
                check(count > 0)
                if (decoder.acceptWaveForm(buffer, count)) {
                    result(decoder.result)
                    partial("")
                } else partial(JSONObject(decoder.partialResult).optString("partial"))
            }
        } finally {
            mic.release()
        }
    }

    fun stop() {
        stopping = true
        status = "Son sözcükler işleniyor…"
    }

    fun cancel() {
        session++
        listening = false
        status = ""
    }
}
