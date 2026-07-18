package com.hermes.okhermes

import android.content.Context
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.util.Log

/**
 * VoiceInteractionSessionService — crée une session quand l'utilisateur
 * invoque l'assistant (bouton, geste, ou « Ok Hermès » via DSP).
 */
class HermesVoiceInteractionSessionService : VoiceInteractionSessionService() {

    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        Log.i("OkHermes", "HermesVoiceInteractionSessionService: nouvelle session")
        return HermesVoiceInteractionSession(this)
    }
}
