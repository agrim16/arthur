package com.agrim.arthur

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.io.IOException
import java.util.concurrent.Executors

class ArthurService : Service() {

    companion object {
        const val CHANNEL = "jarvis"
        const val NOTIF_ID = 1
        const val ACTION_STOP = "com.agrim.arthur.STOP"
        const val ACTION_LISTEN = "com.agrim.arthur.LISTEN"

        @Volatile
        var running = false

        fun ensureChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "JARVIS", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var prefs: Prefs
    private lateinit var speaker: Speaker
    private var model: Model? = null
    private var wake: SpeechService? = null
    private var recognizer: SpeechRecognizer? = null
    private var busy = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        prefs = Prefs(this)
        speaker = Speaker(this, prefs)
        ensureChannel(this)

        val n = buildNotif("Starting…")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, n)
        }

        StorageService.unpack(this, "model-en-us", "model",
            { m: Model ->
                model = m
                startWake()
            },
            { e: IOException -> setStatus("Model error: " + e.message) }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_LISTEN) {
            if (model != null && !busy) {
                busy = true
                main.post { onWake() }
            }
            return START_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            ArthurOverlay.dismiss()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        ArthurOverlay.dismiss()
        stopWake()
        cleanupRecognizer()
        io.shutdown()
        speaker.shutdown()
        model?.close()
        super.onDestroy()
    }

    // ---------- wake word ----------

    private fun startWake() {
        val m = model ?: return
        if (!running) return
        stopWake()

        try {
            val rec = Recognizer(m, 16000.0f, "[\"hey arthur\", \"arthur\", \"[unk]\"]")
            val svc = SpeechService(rec, 16000.0f)

            svc.startListening(object : org.vosk.android.RecognitionListener {
                override fun onPartialResult(hypothesis: String?) = check(hypothesis)
                override fun onResult(hypothesis: String?) = check(hypothesis)
                override fun onFinalResult(hypothesis: String?) {}
                override fun onError(exception: Exception?) {
                    main.postDelayed({ startWake() }, 2000)
                }
                override fun onTimeout() {}
            })

            wake = svc
            busy = false
            setStatus("Listening for “Hey Jarvis”")
        } catch (e: Exception) {
            setStatus("Mic error: " + e.message)
        }
    }

    private fun stopWake() {
        try {
            wake?.stop()
            wake?.shutdown()
        } catch (_: Exception) {
        }
        wake = null
    }

    private fun check(hypothesis: String?) {
        if (hypothesis != null && hypothesis.contains("jarvis") && !busy) {
            busy = true
            main.post { onWake() }
        }
    }

    // ---------- voice interaction ----------

    private fun onWake() {
        stopWake()

        showOverlay("", "", "Listening to you…")

        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 80)
                .startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        } catch (_: Exception) {
        }

        setStatus("Listening…")
        main.postDelayed({ listen() }, 450)
    }

    private fun showOverlay(heard: String, action: String, status: String) {
        if (!Settings.canDrawOverlays(this)) {
            setStatus("Enable Display over other apps for JARVIS floating screen")
            return
        }

        ArthurOverlay.show(this, heard, action, status)
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            finishTurn("Speech recognition isn't available on this phone.")
            return
        }

        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r

        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                showOverlay("", "", "Speak now…")
            }
            override fun onBeginningOfSpeech() {
                showOverlay("", "", "Hearing you…")
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                showOverlay("", "", "Understanding…")
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                cleanupRecognizer()
                showOverlay("", "", "Didn't catch that. Try again.")
                finishTurn("")
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull() ?: ""

                cleanupRecognizer()
                handle(text)
            }
        })

        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }

        r.startListening(i)
    }

    private fun cleanupRecognizer() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun describeAction(cmd: Command): String {
        return when (cmd.action.lowercase()) {
            "call" -> "Call ${cmd.contact}"
            "whatsapp" -> "Send WhatsApp message to ${cmd.contact}"
            "open_app" -> "Open ${cmd.app}"
            "reply" -> cmd.text.ifBlank { "Answer your request" }
            else -> "Process your request"
        }
    }

    private fun handle(text: String) {
        if (text.isBlank()) {
            showOverlay("", "", "No speech detected")
            finishTurn("")
            return
        }

        showOverlay(text, "", "Understanding your request…")
        setStatus("Heard: $text")

        io.execute {
            val cmd = Brain.ask(prefs, text)

            main.post {
                val action = describeAction(cmd)
                showOverlay(text, action, "Executing…")
                setStatus("Executing: $action")

                val say = try {
                    Actions.run(this, cmd, prefs)
                } catch (e: Exception) {
                    "I couldn't complete that action: ${e.message ?: "Unknown error"}"
                }

                showOverlay(text, action, "Completed")
                finishTurn(say)
            }
        }
    }

    private fun finishTurn(say: String) {
        if (say.isNotBlank()) {
            showOverlay("", "", say)
        }

        speaker.speak(say) {
            main.postDelayed({
                ArthurOverlay.dismiss()
                startWake()
            }, 600)
        }
    }

    // ---------- notification ----------

    private fun setStatus(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, buildNotif(text))
    }

    private fun buildNotif(text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ArthurService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
            "Stop",
            stop
        ).build()

        return Notification.Builder(this, CHANNEL)
            .setContentTitle("JARVIS")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(open)
            .addAction(stopAction)
            .setOngoing(true)
            .build()
    }
}
