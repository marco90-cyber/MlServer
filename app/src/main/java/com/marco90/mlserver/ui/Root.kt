package com.marco90.mlserver.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import android.os.SystemClock
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.marco.mltheme.MLGroup
import com.marco.mltheme.MLNavRow
import com.marco.mltheme.MLSettingsScaffold
import com.marco.mltheme.MLTheme
import com.marco.mltheme.MLThemeSettingsGroup
import com.marco90.mlserver.AppUpdateHost
import com.marco90.mlserver.control.ControlHome
import com.marco90.mlserver.control.HeroCard
import com.marco90.mlserver.control.PORT
import com.marco90.mlserver.control.ServerService
import com.marco90.mlserver.control.accessKey
import com.marco90.mlserver.control.addresses
import com.marco90.mlserver.control.battery
import com.marco90.mlserver.foto.data.Volumes
import com.marco90.mlserver.foto.data.formatSize
import com.marco90.mlserver.control.prefs
import com.marco90.mlserver.foto.net.Net
import com.marco90.mlserver.foto.net.start
import com.marco90.mlserver.foto.net.stop
import com.marco90.mlserver.foto.ui.LogScreen
import com.marco90.mlserver.foto.ui.ServerScreen
import com.marco90.mlserver.foto.ui.UpdatesScreen
import com.marco90.mlserver.foto.ui.updateSummary
import kotlinx.coroutines.delay

private enum class Page { HOME, FILES, CONTROL, PERMISSIONS, SETTINGS, UPDATES, LOG }

@Composable
fun Root() {
    MLTheme {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            val ctx = LocalContext.current
            var page by rememberSaveable {
                mutableStateOf(if (prefs(ctx).getBoolean("setupDone", false)) Page.HOME else Page.PERMISSIONS)
            }
            fun back() {
                page = when (page) {
                    Page.LOG -> Page.UPDATES
                    Page.UPDATES -> Page.SETTINGS
                    else -> Page.HOME
                }
            }
            // il controllo remoto gestisce da sé il tasto indietro
            BackHandler(enabled = page != Page.HOME && page != Page.CONTROL) { back() }
            when (page) {
                Page.HOME -> Home { page = it }
                Page.FILES -> ServerScreen(onBack = ::back)
                Page.CONTROL -> ControlHome(::back) { page = Page.PERMISSIONS }
                Page.PERMISSIONS -> PermissionsScreen { page = Page.HOME }
                Page.SETTINGS -> SettingsPage(::back) { page = it }
                Page.UPDATES -> UpdatesScreen(::back) { page = Page.LOG }
                Page.LOG -> LogScreen(::back)
            }
            AppUpdateHost()
        }
    }
}

/** La pagina principale: un riquadro per ogni server. I server nuovi si aggiungono qui. */
@Composable
private fun Home(open: (Page) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val files by Net.status.collectAsStateWithLifecycle()
    val control = ServerService.running.value
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { tick++; delay(3000) }
        }
    }
    val missing = remember(tick) { missingPermissions(ctx) }
    val ip = remember(tick) { addresses().firstOrNull() }

    MLSettingsScaffold("MlServer", onBack = null, actions = {
        IconButton(onClick = { open(Page.SETTINGS) }) { Icon(Icons.Outlined.Settings, "Impostazioni") }
    }) {
        ModuleCard(
            "Foto e file", "Server FTP e browser, per MLFoto e PC",
            files.running, files.ftpUrl ?: files.httpUrl ?: files.davUrl, files.error,
            onSwitch = { if (it) Net.start(ctx) else Net.stop(ctx) }
        ) { open(Page.FILES) }
        ModuleCard(
            "Controllo remoto", "Da MLControl o dal browser",
            control, ip?.let { "http://$it:$PORT  ·  chiave ${accessKey(ctx)}" }, null,
            onSwitch = { on -> switchControl(ctx, on) }
        ) { open(Page.CONTROL) }
        StatusCard(tick, files.clients, control)
        MLGroup("Telefono") {
            MLNavRow(
                "Permessi", if (missing == 0) "Tutti concessi" else "$missing da concedere",
                icon = Icons.Outlined.Security
            ) { open(Page.PERMISSIONS) }
        }
    }
}

/** Come sta il telefono che fa da server. */
@Composable
private fun StatusCard(tick: Int, fileClients: Int, control: Boolean) {
    val ctx = LocalContext.current
    val rows = remember(tick, fileClients, control) {
        buildList {
            val b = battery(ctx)
            add("Batteria" to "${b.level}%${if (b.charging) ", in carica" else ""} · ${b.temp.toInt()} °C")
            for (v in Volumes.all()) {
                val free = formatSize(v.dir.usableSpace)
                add((if (v.primary) "Memoria interna" else v.name) to "$free liberi di ${formatSize(v.dir.totalSpace)}")
            }
            add("Telefono acceso da" to since(SystemClock.elapsedRealtime()))
            if (control) add("Controllo attivo da" to since(System.currentTimeMillis() - ServerService.startedAt))
            val connected = fileClients + if (control) ServerService.clients().size else 0
            add("Dispositivi collegati" to "$connected")
        }
    }
    HeroCard {
        Text("Stato del server", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        rows.forEach { (name, value) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(name, modifier = Modifier.weight(1f))
                Text(value, textAlign = TextAlign.End, modifier = Modifier.weight(1.4f))
            }
        }
    }
}

private fun since(ms: Long): String {
    val min = ms.coerceAtLeast(0) / 60000
    return when {
        min >= 1440 -> "${min / 1440} g ${min % 1440 / 60} h"
        min >= 60 -> "${min / 60} h ${min % 60} min"
        else -> "$min min"
    }
}

private fun switchControl(ctx: Context, on: Boolean) {
    val service = Intent(ctx, ServerService::class.java)
    if (on) ctx.startForegroundService(service) else ctx.stopService(service)
}

@Composable
private fun ModuleCard(
    title: String, note: String, running: Boolean, address: String?, error: String?,
    onSwitch: (Boolean) -> Unit, onOpen: () -> Unit
) {
    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(if (running) "Attivo" else "Spento")
            }
            Switch(running, onSwitch)
        }
        Text(if (running && address != null) address else note, style = MaterialTheme.typography.bodyMedium)
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        FilledTonalButton(onOpen) { Text("Apri") }
    }
}

@Composable
private fun SettingsPage(onBack: () -> Unit, open: (Page) -> Unit) {
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    MLSettingsScaffold(title = "Impostazioni", onBack = onBack) {
        MLThemeSettingsGroup()
        MLGroup("Telefono") {
            MLNavRow("Permessi", "Controlla e concedi", icon = Icons.Outlined.Security) { open(Page.PERMISSIONS) }
        }
        MLGroup("Aggiornamenti e debug") {
            MLNavRow("Aggiornamenti", updateSummary(), icon = Icons.Outlined.SystemUpdate) { open(Page.UPDATES) }
            MLNavRow("Log", "Registro di quello che fa l'app", icon = Icons.Outlined.Terminal) { open(Page.LOG) }
        }
        MLGroup("Info") {
            MLNavRow("MlServer", "Versione $version · fa parte delle MLapps · GPL-3.0", icon = Icons.Outlined.Info, trailing = null) {}
            MLNavRow("Codice sorgente", "github.com/marco90-cyber/MlServer", icon = Icons.Outlined.Code) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/marco90-cyber/MlServer")))
            }
        }
    }
}
