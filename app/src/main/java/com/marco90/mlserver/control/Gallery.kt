package com.marco90.mlserver.control

import android.content.Context
import android.util.Base64
import com.marco90.mlserver.foto.data.AppSettings
import com.marco90.mlserver.foto.data.ROOT
import com.marco90.mlserver.foto.net.HttpServer
import com.marco90.mlserver.foto.net.Indexer
import fi.iki.elonen.NanoHTTPD
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.security.SecureRandom

/**
 * La pagina Foto e file dentro il pannello di controllo, sotto /foto: chi ha la chiave entra senza
 * un secondo accesso. Le richieste passano a un HttpServer che ascolta solo sul telefono stesso.
 */
class Gallery(private val ctx: Context) {
    private val password = ByteArray(24).also { SecureRandom().nextBytes(it) }.let { Base64.encodeToString(it, Base64.NO_WRAP) }
    private var server: HttpServer? = null
    private var options = false to false

    @Synchronized
    private fun port(): Int {
        val s = AppSettings.get(ctx)
        val wanted = s.netReadOnly to s.netShowHidden
        if (server == null || wanted != options) {
            server?.stop()
            server = null
            val page = ctx.assets.open("web.html").bufferedReader().use { it.readText() }
            server = HttpServer(0, ROOT, "pannello", password, wanted.second, wanted.first, page, "127.0.0.1")
                .also { it.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false) }
            options = wanted
        }
        Indexer.start(ctx)
        return server!!.listeningPort
    }

    @Synchronized
    fun stop() {
        server?.stop()
        server = null
    }

    /** Inoltra la richiesta e scrive la risposta su [out] così come arriva. */
    fun pipe(method: String, target: String, headers: Map<String, String>, body: InputStream, out: OutputStream) {
        Socket("127.0.0.1", port()).use { inner ->
            inner.soTimeout = 60000
            val length = headers["content-length"]?.toLongOrNull() ?: 0L
            val auth = Base64.encodeToString("pannello:$password".toByteArray(), Base64.NO_WRAP)
            val head = StringBuilder("$method ${target.removePrefix("/foto").ifEmpty { "/" }} HTTP/1.1\r\n")
            head.append("Host: 127.0.0.1\r\nAuthorization: Basic $auth\r\nConnection: close\r\n")
            for (name in listOf("content-type", "content-length", "range", "x-ml-request")) {
                headers[name]?.let { head.append("$name: $it\r\n") }
            }
            val to = inner.getOutputStream().buffered()
            to.write(head.append("\r\n").toString().toByteArray())
            val buf = ByteArray(64 * 1024)
            var left = length
            while (left > 0) {
                val n = body.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) return
                to.write(buf, 0, n)
                left -= n
            }
            to.flush()
            inner.getInputStream().copyTo(out, 64 * 1024)
            out.flush()
        }
    }
}
