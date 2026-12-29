package com.marco90.mlserver.control

import android.app.PendingIntent
import android.app.usage.StorageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** Gestione delle app: elenco, apertura, pagina di sistema, disinstallazione e installazione. */
object Apps {
    @Volatile var message = ""

    private fun list(ctx: Context): String {
        val pm = ctx.packageManager
        val stats = if (hasUsageAccess(ctx)) ctx.getSystemService(StorageStatsManager::class.java) else null
        val apps = pm.getInstalledApplications(0).mapNotNull { app ->
            val system = app.flags and ApplicationInfo.FLAG_SYSTEM != 0
            val launch = pm.getLaunchIntentForPackage(app.packageName) != null
            if (system && !launch) return@mapNotNull null
            val size = runCatching {
                stats?.queryStatsForPackage(StorageManager.UUID_DEFAULT, app.packageName, Process.myUserHandle())
            }.getOrNull()
            JSONObject().put("package", app.packageName).put("name", pm.getApplicationLabel(app).toString())
                .put("version", runCatching { pm.getPackageInfo(app.packageName, 0).versionName }.getOrNull().orEmpty())
                .put("system", system).put("launch", launch)
                .put("bytes", size?.let { it.appBytes + it.dataBytes } ?: 0L)
                .put("size", size?.let { bytesText(it.appBytes + it.dataBytes) }.orEmpty())
                .put("cache", size?.let { bytesText(it.cacheBytes) }.orEmpty())
        }.sortedBy { it.getString("name").lowercase() }
        return JSONObject().put("message", message).put("apps", JSONArray(apps)).toString()
    }

    fun show(ctx: Context, intent: Intent, ok: String): Response {
        if (!Settings.canDrawOverlays(ctx) && ScreenService.instance == null) {
            return Response.text(409, "Sul telefono serve \"Mostra sopra altre app\" o l'Accessibilità")
        }
        wakeScreen(ctx)
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return Response.text(200, ok)
    }

    private fun install(ctx: Context, r: Request): Response {
        if (r.length <= 0) return Response.text(400, "File vuoto")
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            var left = r.length
            session.openWrite("apk", 0, r.length).use { out ->
                val buffer = ByteArray(1 shl 16)
                while (left > 0) {
                    val n = r.input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    left -= n
                }
                session.fsync(out)
            }
            if (left > 0) {
                session.abandon()
                return Response.text(400, "Trasferimento interrotto")
            }
            message = "Installazione in corso"
            val result = PendingIntent.getBroadcast(
                ctx, id, Intent(ctx, AppInstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(result.intentSender)
        }
        return Response.text(200, "Ricevuto. Se serve la conferma, toccala dalla pagina Schermo")
    }

    /** Icona dell'app in PNG, piccola. */
    private fun icon(ctx: Context, name: String): Response {
        val drawable = runCatching { ctx.packageManager.getApplicationIcon(name) }.getOrNull() ?: return Response.text(404, "App non trovata")
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, 96, 96)
        drawable.draw(Canvas(bitmap))
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Response(200, "image/png", emptyMap(), out.toByteArray())
    }

    fun handle(ctx: Context, r: Request): Response {
        if (!prefs(ctx).getBoolean("apps", false)) return Response.text(403, "Gestione app spenta sul telefono")
        if (r.method == "GET" && r.path == "/api/apps") return Response.json(list(ctx))
        if (r.method == "POST" && r.path == "/api/apps/install") return install(ctx, r)
        if (r.method == "GET" && r.path == "/api/apps/icon") return icon(ctx, r.query["package"].orEmpty())
        if (r.method != "POST") return Response.text(404, "Non trovato")
        val name = r.query["package"].orEmpty()
        if (runCatching { ctx.packageManager.getPackageInfo(name, 0) }.isFailure) return Response.text(404, "App non trovata")
        val uri = Uri.parse("package:$name")
        return when (r.path) {
            "/api/apps/open" -> {
                val launch = ctx.packageManager.getLaunchIntentForPackage(name) ?: return Response.text(409, "Non si può aprire")
                show(ctx, launch, "App aperta sul telefono")
            }
            "/api/apps/info" -> show(
                ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri),
                "Pagina aperta: in Schermo tocca Spazio, poi Svuota cache"
            )
            "/api/apps/uninstall" ->
                if (name == ctx.packageName) Response.text(403, "MlServer non si disinstalla da remoto")
                else show(ctx, Intent(Intent.ACTION_DELETE, uri), "Conferma dalla pagina Schermo")
            else -> Response.text(404, "Non trovato")
        }
    }
}

class AppInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Apps.message = "App installata"
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                Apps.message = "Conferma l'installazione dalla pagina Schermo"
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                wakeScreen(context)
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            else -> Apps.message = "Installazione non riuscita: " +
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        }
        serverEvents.add(context, Apps.message)
    }
}
