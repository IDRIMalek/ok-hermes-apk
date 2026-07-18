package com.hermes.okhermes

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import java.util.Locale

class VoiceService : Service() {

    companion object {
        private const val NOTIF_ID = 1001
        private const val CHANNEL_ID = "ok_hermes_channel"
        private val WAKE_WORDS = listOf("ok hermès", "ok hermes", "okay hermes", "au cas hermès")
    }

    private var recognizer: SpeechRecognizer? = null
    private var running = false
    private var waitingForCommand = false
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        log("Service onStartCommand")
        try {
            // Android 14 : startForeground DOIT déclarer le type microphone
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID,
                    buildNotification("🎤 Ok Hermès actif"),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIF_ID, buildNotification("🎤 Ok Hermès actif"))
            }
            log("✅ Foreground démarré (type microphone)")
        } catch (e: Exception) {
            log("❌ startForeground a échoué: ${e.javaClass.simpleName}: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        if (!running) {
            running = true
            startListening()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        try {
            recognizer?.stopListening()
            recognizer?.destroy()
        } catch (_: Exception) {}
        log("⏹️ Service détruit")
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // L'utilisateur swipe l'app → on redémarre pour rester en écoute
        log("⚠️ App swipée — redémarrage du service")
        val restart = Intent(applicationContext, VoiceService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            applicationContext.startForegroundService(restart)
        } else {
            applicationContext.startService(restart)
        }
        super.onTaskRemoved(rootIntent)
    }

    // ── STT ─────────────────────────────────────────────────────────

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            log("❌ SpeechRecognizer NON DISPONIBLE sur cet appareil")
            return
        }
        log("🎧 SpeechRecognizer disponible — démarrage de l'écoute")

        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    log("🎤 Prêt — parlez (« Ok Hermès … »)")
                    updateNotification("🎧 Écoute…")
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    updateNotification("⏳ Traitement…")
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Erreur audio"
                        SpeechRecognizer.ERROR_CLIENT -> "Erreur client"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "PERMISSION MICRO REFUSÉE"
                        SpeechRecognizer.ERROR_NETWORK -> "Erreur réseau"
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Timeout réseau"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Rien compris"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Reco occupée"
                        SpeechRecognizer.ERROR_SERVER -> "Erreur serveur Google"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Silence — rien dit"
                        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "Trop de requêtes (quota Google)"
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "Français non supporté hors-ligne"
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Langue indisponible"
                        SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT -> "Vérif support impossible"
                        else -> "Erreur $error"
                    }
                    log("⚠️ STT: $msg")
                    waitingForCommand = false
                    restartWithDelay(if (error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS) 5000 else 800)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull() ?: ""
                    log("📝 Entendu: « $text »")
                    handleText(text)
                    if (!waitingForCommand) {
                        restartWithDelay(800)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        recognizer?.startListening(buildRecognizerIntent())
    }

    private fun buildRecognizerIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }
    }

    private fun restartWithDelay(ms: Long) {
        if (!running) return
        android.os.Handler(mainLooper).postDelayed({
            if (running) {
                try {
                    recognizer?.startListening(buildRecognizerIntent())
                } catch (e: Exception) {
                    log("❌ Redémarrage STT échoué: ${e.message}")
                }
            }
        }, ms)
    }

    // ── Wake word + envoi ───────────────────────────────────────────

    private fun handleText(raw: String) {
        val cleaned = raw.trim().lowercase(Locale.FRENCH)
        for (ww in WAKE_WORDS) {
            val idx = cleaned.indexOf(ww)
            if (idx >= 0) {
                val command = cleaned.substring(idx + ww.length).trim().removePrefix(",").trim()
                if (command.isEmpty()) {
                    log("🟢 Wake word détecté — je t'écoute…")
                    playFeedback()
                    updateNotification("🟢 Je t'écoute…")
                    waitingForCommand = true
                    // Pause de 3s pour que l'utilisateur parle
                    handler.postDelayed({
                        if (waitingForCommand) {
                            waitingForCommand = false
                            updateNotification("🎤 Ok Hermès actif")
                            restartWithDelay(800)
                        }
                    }, 3000)
                    return
                }
                log("🟢 WAKE WORD! Commande: « $command »")
                waitingForCommand = false
                sendToTelegram(command)
                return
            }
        }
        if (waitingForCommand) {
            // L'utilisateur a parlé après le wake word
            log("🟢 Commande après wake word: « $cleaned »")
            waitingForCommand = false
            sendToTelegram(cleaned)
        } else {
            log("⚪ Pas de wake word — ignoré")
            updateNotification("🎤 Ok Hermès actif")
        }
    }

    private fun playFeedback() {
        // Son système de notification
        try {
            val notification = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(applicationContext, notification)
            ringtone?.play()
        } catch (e: Exception) {
            log("⚠️ Son échoué: ${e.message}")
        }
        // Vibration courte
        try {
            val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(200)
            }
        } catch (e: Exception) {
            log("⚠️ Vibration échouée: ${e.message}")
        }
    }

    private fun sendToTelegram(command: String) {
        val prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
        val token = prefs.getString("telegram_token", "") ?: ""
        val chatId = prefs.getString("telegram_chat_id", "") ?: ""

        if (token.isEmpty() || chatId.isEmpty()) {
            log("⚠️ Config Telegram MANQUANTE — renseigne token + chat ID dans l'app")
            updateNotification("⚠️ Config manquante")
            return
        }

        updateNotification("📤 Envoi…")
        Thread {
            try {
                TelegramSender.send(token, chatId, command)
                log("✅ Envoyé à Telegram: « $command »")
                updateNotification("✅ « $command »")
            } catch (e: Exception) {
                log("❌ Échec envoi Telegram: ${e.message}")
                updateNotification("❌ Échec envoi")
            }
        }.start()
    }

    // ── Notification + log ──────────────────────────────────────────

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply { description = getString(R.string.channel_description) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, buildNotification(text))
    }

    private fun log(msg: String) {
        android.util.Log.i("OkHermes", msg)
        sendBroadcast(Intent(MainActivity.ACTION_DEBUG_LOG).apply {
            putExtra(MainActivity.EXTRA_LOG, msg)
            setPackage(packageName)
        })
    }
}
