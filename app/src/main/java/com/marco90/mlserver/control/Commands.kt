package com.marco90.mlserver.control

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

private const val NO_POLICY = "Sul telefono serve il permesso \"Non disturbare\" per MlServer"
private const val NO_WRITE = "Sul telefono serve il permesso \"Modifica impostazioni di sistema\" per MlServer"
private val RINGER = listOf(
    "normal" to AudioManager.RINGER_MODE_NORMAL, "vibrate" to AudioManager.RINGER_MODE_VIBRATE, "silent" to AudioManager.RINGER_MODE_SILENT
)

/** Comandi da remoto: torcia, suoni, musica, schermo, messaggi, appunti, link e comandi programmati. */
class Commands(private val ctx: Context, private val sensors: Sensors) {
    val plans = Plans(ctx, ::handle)
    private val notifications = ctx.getSystemService(NotificationManager::class.java)
    private val cameras = ctx.getSystemService(CameraManager::class.java)
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var voice: TextToSpeech? = null
    private var messages = 100
    @Volatile private var torch = false

    private val streams = listOf(
        Triple("ring", "Suoneria", AudioManager.STREAM_RING),
        Triple("music", "Musica e video", AudioManager.STREAM_MUSIC),
        Triple("alarm", "Sveglia", AudioManager.STREAM_ALARM)
    )

    private val watcher = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == flash()) torch = enabled
        }
    }

    init {
        cameras.registerTorchCallback(watcher, main)
    }

    private fun flash(): String? = cameras.cameraIdList.firstOrNull {
        cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }

    fun handle(r: Request): Response {
        val op = r.method to r.path.removePrefix("/api/cmd/")
        if (op.second.startsWith("plans")) return plans.handle(op.second.substringAfter('/', "list"), r)
        return when (op) {
            "GET" to "state" -> Response.json(state())
            "GET" to "update" -> Response.json(RemoteUpdate.status(ctx))
            "POST" to "update" -> RemoteUpdate.start(ctx)?.let { Response.text(409, it) } ?: Response.text(200, "ok")
            "POST" to "torch" -> {
                val id = flash() ?: return Response.text(404, "Nessun flash")
                cameras.setTorchMode(id, r.query["on"] == "1")
                Response.text(200, "ok")
            }
            "POST" to "vibrate" -> {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Vibrator::class.java).vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600, 300, 600), -1),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                )
                Response.text(200, "ok")
            }
            "POST" to "volume" -> {
                val stream = streams.firstOrNull { it.first == r.query["stream"] } ?: return Response.text(404, "Volume sconosciuto")
                val value = r.query["value"]?.toIntOrNull() ?: return Response.text(400, "Valore mancante")
                val done = runCatching {
                    audio.setStreamVolume(stream.third, value.coerceIn(0, audio.getStreamMaxVolume(stream.third)), 0)
                }
                if (done.isSuccess) Response.text(200, "ok")
                else Response.text(409, "Il telefono non lo permette (Non disturbare attivo?)")
            }
            "POST" to "message" -> {
                val text = r.query["text"].orEmpty().trim().take(500)
                if (text.isEmpty()) return Response.text(400, "Messaggio vuoto")
                show(text)
                if (r.query["speak"] == "1") main.post { speak(text) }
                if (r.query["full"] == "1") {
                    val page = Intent(ctx, MessageActivity::class.java).putExtra("text", text)
                    val shown = Apps.show(ctx, page, "ok")
                    if (shown.code != 200) return shown
                }
                return Response.text(200, "ok")
            }
            "POST" to "media" -> {
                val key = when (r.query["k"]) {
                    "toggle" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                    "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
                    "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
                    "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                    "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                    else -> return Response.text(404, "Tasto sconosciuto")
                }
                audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
                audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
                Response.text(200, "ok")
            }
            "POST" to "ringer" -> {
                val mode = RINGER.firstOrNull { it.first == r.query["mode"] } ?: return Response.text(404, "Modalità sconosciuta")
                // entrare e uscire da "muto" richiede lo stesso permesso di Non disturbare
                if (runCatching { audio.ringerMode = mode.second }.isSuccess) Response.text(200, "ok") else Response.text(409, NO_POLICY)
            }
            "POST" to "dnd" -> {
                if (!notifications.isNotificationPolicyAccessGranted) return Response.text(409, NO_POLICY)
                notifications.setInterruptionFilter(
                    if (r.query["on"] == "1") NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
                )
                Response.text(200, "ok")
            }
            "POST" to "brightness" -> {
                if (!Settings.System.canWrite(ctx)) return Response.text(409, NO_WRITE)
                r.query["auto"]?.let { system(Settings.System.SCREEN_BRIGHTNESS_MODE, if (it == "1") 1 else 0) }
                r.query["value"]?.toIntOrNull()?.let {
                    system(Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
                    system(Settings.System.SCREEN_BRIGHTNESS, (it.coerceIn(0, 100) * 254 / 100) + 1)
                }
                Response.text(200, "ok")
            }
            "POST" to "timeout" -> {
                if (!Settings.System.canWrite(ctx)) return Response.text(409, NO_WRITE)
                val seconds = r.query["s"]?.toIntOrNull() ?: return Response.text(400, "Valore mancante")
                system(Settings.System.SCREEN_OFF_TIMEOUT, seconds.coerceIn(15, 1800) * 1000)
                Response.text(200, "ok")
            }
            "GET" to "clipboard" -> ClipReader.read(ctx)
            "POST" to "clipboard" -> {
                val text = if (r.length in 1..200_000) body(r) else r.query["text"].orEmpty()
                if (text.isEmpty()) return Response.text(400, "Testo vuoto")
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("MlServer", text))
                Response.text(200, "Copiato negli appunti del telefono")
            }
            "POST" to "open" -> {
                val given = r.query["url"].orEmpty().trim()
                val url = Uri.parse(if ("://" in given) given else "https://$given")
                if (url.scheme?.lowercase() !in setOf("http", "https") || url.host.isNullOrEmpty()) return Response.text(400, "Link non valido")
                runCatching { Apps.show(ctx, Intent(Intent.ACTION_VIEW, url), "Link aperto sul telefono") }
                    .getOrElse { Response.text(409, "Nessuna app può aprire questo link") }
            }
            "POST" to "grant" -> {
                val page = when (r.query["what"]) {
                    "policy" -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    "write" -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName))
                    else -> return Response.text(404, "Permesso sconosciuto")
                }
                Apps.show(ctx, page, "Pagina aperta sul telefono: attiva MlServer da lì o dalla categoria Schermo")
            }
            else -> Response.text(404, "Non trovato")
        }
    }

    /** Testo lungo, mandato nel corpo della richiesta. */
    private fun body(r: Request): String {
        val bytes = ByteArray(r.length.toInt())
        var read = 0
        while (read < bytes.size) {
            val n = r.input.read(bytes, read, bytes.size - read)
            if (n < 0) break
            read += n
        }
        return String(bytes, 0, read)
    }

    private fun system(name: String, value: Int) = Settings.System.putInt(ctx.contentResolver, name, value)
    private fun system(name: String) = Settings.System.getInt(ctx.contentResolver, name, 0)

    private fun state(): String {
        val volumes = streams.map { (id, name, stream) ->
            JSONObject().put("id", id).put("name", name)
                .put("value", audio.getStreamVolume(stream)).put("max", audio.getStreamMaxVolume(stream))
        }
        val filter = notifications.currentInterruptionFilter
        return JSONObject().put("torch", torch).put("volumes", JSONArray(volumes))
            .put("music", audio.isMusicActive)
            .put("ringer", RINGER.firstOrNull { it.second == audio.ringerMode }?.first ?: "normal")
            .put("dnd", filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
            .put("policy", notifications.isNotificationPolicyAccessGranted)
            .put("brightness", ((system(Settings.System.SCREEN_BRIGHTNESS) - 1) * 100 / 254f).roundToInt().coerceIn(0, 100))
            .put("autoBrightness", system(Settings.System.SCREEN_BRIGHTNESS_MODE) == 1)
            .put("timeout", system(Settings.System.SCREEN_OFF_TIMEOUT) / 1000)
            .put("write", Settings.System.canWrite(ctx))
            .putOpt("light", sensors.light()?.takeIf { it.isFinite() }?.toDouble())
            .toString()
    }

    private fun show(text: String) {
        ctx.getSystemService(NotificationManager::class.java)
            .notify(messages++, notification(ctx, "Messaggi", "Messaggio da remoto", text, high = true))
    }

    private fun speak(text: String) {
        voice?.shutdown()
        voice = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                voice?.language = Locale.ITALY
                voice?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "messaggio")
            }
        }
    }

    fun release() {
        cameras.unregisterTorchCallback(watcher)
        voice?.shutdown()
        voice = null
    }
}
