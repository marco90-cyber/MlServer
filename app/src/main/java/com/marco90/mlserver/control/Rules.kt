package com.marco90.mlserver.control

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

/** I parametri di un comando scritto come "torch?on=1". */
fun commandQuery(command: String): Map<String, String> = command.substringAfter('?', "").split('&').filter { '=' in it }
    .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }

/** Avvenimento da cui può partire una regola; con [unit] ha una soglia da scegliere. */
private class Event(val id: String, val name: String, val unit: String = "", val min: Int = 0, val max: Int = 0, val start: Int = 0)

private val EVENTS = listOf(
    Event("blackout", "Inizia un blackout"),
    Event("power_back", "Torna la corrente dopo un blackout"),
    Event("unplug", "Si scollega il caricatore"),
    Event("plug", "Si ricollega il caricatore"),
    Event("battery_low", "La batteria scende a", "%", 5, 95, 30),
    Event("hot", "La batteria si scalda oltre", "°C", 35, 60, 43),
    Event("wifi_lost", "Il Wi-Fi si scollega"),
    Event("wifi_back", "Il Wi-Fi torna"),
    Event("motion", "La sorveglianza vede movimento"),
    Event("noise", "La sorveglianza sente rumore"),
    Event("moved", "Il telefono si sposta di oltre 500 m")
)

/** Azioni: comando, nome e che cosa va aggiunto in fondo ("" niente, "percent" un livello, "text" un testo). */
private val ACTIONS = listOf(
    Triple("notify?text=", "Notifica", "text"),
    Triple("notify?strong=1&text=", "Notifica urgente", "text"),
    Triple("photo", "Scatta una foto", ""),
    Triple("ring", "Fai suonare 30 secondi", ""),
    Triple("guard?motion=1", "Sorveglia movimento: sì", ""),
    Triple("guard?motion=0", "Sorveglia movimento: no", ""),
    Triple("guard?noise=1", "Sorveglia rumore: sì", ""),
    Triple("guard?noise=0", "Sorveglia rumore: no", ""),
    Triple("torch?on=1", "Torcia accesa", ""),
    Triple("torch?on=0", "Torcia spenta", ""),
    Triple("message?speak=1&text=", "Parla ad alta voce", "text"),
    Triple("vibrate", "Vibra", ""),
    Triple("ringer?mode=normal", "Suoneria: suona", ""),
    Triple("ringer?mode=silent", "Suoneria: muto", ""),
    Triple("dnd?on=1", "Non disturbare: sì", ""),
    Triple("dnd?on=0", "Non disturbare: no", ""),
    Triple("media?k=play", "Musica: riproduci", ""),
    Triple("media?k=pause", "Musica: pausa", ""),
    Triple("volume?stream=music&percent=", "Volume musica", "percent"),
    Triple("brightness?value=", "Luminosità", "percent")
)

/** Automazioni "se succede questo, fai quello". Girano qui anche se nessuno è collegato. */
class Rules(private val ctx: Context, private val act: (String) -> Response) {
    private val worker = Executors.newSingleThreadExecutor()
    /** Regole con soglia già scattate: aspettano che il valore rientri. */
    private val tripped = HashSet<Long>()

    @Synchronized
    private fun all(): List<JSONObject> {
        val a = JSONArray(prefs(ctx).getString("rules", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
    }

    private fun save(list: List<JSONObject>) = prefs(ctx).edit().putString("rules", JSONArray(list).toString()).apply()

    fun handle(r: Request): Response = when (r.method to r.path) {
        "GET" to "/api/rules" -> Response.json(list())
        "POST" to "/api/rules/save" -> store(r)
        "POST" to "/api/rules/set" -> change(r) { it.put("on", r.query["on"] == "1") }
        "POST" to "/api/rules/delete" -> change(r) { null }
        "POST" to "/api/rules/run" -> {
            val rule = all().firstOrNull { it.getLong("id") == r.query["id"]?.toLongOrNull() }
            if (rule == null) Response.text(404, "Regola non trovata")
            else { launch(rule, true); Response.text(200, "Regola avviata") }
        }
        else -> Response.text(404, "Non trovato")
    }

    private fun list() = JSONObject().put("rules", JSONArray(all()))
        .put("events", JSONArray(EVENTS.map {
            JSONObject().put("id", it.id).put("name", it.name).put("unit", it.unit).put("min", it.min).put("max", it.max).put("start", it.start)
        }))
        .put("actions", JSONArray(ACTIONS.map { JSONObject().put("cmd", it.first).put("name", it.second).put("needs", it.third) }))
        .toString()

    /** Vale solo una delle azioni previste, con in fondo al massimo il valore richiesto. */
    private fun valid(command: String): Boolean = ACTIONS.any { (cmd, _, needs) ->
        when (needs) {
            "" -> command == cmd
            "percent" -> command.startsWith(cmd) && command.removePrefix(cmd).toIntOrNull() in 0..100
            else -> command.startsWith(cmd) && command.length < 1500 && '&' !in command.removePrefix(cmd)
        }
    }

    private fun store(r: Request): Response {
        if (r.length !in 1..20_000) return Response.text(400, "Regola non valida")
        val given = runCatching { JSONObject(r.body()) }.getOrNull() ?: return Response.text(400, "Regola non valida")
        val event = EVENTS.firstOrNull { it.id == given.optString("event") } ?: return Response.text(400, "Scegli quando deve partire")
        val actions = given.optJSONArray("actions")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
        if (actions.isEmpty()) return Response.text(400, "Aggiungi almeno un'azione")
        if (actions.size > 6) return Response.text(400, "Al massimo 6 azioni")
        if (actions.any { !valid(it.optString("cmd")) }) return Response.text(400, "Azione non prevista")
        val from = given.optString("from")
        val to = given.optString("to")
        val hour = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")
        if (from.isNotEmpty() || to.isNotEmpty()) {
            if (!hour.matches(from) || !hour.matches(to) || from == to) return Response.text(400, "Orario non valido")
        }
        val days = given.optString("days").filter { it in '1'..'7' }.toSet().sorted().joinToString("")
        if (days.isEmpty()) return Response.text(400, "Scegli almeno un giorno")
        val rule = JSONObject().put("event", event.id)
            .put("value", given.optInt("value", event.start).coerceIn(event.min, event.max))
            .put("name", given.optString("name").trim().take(60).ifEmpty { event.name })
            .put("from", from).put("to", to).put("days", days)
            .put("pause", given.optInt("pause", 5).coerceIn(1, 1440))
            .put("actions", JSONArray(actions.map {
                JSONObject().put("cmd", it.getString("cmd")).put("name", it.optString("name").take(100))
            }))
            .put("on", given.optBoolean("on", true))
        synchronized(this) {
            val list = all()
            val id = given.optLong("id")
            val old = list.firstOrNull { it.getLong("id") == id }
            if (id != 0L && old == null) return Response.text(404, "Regola non trovata")
            if (old == null) {
                if (list.size >= 50) return Response.text(409, "Troppe regole")
                save(list + rule.put("id", System.currentTimeMillis()))
            } else {
                rule.put("id", id).put("last", old.optLong("last"))
                tripped -= id
                save(list.map { if (it.getLong("id") == id) rule else it })
            }
        }
        return Response.text(200, "ok")
    }

    @Synchronized
    private fun change(r: Request, edit: (JSONObject) -> JSONObject?): Response {
        val id = r.query["id"]?.toLongOrNull()
        val list = all()
        if (list.none { it.getLong("id") == id }) return Response.text(404, "Regola non trovata")
        save(list.mapNotNull { if (it.getLong("id") == id) edit(it) else it })
        return Response.text(200, "ok")
    }

    /** È successo [event]: partono le regole accese che lo aspettano. */
    fun fire(event: String) = all().filter { it.getString("event") == event }.forEach { start(it) }

    /** Soglie di batteria: ogni regola scatta una volta e si riarma quando il valore rientra. */
    fun check(b: Battery) = all().forEach { rule ->
        val limit = rule.optInt("value")
        val (over, back) = when (rule.getString("event")) {
            "battery_low" -> (b.level <= limit && !b.charging) to (b.level > limit + 3 || b.charging)
            "hot" -> (b.temp >= limit) to (b.temp < limit - 2)
            else -> return@forEach
        }
        val id = rule.getLong("id")
        val begin = synchronized(this) {
            if (back) tripped -= id
            over && rule.getBoolean("on") && tripped.add(id)
        }
        if (begin) start(rule)
    }

    private fun start(rule: JSONObject) {
        val now = System.currentTimeMillis()
        if (!rule.getBoolean("on") || !inTime(rule)) return
        val since = now - rule.optLong("last")
        // since negativo: l'orologio del telefono è stato spostato indietro
        if (since in 0 until rule.getInt("pause") * 60_000L) return
        synchronized(this) {
            save(all().map { if (it.getLong("id") == rule.getLong("id")) it.put("last", now) else it })
        }
        launch(rule, false)
    }

    /** Giorno e fascia oraria; una fascia come 22:00-07:00 appartiene al giorno in cui inizia. */
    private fun inTime(rule: JSONObject): Boolean {
        val c = Calendar.getInstance()
        val now = String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
        val from = rule.optString("from")
        val to = rule.optString("to")
        if (from.isNotEmpty()) {
            if (from < to && now !in from..to) return false
            if (from > to && now < from && now > to) return false
            if (from > to && now <= to) c.add(Calendar.DAY_OF_YEAR, -1)
        }
        val day = ((c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1).toString()
        return day in rule.getString("days")
    }

    private fun launch(rule: JSONObject, test: Boolean) {
        runCatching {
            worker.execute {
                val name = rule.getString("name")
                val actions = rule.getJSONArray("actions")
                val failed = (0 until actions.length()).map { actions.getJSONObject(it) }.mapNotNull { a ->
                    val cmd = a.getString("cmd")
                    val answer = runCatching {
                        when (cmd.substringBefore('?')) {
                            "notify" -> {
                                val q = commandQuery(cmd)
                                Alerts.add(ctx, q["text"].orEmpty().trim().ifEmpty { name }, urgent = q["strong"] == "1")
                                Response.text(200, "ok")
                            }
                            else -> act(cmd)
                        }
                    }.getOrNull()
                    if (answer?.code == 200) null else a.optString("name").ifEmpty { cmd.substringBefore('?') }
                }
                serverEvents.add(ctx, (if (test) "Prova automazione: " else "Automazione: ") + name +
                    if (failed.isEmpty()) "" else " (non riuscito: ${failed.joinToString(", ")})")
            }
        }
    }

    fun stop() {
        worker.shutdown()
    }
}
