package com.hermes.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.util.Locale

/**
 * Hermes Voice Service — écoute STT continue, détecte "Ok Hermès" dans le texte,
 * envoie la commande à Telegram.
 *
 * Zéro SDK externe, zéro clé API. Le wake word est détecté par le texte retourné
 * par Android SpeechRecognizer. Si le texte commence par "ok hermès" (ou variantes),
 * le wake word est retiré et le reste est envoyé à Telegram.
 * Sinon, le texte est envoyé tel quel (mode dictée continue).
 */
class HermesVoiceService : Service() {

    companion object {
        private const val TAG = "HermesVoice"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "hermes_voice_channel"

        // Wake word variants to detect (case-insensitive)
        private val WAKE_WORDS = listOf(
            "ok hermès",
            "ok hermes",
            "ok hermes",
            "ok ermès",
            "ok ermes",
            "d'accord hermès",
            "d'accord hermes",
        )
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isRecognizing = false
    private var telegramToken: String = ""
    private var telegramChatId: String = ""
    private var wakeWordMode: Boolean = true

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        loadConfig()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        startListening()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        speechRecognizer?.destroy()
        super.onDestroy()
    }

    private fun loadConfig() {
        val prefs = getSharedPreferences("hermes_voice", MODE_PRIVATE)
        telegramToken = prefs.getString("telegram_token", "") ?: ""
        telegramChatId = prefs.getString("telegram_chat_id", "") ?: ""
        wakeWordMode = prefs.getBoolean("wake_word_mode", true)
    }

    // ── Notification ────────────────────────────────────────────────

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.service_running))
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun vibrate() {
        val vibrator = getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(
                android.os.VibrationEffect.createOneShot(150, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(150)
        }
    }

    // ── Speech Recognition (continuous) ─────────────────────────────

    private fun startListening() {
        if (!hasMicrophonePermission()) {
            Log.e(TAG, "Microphone permission not granted")
            updateNotification("⚠️ Permission micro manquante")
            return
        }

        isRecognizing = true

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                updateNotification(if (wakeWordMode) "🎤 Dites « Ok Hermès »" else "🎤 Écoute…")
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                Log.w(TAG, "STT error: $error")
                // Restart after a short delay
                serviceScope.launch {
                    delay(500)
                    if (isRecognizing) restartListening()
                }
            }

            override fun onResults(results: android.os.Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val text = matches[0].trim().lowercase(Locale.FRENCH)
                    Log.i(TAG, "STT result: $text")

                    handleTranscription(text)
                }
                // Restart immediately
                serviceScope.launch {
                    delay(200)
                    if (isRecognizing) restartListening()
                }
            }

            override fun onPartialResults(partialResults: android.os.Bundle?) {}

            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })

        restartListening()
    }

    private fun restartListening() {
        val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.FRENCH)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fr-FR")
            // Continuous listening: partial results enabled
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Minimum speech length (ms)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2000)
            // Silence timeout (ms)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500)
        }
        speechRecognizer?.startListening(intent)
    }

    // ── Wake word detection & command processing ────────────────────

    private fun handleTranscription(text: String) {
        val cleaned = text.trim().lowercase(Locale.FRENCH)

        if (wakeWordMode) {
            // Look for wake word in the transcription
            for (ww in WAKE_WORDS) {
                if (cleaned.startsWith(ww) || cleaned.contains(ww)) {
                    // Extract the command after the wake word
                    val command = cleaned
                        .replace(ww, "", ignoreCase = true)
                        .trim()
                        .replaceFirst("^[\\s,\\-:;!?.]+".toRegex(), "")
                        .replaceFirst("[\\s,\\-:;!?.]+$".toRegex(), "")

                    val finalCommand = if (command.isEmpty()) {
                        // Wake word only — send as "Ok Hermès"
                        "Ok Hermès"
                    } else {
                        command.replaceFirstChar { it.uppercase() }
                    }

                    Log.i(TAG, "Wake word detected! Command: $finalCommand")
                    vibrate()
                    sendToTelegram(finalCommand)
                    return
                }
            }
            // Wake word not detected in this transcription — ignore
            Log.d(TAG, "No wake word in: $cleaned")
        } else {
            // Direct mode: send everything to Telegram
            sendToTelegram(text.replaceFirstChar { it.uppercase() })
        }
    }

    // ── Telegram send ───────────────────────────────────────────────

    private fun sendToTelegram(command: String) {
        if (telegramToken.isEmpty() || telegramChatId.isEmpty()) {
            Log.w(TAG, "Telegram not configured")
            updateNotification("⚠️ Telegram non configuré")
            return
        }

        serviceScope.launch {
            try {
                updateNotification("📤 « $command »")
                TelegramSender.send(telegramToken, telegramChatId, command)
                updateNotification("✅ « $command »")
                Log.i(TAG, "Sent to Telegram: $command")
            } catch (e: Exception) {
                Log.e(TAG, "Telegram send failed: ${e.message}")
                updateNotification("❌ Échec envoi")
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent) {
        // Restart if killed by user
        val restartIntent = Intent(applicationContext, HermesVoiceService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(restartIntent)
        } else {
            startService(restartIntent)
        }
        super.onTaskRemoved(rootIntent)
    }

    // ── Permissions ─────────────────────────────────────────────────

    private fun hasMicrophonePermission(): Boolean {
        val permission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
        return permission == PackageManager.PERMISSION_GRANTED
    }
}