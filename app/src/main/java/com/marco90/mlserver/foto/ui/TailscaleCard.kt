package com.marco90.mlserver.foto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.marco90.mlserver.foto.data.AppSettings
import com.marco90.mlserver.foto.net.Tailscale

/** Stato di Tailscale (uso fuori casa) con il tasto per aprirlo. */
@Composable
fun TailscaleCard(address: String?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val installed = remember(address) { Tailscale.installed(ctx) }
    Column(
        modifier.fillMaxWidth().background(cs.surfaceContainer, androidx.compose.foundation.shape.RoundedCornerShape(24.dp)).padding(16.dp)
    ) {
        Text(if (address != null) "Tailscale attivo" else "Tailscale non attivo", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
        Text(
            when {
                address != null -> "Fuori casa sei raggiungibile come $address"
                installed -> "Attivalo per usare il server anche fuori casa"
                else -> "Installalo per usare il server anche fuori casa"
            },
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
        )
        androidx.compose.material3.TextButton(onClick = { Tailscale.open(ctx) }) {
            Text(if (installed) "Apri Tailscale" else "Installa Tailscale")
        }
        if (installed) {
            val s = com.marco90.mlserver.foto.data.AppSettings.get(ctx)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Attivazione automatica", style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                    Text("Si accende avviando il server", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(checked = s.tailscaleAuto, onCheckedChange = { s.tailscaleAuto = it })
            }
        }
    }
}
