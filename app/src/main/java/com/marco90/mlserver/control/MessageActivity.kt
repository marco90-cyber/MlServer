package com.marco90.mlserver.control

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.marco.mltheme.MLTheme

/** Messaggio da remoto a tutto schermo, anche con il telefono bloccato. */
class MessageActivity : ComponentActivity() {
    private var text by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        text = intent.getStringExtra("text").orEmpty()
        setContent {
            MLTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Messaggio", style = MaterialTheme.typography.titleMedium)
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text, Modifier.verticalScroll(rememberScrollState()), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                                style = if (text.length < 80) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium
                            )
                        }
                        Button({ finish() }, Modifier.fillMaxWidth().height(64.dp)) { Text("Ho letto") }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        text = intent.getStringExtra("text").orEmpty()
    }
}
