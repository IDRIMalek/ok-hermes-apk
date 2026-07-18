package com.hermes.okhermes

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService

/**
 * VoiceInteractionService — permet à "Ok Hermès" d'apparaître
 * dans Settings → Apps → Default apps → Digital assistant app.
 */
class HermesVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
        android.util.Log.i("OkHermes", "HermesVoiceInteractionService ready")
    }

    override fun onLaunchVoiceAssistFromKeyguard() {
        super.onLaunchVoiceAssistFromKeyguard()
        android.util.Log.i("OkHermes", "Voice assist lancé depuis keyguard")
    }

    override fun onGetSupportedVoiceActions(voiceActions: MutableSet<String>): MutableSet<String> {
        return mutableSetOf()
    }
}
