package com.marco90.mlserver.control

import android.content.Context
import android.content.Intent
import com.marco90.mlserver.foto.data.AppSettings
import com.marco90.mlserver.foto.data.SdMove
import com.marco90.mlserver.foto.net.Net
import com.marco90.mlserver.foto.net.NetService
import com.marco90.mlserver.foto.net.Tailscale
import com.marco90.mlserver.foto.net.Transfers
import com.marco90.mlserver.foto.net.start
import com.marco90.mlserver.foto.net.stop
import org.json.JSONArray
import org.json.JSONObject

/** La pagina Condivisione del pannello web: FTP, browser, disco di rete, TV, trasferimenti e scheda SD. */
object Share {
    private fun state(ctx: Context): JSONObject {
        val s = AppSettings.get(ctx)
        val st = Net.status.value
        val tail = Tailscale.address()
        val urls = JSONArray()
        for ((name, url) in listOf("FTP" to st.ftpUrl, "Browser" to st.httpUrl, "Disco di rete" to st.davUrl)) {
            if (url == null) continue
            urls.put(JSONObject().put("name", name).put("url", url))
            if (tail != null) urls.put(
                JSONObject().put("name", "$name con Tailscale")
                    .put("url", url.substringBefore("://") + "://" + tail + ":" + url.trimEnd('/').substringAfterLast(':'))
            )
        }
        val out = JSONObject()
            .put("running", st.running).put("error", st.error ?: "").put("clients", st.clients).put("network", Net.networkLabel(ctx))
            .put("ftp", s.netFtp).put("http", s.netHttp).put("dav", s.netDav).put("dlna", s.netDlna)
            .put("hidden", s.netShowHidden).put("auto", s.netAutoStart).put("random", s.netRandomPassword)
            .put("port", s.netPort).put("user", if (st.running) st.user else s.netUser)
            .put("password", if (st.running) st.password else if (s.netRandomPassword) "" else s.netPassword)
            .put("folders", s.netDlnaFolders).put("urls", urls).put("transfers", JSONArray(Transfers.json()))
        SdMove.sdCard()?.let { sd ->
            val move = SdMove.state.value
            out.put(
                "sd", JSONObject().put("name", sd.name).put("backup", SdMove.source.isDirectory)
                    .put("running", move.running).put("done", move.done).put("total", move.total).put("message", move.message ?: "")
            )
        }
        return out
    }

    /** Cambia solo le voci presenti; restituisce il problema, o null. */
    private fun change(s: AppSettings, o: JSONObject): String? {
        val ftp = o.optBoolean("ftp", s.netFtp)
        val http = o.optBoolean("http", s.netHttp)
        val dav = o.optBoolean("dav", s.netDav)
        val dlna = o.optBoolean("dlna", s.netDlna)
        if (!ftp && !http && !dav && !dlna) return "Almeno un servizio deve restare scelto"
        val user = o.optString("user", s.netUser).trim()
        if (!Regex("[A-Za-z0-9._-]{1,32}").matches(user)) return "Nel nome utente vanno solo lettere, numeri, punto, trattino"
        val password = o.optString("password", s.netPassword)
        if (o.has("password") && (password.length !in 4..64 || password.any { it.code !in 33..126 }))
            return "La password va da 4 a 64 caratteri, senza spazi né lettere accentate"
        s.netFtp = ftp
        s.netHttp = http
        s.netDav = dav
        s.netDlna = dlna
        s.netUser = user
        s.netPassword = password
        s.netShowHidden = o.optBoolean("hidden", s.netShowHidden)
        s.netRandomPassword = o.optBoolean("random", s.netRandomPassword)
        s.netAutoStart = o.optBoolean("auto", s.netAutoStart)
        return null
    }

    fun handle(ctx: Context, r: Request): Response = when (r.method to r.path) {
        "GET" to "/api/share" -> Response.json(state(ctx).toString())
        "POST" to "/api/share/start" -> when {
            SdMove.state.value.running -> Response.text(409, "Aspetta che finisca lo spostamento sulla scheda SD")
            // Android può vietare l'avvio con l'app chiusa, se ha il risparmio batteria
            runCatching { Net.start(ctx) }.isFailure -> Response.text(409, "Android non lascia avviare il servizio da qui: togli il risparmio batteria a MlServer, o avvialo dal telefono")
            else -> Response.text(200, "ok")
        }
        "POST" to "/api/share/stop" -> { Net.stop(ctx); Response.text(200, "ok") }
        "POST" to "/api/share/set" -> {
            val wanted = if (r.length in 2..2000) JSONObject(r.body()) else JSONObject()
            val problem = change(AppSettings.get(ctx), wanted)
            if (problem != null) Response.text(400, problem)
            else {
                // l'avvio automatico non cambia niente nel servizio già acceso
                if (Net.status.value.running && wanted.keys().asSequence().any { it != "auto" })
                    ctx.startService(Intent(ctx, NetService::class.java).setAction(NetService.ACTION_RESTART))
                Response.text(200, "ok")
            }
        }
        "POST" to "/api/share/sd" -> when {
            Net.status.value.running -> Response.text(409, "Arresta prima la condivisione")
            SdMove.sdCard() == null -> Response.text(404, "Scheda SD non trovata")
            !SdMove.source.isDirectory -> Response.text(404, "Non c'è un backup da spostare")
            else -> { SdMove.start(); Response.text(200, "ok") }
        }
        "POST" to "/api/share/transfers/clear" -> { Transfers.clearFinished(); Response.text(200, "ok") }
        else -> Response.text(404, "Non trovato")
    }
}
