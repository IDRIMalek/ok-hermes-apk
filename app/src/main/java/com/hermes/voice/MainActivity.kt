package com.hermes.voice

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar

class MainActivity : AppCompatActivity() {

    private lateinit var buttonToggle: MaterialButton
    private lateinit var textStatus: android.widget.TextView
    private lateinit var textLastCommand: android.widget.TextView
    private var serviceRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        textStatus = findViewById(R.id.textStatus)
        buttonToggle = findViewById(R.id.buttonToggle)
        textLastCommand = findViewById(R.id.textLastCommand)

        buttonToggle.setOnClickListener {
            if (serviceRunning) {
                stopService()
            } else {
                startService()
            }
        }
    }

    private fun startService() {
        val intent = Intent(this, HermesVoiceService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        serviceRunning = true
        buttonToggle.text = getString(R.string.stop_service)
        textStatus.text = getString(R.string.service_running)
    }

    private fun stopService() {
        val intent = Intent(this, HermesVoiceService::class.java)
        stopService(intent)
        serviceRunning = false
        buttonToggle.text = getString(R.string.start_service)
        textStatus.text = getString(R.string.start_service)
    }

    /** Called by the service to update the UI with the last transcribed command */
    fun onCommandSent(command: String) {
        runOnUiThread {
            textLastCommand.text = command
        }
    }
}