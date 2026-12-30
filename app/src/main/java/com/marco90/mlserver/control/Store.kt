package com.marco90.mlserver.control

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

const val PORT = 8765

fun prefs(ctx: Context) = ctx.getSharedPreferences("mlcontrol", Context.MODE_PRIVATE)

/** Chiave di accesso: creata una volta, senza caratteri che si confondono. */
fun accessKey(ctx: Context): String {
    prefs(ctx).getString("key", null)?.let { return it }
    return newKey(ctx)
}

fun newKey(ctx: Context): String {
    val chars = "abcdefghjkmnpqrstuvwxyz23456789"
    val random = SecureRandom()
    val key = (1..8).map { chars[random.nextInt(chars.length)] }.joinToString("")
    prefs(ctx).edit().putString("key", key).apply()
    return key
}

/** Avvisi per chi controlla: restano qui finché non vengono consegnati, anche se era scollegato. */
object Alerts {
    private const val MAX = 200
    private val lock = ReentrantLock()
    private val added = lock.newCondition()

    private fun list(ctx: Context): List<JSONObject> {
        val a = JSONArray(prefs(ctx).getString("alerts", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
    }

    /** Gli ultimi, dal più vecchio al più nuovo. */
    fun recent(ctx: Context, count: Int): JSONArray = lock.withLock { JSONArray(list(ctx).takeLast(count)) }

    /** [photo] è una foto della sorveglianza; quelli urgenti suonano anche col telefono in silenzioso. */
    fun add(ctx: Context, text: String, urgent: Boolean = false, photo: Long? = null) = lock.withLock {
        val old = list(ctx)
        val now = System.currentTimeMillis()
        // gli id crescono sempre: chi legge chiede "tutto quello dopo l'ultimo che ho visto"
        val id = maxOf(now, (old.lastOrNull()?.getLong("id") ?: 0) + 1)
        val new = JSONObject().put("id", id).put("time", now).put("text", text).put("urgent", urgent).putOpt("photo", photo)
        prefs(ctx).edit().putString("alerts", JSONArray(old.takeLast(MAX - 1) + new).toString()).apply()
        added.signalAll()
    }

    /** Avvisi dopo [after]; se non ce ne sono aspetta fino a [wait] secondi che ne arrivi uno. */
    private fun after(ctx: Context, after: Long, wait: Long): JSONArray = lock.withLock {
        var left = TimeUnit.SECONDS.toNanos(wait)
        fun new() = list(ctx).filter { it.getLong("id") > after }
        var found = new()
        while (found.isEmpty() && left > 0) {
            left = added.awaitNanos(left)
            found = new()
        }
        JSONArray(found)
    }

    fun handle(ctx: Context, r: Request): Response = when (r.method to r.path) {
        "GET" to "/api/alerts" -> {
            val from = r.query["after"]?.toLongOrNull() ?: 0
            val wait = (r.query["wait"]?.toLongOrNull() ?: 0).coerceIn(0, 120)
            Response.json(JSONObject().put("alerts", after(ctx, from, wait)).withPlaces().toString())
        }
        "POST" to "/api/alerts/test" -> {
            val urgent = r.query["urgent"] == "1"
            add(ctx, if (urgent) "Prova di avviso urgente" else "Prova di avviso", urgent)
            Response.text(200, "ok")
        }
        "POST" to "/api/alerts/clear" -> {
            lock.withLock { prefs(ctx).edit().remove("alerts").apply() }
            Response.text(200, "ok")
        }
        else -> Response.text(404, "Non trovato")
    }
}
