package com.marco90.mlserver.control

import android.content.Context
import org.json.JSONArray

/** Chi si è collegato, quando e cosa ha fatto (ultime 200 voci, solo sul telefono). */
object AccessLog {
    private val log = Journal("log", 200)
    private val seen = HashMap<String, Long>()

    fun all(ctx: Context): JSONArray = log.all(ctx)

    fun add(ctx: Context, ip: String, text: String) = log.add(ctx, text, ip)

    @Synchronized
    fun request(ctx: Context, ip: String, method: String, path: String, query: Map<String, String>, ok: Boolean) {
        if (!ok) return add(ctx, ip, "Chiave errata")
        val now = System.currentTimeMillis()
        if (now - (seen[ip] ?: 0) > 10 * 60000) add(ctx, ip, "Collegato")
        seen[ip] = now
        val name = query["path"].orEmpty()
        val text = when (method + " " + path) {
            "POST /api/ring" -> "Ha fatto suonare il telefono"
            "POST /api/cmd/torch" -> if (query["on"] == "1") "Torcia accesa" else "Torcia spenta"
            "POST /api/cmd/vibrate" -> "Vibrazione"
            "POST /api/cmd/volume" -> "Volume cambiato"
            "POST /api/cmd/message" -> "Messaggio: " + query["text"].orEmpty().take(80)
            "POST /api/cmd/media" -> "Musica: tasto premuto"
            "POST /api/cmd/ringer" -> "Suoneria cambiata"
            "POST /api/cmd/dnd" -> if (query["on"] == "1") "Non disturbare acceso" else "Non disturbare spento"
            "POST /api/cmd/brightness", "POST /api/cmd/timeout" -> "Impostazioni dello schermo cambiate"
            "GET /api/cmd/clipboard" -> "Ha letto gli appunti"
            "POST /api/cmd/clipboard" -> "Testo mandato negli appunti"
            "POST /api/cmd/open" -> "Link aperto: " + query["url"].orEmpty().take(80)
            "POST /api/cmd/plans/add" -> "Comando programmato: " + query["name"].orEmpty().take(80)
            "POST /api/cmd/plans/delete" -> "Comando programmato eliminato"
            "POST /api/cmd/update" -> "Aggiornamento dell'app"
            "POST /api/server/restart" -> "Riavvio del servizio"
            "POST /api/server/alert" -> "Avvisi automatici cambiati"
            "GET /api/server/report" -> "Ha letto il rapporto"
            "POST /api/screen/tap", "POST /api/screen/swipe" -> return
            "POST /api/screen/fast" -> if (query["on"] == "0") "Schermo fluido spento" else "Ha chiesto lo schermo fluido"
            "POST /api/screen/copy" -> "Ha copiato un testo dal telefono"
            "POST /api/screen/paste" -> "Ha incollato un testo sul telefono"
            "POST /api/screen/wake" -> "Ha acceso lo schermo"
            "GET /api/files/search" -> "Ha cercato «${query["q"].orEmpty().take(60)}» nei file"
            "GET /api/apps" -> "Ha visto le app"
            "POST /api/apps/open" -> "Aperta l'app " + query["package"].orEmpty()
            "POST /api/apps/uninstall" -> "Disinstallazione di " + query["package"].orEmpty()
            "POST /api/apps/install" -> "Installazione di un'app"
            "POST /api/share/start" -> "Condivisione avviata"
            "POST /api/share/stop" -> "Condivisione arrestata"
            "POST /api/share/set" -> "Condivisione cambiata"
            "POST /api/share/sd" -> "Backup spostato sulla scheda SD"
            "POST /api/guard/set" -> "Sorveglianza cambiata"
            "POST /api/rules/save" -> "Automazione salvata"
            "POST /api/rules/set" -> if (query["on"] == "1") "Automazione accesa" else "Automazione spenta"
            "POST /api/rules/delete" -> "Automazione eliminata"
            "POST /api/rules/run" -> "Automazione provata"
            "POST /api/alerts/clear" -> "Avvisi cancellati"
            "GET /api/mic" -> "Ascolto del microfono"
            "GET /api/camera/list" -> "Ha aperto la fotocamera"
            "GET /api/files/download" -> "Scaricato /$name"
            "PUT /api/files" -> "Caricato /$name"
            "POST /foto/put", "PUT /foto/put" -> "Caricato un file dalla pagina Foto"
            "POST /foto/delete" -> "Eliminato un file dalla pagina Foto"
            "POST /foto/move" -> "Spostato un file dalla pagina Foto"
            "POST /foto/mkdir" -> "Nuova cartella dalla pagina Foto"
            "DELETE /api/files" -> "Eliminato /$name"
            "POST /api/files/move" -> "Spostato /$name"
            "POST /api/files/mkdir" -> "Nuova cartella /$name"
            else -> return
        }
        add(ctx, ip, text)
    }
}
