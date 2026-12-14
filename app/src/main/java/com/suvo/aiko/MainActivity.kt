package com.suvo.aiko

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.suvo.aiko.service.AikoForegroundService
import com.suvo.aiko.ui.AikoApp
import com.suvo.aiko.ui.AikoViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        startAgentService()
        setContent {
            val vm: AikoViewModel = viewModel()
            AikoApp(viewModel = vm)
        }
    }

    private fun startAgentService() {
        val intent = Intent(this, AikoForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}
