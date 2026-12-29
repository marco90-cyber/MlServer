package com.marco90.mlserver.control

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

/** Durata leggibile: "45 s", "12 min", "2 h 5 min". */
fun spanText(ms: Long): String {
    val min = ms / 60000
    return if (ms < 60000) "${(ms / 1000).coerceAtLeast(0)} s" else if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"
}

/**
 * Corrente di casa. Se sparisce solo la carica può essere il cavo; se con la carica sparisce anche
 * il Wi-Fi il router è spento, quindi è un blackout. Tutto gira sul thread principale.
 */
class Power(private val ctx: Context, private val fire: (String) -> Unit) {
    companion object {
        /** Tempo dato al Wi-Fi per cadere prima di decidere. */
        private const val DECIDE = 20_000L
        /** Per quanto, dopo il distacco, la caduta del Wi-Fi vale ancora come blackout (router con batteria). */
        private const val WATCH = 10 * 60_000L

        fun state(ctx: Context): String {
            val p = prefs(ctx)
            val b = battery(ctx)
            return JSONObject().put("plugged", b.charging).put("level", b.level)
                .put("since", p.getLong("power_since", 0)).put("kind", p.getString("power_kind", ""))
                .put("outages", JSONArray(p.getString("outages", "[]"))).toString()
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val connectivity = ctx.getSystemService(ConnectivityManager::class.java)
    private val wifi = HashSet<Network>()
    private var wifiLostAt = 0L
    private var wifiGone = false

    private var since
        get() = prefs(ctx).getLong("power_since", 0)
        set(value) = prefs(ctx).edit().putLong("power_since", value).apply()
    /** "" ancora da decidere, "cable" o "blackout". */
    private var kind
        get() = prefs(ctx).getString("power_kind", "").orEmpty()
        set(value) = prefs(ctx).edit().putString("power_kind", value).apply()
    private var hadWifi
        get() = prefs(ctx).getBoolean("power_wifi", false)
        set(value) = prefs(ctx).edit().putBoolean("power_wifi", value).apply()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_POWER_DISCONNECTED) unplugged()
            else {
                // un contatto di un attimo non conta
                main.removeCallbacks(plugged)
                main.postDelayed(plugged, 5000)
            }
        }
    }

    private val network = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            wifi += network
            main.removeCallbacks(gone)
            if (wifiGone) { wifiGone = false; fire("wifi_back") }
        }

        override fun onLost(network: Network) {
            wifi -= network
            if (wifi.isNotEmpty()) return
            wifiLostAt = System.currentTimeMillis()
            main.removeCallbacks(gone)
            main.postDelayed(gone, 15_000)
        }
    }

    private val decide = Runnable { judge() }
    private val plugged = Runnable { restored() }
    private val gone = Runnable {
        wifiGone = true
        fire("wifi_lost")
        // il router può resistere qualche minuto se ha una batteria sua
        if (kind == "cable" && hadWifi && !battery(ctx).charging && System.currentTimeMillis() - since < WATCH) blackout()
    }

    fun start() {
        val b = battery(ctx)
        // il server è stato fermo mentre la corrente cambiava
        if (since != 0L) {
            if (b.charging) main.postDelayed(plugged, 5000) else if (kind.isEmpty()) main.postDelayed(decide, DECIDE)
        }
        runCatching {
            ctx.registerReceiver(receiver, IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            })
        }
        // la richiesta esclude le VPN, quindi Tailscale non copre la caduta del Wi-Fi
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        runCatching { connectivity.registerNetworkCallback(request, network, main) }
    }

    fun stop() {
        listOf(decide, plugged, gone).forEach { main.removeCallbacks(it) }
        runCatching { ctx.unregisterReceiver(receiver) }
        runCatching { connectivity.unregisterNetworkCallback(network) }
    }

    private fun unplugged() {
        main.removeCallbacks(plugged)
        if (since != 0L) return
        val now = System.currentTimeMillis()
        since = now
        kind = ""
        prefs(ctx).edit().putInt("power_level", battery(ctx).level).apply()
        hadWifi = wifi.isNotEmpty() || now - wifiLostAt < 60_000
        main.removeCallbacks(decide)
        main.postDelayed(decide, DECIDE)
    }

    private fun judge() {
        if (since == 0L || kind.isNotEmpty()) return
        if (battery(ctx).charging) return restored()
        if (hadWifi && wifi.isEmpty()) return blackout()
        kind = "cable"
        if (alertOn(ctx, "power")) Alerts.add(ctx, "Caricatore scollegato, batteria ${battery(ctx).level}%")
        fire("unplug")
        // Wi-Fi caduto proprio adesso: il controllo dei 15 secondi arriva dopo e decide lui
    }

    private fun blackout() {
        kind = "blackout"
        serverEvents.add(ctx, "Blackout: spariti corrente e Wi-Fi")
        if (alertOn(ctx, "power")) {
            Alerts.add(ctx, "Blackout: mancano corrente e Wi-Fi. Batteria ${battery(ctx).level}%", urgent = true)
        }
        fire("blackout")
    }

    private fun restored() {
        val from = since
        val b = battery(ctx)
        if (from == 0L || !b.charging) return
        main.removeCallbacks(decide)
        val was = kind
        val now = System.currentTimeMillis()
        since = 0
        kind = ""
        val span = spanText(now - from)
        when (was) {
            "blackout" -> {
                val old = JSONArray(prefs(ctx).getString("outages", "[]"))
                val list = (0 until old.length()).map { old.getJSONObject(it) }.takeLast(49) + JSONObject()
                    .put("start", from).put("end", now).put("before", prefs(ctx).getInt("power_level", 0)).put("after", b.level)
                prefs(ctx).edit().putString("outages", JSONArray(list).toString()).apply()
                serverEvents.add(ctx, "Corrente tornata dopo $span")
                if (alertOn(ctx, "power")) Alerts.add(ctx, "Corrente tornata dopo $span, batteria ${b.level}%")
                fire("power_back")
            }
            "cable" -> {
                if (alertOn(ctx, "power")) Alerts.add(ctx, "Caricatore ricollegato dopo $span, batteria ${b.level}%")
                fire("plug")
            }
        }
    }
}
