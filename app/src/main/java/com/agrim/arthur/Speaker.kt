package com.agrim.arthur

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

// Speaks with ElevenLabs if a key is set, otherwise (or if it fails) Android's built-in voice.
class Speaker(private val ctx: Context, private val prefs: Prefs) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var player: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    init {
        tts = TextToSpeech(ctx.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                ready = true
            }
        }
    }

    fun speak(text: String, done: () -> Unit) {
        if (text.isBlank()) {
            done()
            return
        }
        if (prefs.elevenKey.isNotEmpty()) {
            io.execute {
                val f = fetchEleven(text)
                main.post {
                    if (f != null) playFile(f, done) else systemSpeak(text, done)
                }
            }
        } else {
            systemSpeak(text, done)
        }
    }

    private fun systemSpeak(text: String, done: () -> Unit) {
        val t = tts
        if (t == null || !ready) {
            done()
            return
        }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                main.post { done() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post { done() }
            }
        })
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "arthur-" + System.nanoTime())
    }

    private fun fetchEleven(text: String): File? {
        return try {
            val url = URL("https://api.elevenlabs.io/v1/text-to-speech/" + prefs.elevenVoice + "?output_format=mp3_44100_64")
            val c = url.openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.setRequestProperty("xi-api-key", prefs.elevenKey)
            c.setRequestProperty("Content-Type", "application/json")
            c.connectTimeout = 10000
            c.readTimeout = 20000
            c.doOutput = true
            val body = JSONObject().put("text", text).put("model_id", "eleven_flash_v2_5").toString()
            c.outputStream.use { it.write(body.toByteArray()) }
            if (c.responseCode !in 200..299) return null
            val f = File(ctx.cacheDir, "arthur_tts.mp3")
            c.inputStream.use { input -> f.outputStream().use { out -> input.copyTo(out) } }
            f
        } catch (e: Exception) {
            null
        }
    }

    private fun playFile(f: File, done: () -> Unit) {
        try {
            player?.release()
            val p = MediaPlayer()
            p.setDataSource(f.absolutePath)
            p.setOnCompletionListener {
                it.release()
                done()
            }
            p.setOnErrorListener { mp, _, _ ->
                mp.release()
                done()
                true
            }
            p.prepare()
            p.start()
            player = p
        } catch (e: Exception) {
            done()
        }
    }

    fun shutdown() {
        tts?.shutdown()
        player?.release()
    }
}
