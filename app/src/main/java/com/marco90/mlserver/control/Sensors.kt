package com.marco90.mlserver.control

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** Tutti i sensori del telefono, accesi solo mentre qualcuno li guarda. */
class Sensors(ctx: Context) {
    private class Reading(val values: FloatArray, val at: Long)

    private val manager = ctx.getSystemService(SensorManager::class.java)
    private val thread = HandlerThread("sensors").apply { start() }
    private val handler = Handler(thread.looper)
    // uno per tipo: molti telefoni elencano due volte lo stesso sensore
    private val all = manager.getSensorList(Sensor.TYPE_ALL).distinctBy { it.type }
    private val readings = ConcurrentHashMap<Int, Reading>()
    private val active = HashSet<Int>()
    private var askedAll = 0L
    private var askedLight = 0L

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            readings[event.sensor.type] = Reading(event.values.copyOf(), System.currentTimeMillis())
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    /** Spegne quelli che nessuno chiede più da 15 secondi. */
    private val idle = object : Runnable {
        override fun run() {
            synchronized(this@Sensors) {
                val limit = SystemClock.elapsedRealtime() - 15000
                val light = askedLight > limit
                if (askedAll < limit) all.filter { it.type in active && !(light && it.type == Sensor.TYPE_LIGHT) }.forEach {
                    manager.unregisterListener(listener, it)
                    active -= it.type
                    readings -= it.type
                }
                if (active.isNotEmpty()) handler.postDelayed(this, 5000)
            }
        }
    }

    private fun turnOn(sensors: List<Sensor>) {
        val start = active.isEmpty()
        sensors.filter { it.type !in active && it.reportingMode != Sensor.REPORTING_MODE_ONE_SHOT }.forEach {
            if (runCatching { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI, handler) }.getOrDefault(false)) active += it.type
        }
        if (start && active.isNotEmpty()) {
            handler.removeCallbacks(idle)
            handler.postDelayed(idle, 5000)
        }
    }

    /** Luce nella stanza in lux, o null se il sensore manca o non ha ancora risposto. */
    fun light(): Float? {
        synchronized(this) {
            askedLight = SystemClock.elapsedRealtime()
            turnOn(all.filter { it.type == Sensor.TYPE_LIGHT })
            if (Sensor.TYPE_LIGHT !in active) return null
        }
        for (i in 1..10) {
            readings[Sensor.TYPE_LIGHT]?.let { return it.values.firstOrNull() }
            Thread.sleep(50)
        }
        return null
    }

    fun handle(r: Request): Response {
        if (r.method != "GET" || r.path != "/api/sensors") return Response.text(404, "Non trovato")
        val on = synchronized(this) {
            askedAll = SystemClock.elapsedRealtime()
            turnOn(all)
            active.toSet()
        }
        val list = all.map { s ->
            val reading = readings[s.type]
            JSONObject().put("type", s.type).put("name", s.name).put("vendor", s.vendor)
                .put("max", s.maximumRange.takeIf { it.isFinite() }?.toDouble() ?: 0.0)
                .put("state", when {
                    s.reportingMode == Sensor.REPORTING_MODE_ONE_SHOT -> "once"
                    s.type !in on -> "denied"
                    reading == null -> "waiting"
                    else -> "ok"
                })
                .put("values", JSONArray(reading?.values.orEmpty().map { if (it.isFinite()) it.toDouble() else 0.0 }))
                .put("time", reading?.at ?: 0)
        }
        return Response.json(JSONObject().put("sensors", JSONArray(list)).toString())
    }

    private fun FloatArray?.orEmpty() = this ?: FloatArray(0)

    fun release() {
        manager.unregisterListener(listener)
        handler.removeCallbacksAndMessages(null)
        thread.quitSafely()
    }
}
