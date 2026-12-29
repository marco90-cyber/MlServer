package com.marco90.mlserver.control

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.util.Calendar
import java.util.Locale

/** Comandi programmati: a un'ora, nei giorni scelti (1 lunedì … 7 domenica). */
class Plans(private val ctx: Context, private val execute: (Request) -> Response) {
    private val allowed = setOf("torch", "vibrate", "volume", "ringer", "dnd", "brightness", "timeout", "media", "message")
    private val done = HashMap<Long, String>()

    @Synchronized
    private fun all(): List<JSONObject> {
        val a = JSONArray(prefs(ctx).getString("plans", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
    }

    private fun save(list: List<JSONObject>) = prefs(ctx).edit().putString("plans", JSONArray(list).toString()).apply()

    fun handle(op: String, r: Request): Response = if (op != "list" && r.method != "POST") Response.text(404, "Non trovato") else when (op) {
        "list" -> Response.json(JSONArray(all()).toString())
        "add" -> add(r)
        "set" -> change(r) { it.put("on", r.query["on"] == "1"); it }
        "delete" -> change(r) { null }
        else -> Response.text(404, "Non trovato")
    }

    @Synchronized
    private fun add(r: Request): Response {
        val time = r.query["time"].orEmpty()
        val days = r.query["days"].orEmpty().filter { it in '1'..'7' }.toSet().sorted().joinToString("")
        val command = r.query["cmd"].orEmpty()
        if (!Regex("([01][0-9]|2[0-3]):[0-5][0-9]").matches(time) || days.isEmpty()) return Response.text(400, "Ora o giorni non validi")
        if (command.substringBefore('?') !in allowed) return Response.text(400, "Questo comando non si può programmare")
        val list = all()
        if (list.size >= 50) return Response.text(409, "Troppi comandi programmati")
        save(list + JSONObject().put("id", System.currentTimeMillis()).put("time", time).put("days", days)
            .put("cmd", command).put("name", r.query["name"].orEmpty().take(100).ifEmpty { "Comando" }).put("on", true))
        return Response.text(200, "ok")
    }

    @Synchronized
    private fun change(r: Request, edit: (JSONObject) -> JSONObject?): Response {
        val id = r.query["id"]?.toLongOrNull()
        val list = all()
        if (list.none { it.getLong("id") == id }) return Response.text(404, "Comando non trovato")
        save(list.mapNotNull { if (it.getLong("id") == id) edit(it) else it })
        return Response.text(200, "ok")
    }

    /** Da chiamare spesso: esegue i comandi dell'ultimo minuto, una volta sola ciascuno. */
    fun check() {
        val from = System.currentTimeMillis()
        // si guarda anche il minuto prima, se il telefono era in ritardo
        for (back in 1 downTo 0) {
            val now = Calendar.getInstance().apply { timeInMillis = from - back * 60000L }
            val time = String.format(Locale.ROOT, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
            val day = ((now.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1).toString()
            val stamp = "${now.get(Calendar.DAY_OF_YEAR)} $time"
            all().filter { it.getBoolean("on") && it.getString("time") == time && day in it.getString("days") }.forEach { plan ->
                val id = plan.getLong("id")
                // creato in questo stesso minuto, o già eseguito
                if (id > now.timeInMillis || done[id] == stamp) return@forEach
                done[id] = stamp
                Thread { run(plan) }.start()
            }
        }
    }

    private fun run(plan: JSONObject) {
        val command = plan.getString("cmd")
        val answer = runCatching {
            execute(Request("POST", "/api/cmd/" + command.substringBefore('?'), parse(command.substringAfter('?', "")), "".byteInputStream(), 0))
        }.getOrNull()
        serverEvents.add(ctx, "Programmato: ${plan.getString("name")}" + if (answer?.code == 200) "" else " (non riuscito)")
    }

    private fun parse(query: String) = query.split('&').filter { '=' in it }
        .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
}
