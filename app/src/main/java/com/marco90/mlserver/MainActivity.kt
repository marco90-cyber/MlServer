package com.marco90.mlserver

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.marco90.mlserver.control.ServerService
import com.marco90.mlserver.foto.data.AppSettings
import com.marco90.mlserver.ui.Root

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && AppSettings.get(this).autoUpdateCheck) {
            AppUpdate.checkQuietly(this)
        }
        enableEdgeToEdge()
        setContent { Root() }
    }

    override fun onResume() {
        super.onResume()
        // se il controllo remoto è partito da solo, con l'app aperta riprende posizione, fotocamera e microfono
        if (ServerService.running.value) {
            runCatching { startForegroundService(Intent(this, ServerService::class.java)) }
        }
    }
}
