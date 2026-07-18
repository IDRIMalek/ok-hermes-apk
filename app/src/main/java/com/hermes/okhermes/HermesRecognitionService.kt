package com.hermes.okhermes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * RecognitionService minimal — requis par VoiceInteractionService
 * pour être détecté comme assistant valide.
 */
class HermesRecognitionService : RecognitionService() {

    override fun onStartListening(intent: Intent?, listener: Callback?) {
        Log.i("OkHermes", "HermesRecognitionService: onStartListening")
    }

    override fun onCancel(listener: Callback?) {
        Log.i("OkHermes", "HermesRecognitionService: onCancel")
    }

    override fun onStopListening(listener: Callback?) {
        Log.i("OkHermes", "HermesRecognitionService: onStopListening")
    }
}
