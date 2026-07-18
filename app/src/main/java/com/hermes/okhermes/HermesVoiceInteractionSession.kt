package com.hermes.okhermes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.util.Log

/**
 * VoiceInteractionSession — gère l'interaction quand l'utilisateur
 * invoque l'assistant (ex: « Ok Hermès » via hotword ou bouton home).
 */
class HermesVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        Log.i("OkHermes", "Session assistant affichée — démarrage écoute")

        // Démarrer le service d'écoute en premier plan
        val intent = Intent(context, VoiceService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    override fun onHide() {
        super.onHide()
        Log.i("OkHermes", "Session assistant cachée")
    }
}
