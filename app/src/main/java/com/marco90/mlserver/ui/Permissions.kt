package com.marco90.mlserver.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.marco90.mlserver.AppUpdate
import com.marco90.mlserver.control.ScreenService
import com.marco90.mlserver.control.granted
import com.marco90.mlserver.control.hasBackgroundLocation
import com.marco90.mlserver.control.hasCamera
import com.marco90.mlserver.control.hasLocation
import com.marco90.mlserver.control.hasMic
import com.marco90.mlserver.control.hasUsageAccess
import com.marco90.mlserver.control.prefs

private class Item(val id: String, val title: String, val note: String, val granted: (Context) -> Boolean)

private fun hasNotifications(ctx: Context) =
    Build.VERSION.SDK_INT < 33 || granted(ctx, Manifest.permission.POST_NOTIFICATIONS)

private fun items() = listOf(
    Item("files", "Accesso a tutti i file", "Salvare le foto ricevute e gestire i file") { Environment.isExternalStorageManager() },
    Item("notify", "Notifiche", "Stato dei server e avvisi") { hasNotifications(it) },
    Item("battery", "Batteria senza limiti", "Android non ferma i server") {
        it.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(it.packageName)
    },
    Item("location", "Posizione", "Mappa del telefono e nome della rete Wi-Fi") { hasLocation(it) },
    Item("always", "Posizione sempre", "Scegli \"Consenti sempre\"") { hasBackgroundLocation(it) },
    Item("camera", "Fotocamera da remoto", "Guardare dalle fotocamere") { hasCamera(it) },
    Item("mic", "Microfono da remoto", "Ascoltare dal vivo") { hasMic(it) },
    Item("usage", "Utilizzo delle app", "Traffico dati e uso delle app") { hasUsageAccess(it) },
    Item("install", "Installare aggiornamenti", "MlServer si aggiorna anche da remoto") { AppUpdate.canInstall(it) },
    Item("overlay", "Mostra sopra altre app", "Riattiva camera e microfono, apre le app") { Settings.canDrawOverlays(it) },
    Item("policy", "Non disturbare", "Silenzioso e Non disturbare da remoto") {
        it.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    },
    Item("write", "Impostazioni di sistema", "Luminosità e spegnimento dello schermo") { Settings.System.canWrite(it) },
    Item("steps", "Attività fisica", "Leggere il contapassi tra i sensori") { granted(it, Manifest.permission.ACTIVITY_RECOGNITION) },
    Item("apps", "Gestione app da remoto", "Aprire, installare e disinstallare") { prefs(it).getBoolean("apps", false) },
    Item("screen", "Schermo da remoto", "Accessibilità: attiva MlServer") {
        ScreenService.enabled(it) && prefs(it).getBoolean("screen", false)
    }
)

/** Quanti permessi mancano (per la riga di riepilogo). */
fun missingPermissions(ctx: Context): Int = items().count { it.id != "apps" && !it.granted(ctx) }

/** Benvenuto: tutti i permessi in una pagina, con le richieste una dopo l'altra. */
@SuppressLint("BatteryLife")
@Composable
fun PermissionsScreen(done: () -> Unit) {
    val ctx = LocalContext.current
    val all = remember { items() }
    var chosen by rememberSaveable {
        val first = !prefs(ctx).getBoolean("setupDone", false)
        mutableStateOf(all.map { it.id }.filter {
            when {
                it == "mic" -> !first && prefs(ctx).getBoolean("mic", false)
                // riaprendo la pagina non si riaccende quello che è stato spento
                !first && it in listOf("camera", "files", "apps", "screen") -> prefs(ctx).getBoolean(it, false)
                else -> true
            }
        }.joinToString(","))
    }
    var queue by rememberSaveable { mutableStateOf("") }
    var step by rememberSaveable { mutableIntStateOf(-1) }
    fun wants(id: String) = id in chosen.split(",")

    fun finish() {
        val edit = prefs(ctx).edit().putBoolean("setupDone", true)
        listOf("camera", "mic", "files").forEach { id ->
            if (wants(id) && all.first { it.id == id }.granted(ctx)) edit.putBoolean(id, true)
        }
        if (wants("apps")) edit.putBoolean("apps", true)
        if (wants("screen")) edit.putBoolean("screen", true)
        edit.apply()
        done()
    }

    val many = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { step++ }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { step++ }
    val page = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { step++ }
    val mine = Uri.parse("package:" + ctx.packageName)

    LaunchedEffect(step) {
        if (step < 0) return@LaunchedEffect
        val id = queue.split(",").getOrNull(step)
        if (id == null) {
            step = -1
            return@LaunchedEffect
        }
        runCatching {
            when (id) {
                "runtime" -> {
                    val list = mutableListOf<String>()
                    if (wants("notify") && Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
                    if (wants("location")) {
                        list += Manifest.permission.ACCESS_FINE_LOCATION
                        list += Manifest.permission.ACCESS_COARSE_LOCATION
                    }
                    if (wants("camera")) list += Manifest.permission.CAMERA
                    if (wants("mic")) list += Manifest.permission.RECORD_AUDIO
                    if (wants("steps")) list += Manifest.permission.ACTIVITY_RECOGNITION
                    if (list.isEmpty()) step++ else many.launch(list.toTypedArray())
                }
                "always" -> if (hasLocation(ctx) && !hasBackgroundLocation(ctx)) {
                    one.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else step++
                "files" -> if (!Environment.isExternalStorageManager()) {
                    page.launch(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, mine))
                } else step++
                "usage" -> if (!hasUsageAccess(ctx)) page.launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) else step++
                "battery" -> if (!all.first { it.id == "battery" }.granted(ctx)) {
                    page.launch(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, mine))
                } else step++
                "install" -> if (!AppUpdate.canInstall(ctx)) {
                    page.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, mine))
                } else step++
                "overlay" -> if (!Settings.canDrawOverlays(ctx)) {
                    page.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, mine))
                } else step++
                "policy" -> if (!all.first { it.id == "policy" }.granted(ctx)) {
                    page.launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                } else step++
                "write" -> if (!Settings.System.canWrite(ctx)) page.launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, mine)) else step++
                "screen" -> if (!ScreenService.enabled(ctx)) page.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) else step++
                else -> step++
            }
        }.onFailure { step++ }
    }

    /** Chiede i permessi elencati, nell'ordine giusto. */
    fun request(ids: List<String>) {
        val pages = listOf("always", "files", "usage", "battery", "install", "overlay", "policy", "write", "screen")
        queue = (listOf("runtime") + pages.filter { it in ids || (it == "files" && !Environment.isExternalStorageManager()) }).joinToString(",")
        step = 0
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.height(16.dp))
                Text("Benvenuto in MlServer", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Questo telefono diventa il tuo server. Lascia la spunta a quello che ti serve e tocca «Concedi»: " +
                        "le richieste arrivano una dopo l'altra. Nelle pagine di Android attiva la voce e torna indietro.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                all.forEach { item ->
                    val ok = step.let { item.granted(ctx) } // si rilegge dopo ogni richiesta
                    fun toggle() {
                        val set = chosen.split(",").filter { s -> s.isNotEmpty() && s != item.id }
                        chosen = (if (!wants(item.id)) set + item.id else set).joinToString(",")
                    }
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !ok) { toggle() }.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(ok || wants(item.id), { toggle() }, enabled = !ok)
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.Medium)
                                Text(
                                    if (ok) "Concesso" else item.note, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Text(
                    "Se l'Accessibilità risulta grigia: apri Info app, menu ⋮ in alto, «Consenti impostazioni con limitazioni».",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, mine)) }) { Text("Apri Info app") }
            }
            Button({ request(chosen.split(",")) }, Modifier.fillMaxWidth().height(52.dp)) { Text("Concedi") }
            TextButton({ finish() }, Modifier.fillMaxWidth()) { Text("Continua") }
        }
    }
}
