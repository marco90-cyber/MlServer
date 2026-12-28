package com.marco90.mlserver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.marco90.mlserver.control.ServerService
import com.marco90.mlserver.control.prefs
import com.marco90.mlserver.foto.data.AppLog
import com.marco90.mlserver.foto.data.AppSettings
import com.marco90.mlserver.foto.net.Net
import com.marco90.mlserver.foto.net.start

/** Riavvia i server dopo l'accensione o un aggiornamento dell'app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val p = prefs(context)
        // aggiornamento chiesto da remoto: tutto quello che era acceso deve tornare su
        val updated = intent.action == Intent.ACTION_MY_PACKAGE_REPLACED && p.getBoolean("restart", false)
        val controlWasOn = p.getBoolean("restart", false)
        p.edit().remove("restart").apply()

        val s = AppSettings.get(context)
        if (s.netDesired && (s.netAutoStart || updated)) {
            try { Net.start(context) } catch (e: Exception) { AppLog.e("Rete", "Riavvio automatico non riuscito", e) }
        }
        if ((updated && controlWasOn) || p.getBoolean("autostart", false)) {
            runCatching {
                context.startForegroundService(
                    Intent(context, ServerService::class.java).putExtra(ServerService.FROM_BOOT, true)
                )
            }
        }
    }
}
