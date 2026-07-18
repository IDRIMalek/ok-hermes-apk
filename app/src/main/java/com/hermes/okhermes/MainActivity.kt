package com.hermes.okhermes

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    companion object {
        const val ACTION_DEBUG_LOG = "com.hermes.okhermes.DEBUG_LOG"
        const val EXTRA_LOG = "log"
        const val PREFS = "ok_hermes_prefs"
        private const val REQ_PERMISSIONS = 42
    }

    private lateinit var textStatus: TextView
    private lateinit var textDebug: TextView
    private lateinit var buttonToggle: MaterialButton
    private lateinit var buttonTestMic: MaterialButton
    private lateinit var buttonSave: MaterialButton
    private lateinit var editToken: TextInputEditText
    private lateinit var editChatId: TextInputEditText

    private var serviceRunning = false

    private val debugReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val log = intent?.getStringExtra(EXTRA_LOG) ?: return
            appendLog(log)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        textStatus = findViewById(R.id.textStatus)
        textDebug = findViewById(R.id.textDebug)
        buttonToggle = findViewById(R.id.buttonToggle)
        buttonTestMic = findViewById(R.id.buttonTestMic)
        buttonSave = findViewById(R.id.buttonSave)
        editToken = findViewById(R.id.editToken)
        editChatId = findViewById(R.id.editChatId)

        // Charger la config sauvegardée
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        editToken.setText(prefs.getString("telegram_token", ""))
        editChatId.setText(prefs.getString("telegram_chat_id", ""))

        appendLog("App démarrée. Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLog("Appareil: ${Build.MANUFACTURER} ${Build.MODEL}")

        buttonToggle.setOnClickListener {
            if (serviceRunning) stopVoiceService() else requestPermsThenStart()
        }

        buttonTestMic.setOnClickListener {
            requestPermsThenStart(testOnly = true)
        }

        buttonSave.setOnClickListener {
            prefs.edit()
                .putString("telegram_token", editToken.text.toString().trim())
                .putString("telegram_chat_id", editChatId.text.toString().trim())
                .apply()
            appendLog("✅ Config Telegram enregistrée")
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(ACTION_DEBUG_LOG)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(debugReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(debugReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(debugReceiver)
    }

    private fun requestPermsThenStart(testOnly: Boolean = false) {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            if (testOnly) testMicrophone() else startVoiceService()
        } else {
            appendLog("⚠️ Demande permissions: ${missing.joinToString()}")
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), REQ_PERMISSIONS)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMISSIONS) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                appendLog("✅ Permissions accordées")
            } else {
                appendLog("❌ Permission REFUSÉE — l'écoute ne pourra pas démarrer")
                textStatus.text = getString(R.string.permission_needed)
            }
        }
    }

    private fun startVoiceService() {
        try {
            val intent = Intent(this, VoiceService::class.java)
            ContextCompat.startForegroundService(this, intent)
            serviceRunning = true
            buttonToggle.text = getString(R.string.btn_stop)
            textStatus.text = getString(R.string.status_running)
            appendLog("▶️ Service démarré")
        } catch (e: Exception) {
            appendLog("❌ CRASH au démarrage du service: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun stopVoiceService() {
        stopService(Intent(this, VoiceService::class.java))
        serviceRunning = false
        buttonToggle.text = getString(R.string.btn_start)
        textStatus.text = getString(R.string.status_idle)
        appendLog("⏹️ Service arrêté")
    }

    private fun testMicrophone() {
        appendLog("🎤 Test micro: démarrage du service 5s…")
        textStatus.text = getString(R.string.status_listening)
        startVoiceService()
        textStatus.postDelayed({
            if (serviceRunning) stopVoiceService()
            appendLog("🎤 Test micro terminé — vérifie les logs ci-dessus")
        }, 5000)
    }

    fun appendLog(msg: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(Date())
        runOnUiThread {
            textDebug.append("[$ts] $msg\n")
        }
    }
}
