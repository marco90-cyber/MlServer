package com.marco90.mlserver.share

import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Indirizzo di casa (rete locale, o Tailscale se ammesso): da Internet non si entra. */
fun isLocalPeer(a: InetAddress, tailscale: Boolean): Boolean {
    if (a.isLoopbackAddress || a.isSiteLocalAddress || a.isLinkLocalAddress) return true
    val b = a.address
    if (a is Inet4Address) return tailscale && b[0].toInt() == 100 && (b[1].toInt() and 0xC0) == 64
    return (b[0].toInt() and 0xFE) == 0xFC
}

class HttpRequest(
    val method: String,
    /** La riga richiesta così com'è arrivata. */
    val target: String,
    val headers: Map<String, String>,
    val body: InputStream,
    val client: InetAddress,
) {
    val path: String get() = decodePath(target.substringBefore('?'))
    val query: Map<String, String>
        get() = target.substringAfter('?', "").split('&').filter { '=' in it }
            .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
}

/** Nei percorsi il "+" resta un "+" (a differenza dei parametri). */
fun decodePath(raw: String): String = runCatching { URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }.getOrDefault(raw)

class HttpReply(
    val code: Int,
    val headers: Map<String, String> = emptyMap(),
    val length: Long = 0,
    val write: (OutputStream) -> Unit = {},
) {
    companion object {
        fun bytes(code: Int, type: String, body: ByteArray, headers: Map<String, String> = emptyMap()) =
            HttpReply(code, headers + ("Content-Type" to type), body.size.toLong()) { it.write(body) }

        fun xml(code: Int, body: String, headers: Map<String, String> = emptyMap()) =
            bytes(code, "text/xml; charset=\"utf-8\"", body.toByteArray(), headers)
    }
}

/** Corpo di una richiesta: esattamente [left] byte, oppure a pezzi (chunked). */
private class BodyStream(
    private val src: InputStream,
    private var left: Long,
    private val chunked: Boolean,
    private var beforeFirstRead: (() -> Unit)?,
) : InputStream() {
    var finished = !chunked && left <= 0
        private set
    var started = false
        private set
    private var first = true

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (finished) return -1
        started = true
        beforeFirstRead?.invoke()
        beforeFirstRead = null
        if (chunked && left <= 0) {
            if (!first) readLine(src)
            first = false
            left = readLine(src).substringBefore(';').trim().toLongOrNull(16) ?: throw java.io.IOException("Blocco non valido")
            if (left == 0L) {
                while (readLine(src).isNotEmpty()) { }
                finished = true
                return -1
            }
        }
        val n = src.read(b, off, minOf(len.toLong(), left).toInt())
        if (n < 0) throw java.io.IOException("Invio interrotto")
        left -= n
        if (!chunked && left == 0L) finished = true
        return n
    }
}

private fun readLine(input: InputStream): String {
    val out = java.io.ByteArrayOutputStream()
    while (out.size() < 8192) {
        val c = input.read()
        if (c < 0 || c == '\n'.code) break
        if (c != '\r'.code) out.write(c)
    }
    return out.toString("UTF-8")
}

/** Server HTTP minimo, con connessioni riutilizzate. */
class MiniHttp(
    private val port: Int,
    private val allow: (InetAddress) -> Boolean,
    private val handler: (HttpRequest) -> HttpReply,
) {
    private var socket: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool()
    private val open: MutableSet<Socket> = ConcurrentHashMap.newKeySet()

    val localPort: Int get() = socket?.localPort ?: port

    fun start() {
        val s = ServerSocket()
        s.reuseAddress = true
        s.bind(InetSocketAddress(port))
        socket = s
        Thread {
            while (!s.isClosed) {
                val client = runCatching { s.accept() }.getOrNull() ?: continue
                if (!allow(client.inetAddress) || open.size >= 40) {
                    runCatching { client.close() }
                    continue
                }
                open.add(client)
                runCatching { pool.execute { serve(client) } }.onFailure { client.close() }
            }
        }.start()
    }

    fun stop() {
        runCatching { socket?.close() }
        open.forEach { runCatching { it.close() } }
        pool.shutdownNow()
    }

    private fun serve(c: Socket) {
        runCatching {
            c.soTimeout = 30000
            val input = c.getInputStream().buffered()
            val out = c.getOutputStream().buffered()
            while (true) {
                val first = readLine(input).split(" ")
                if (first.size < 3) break
                val headers = HashMap<String, String>()
                for (i in 1..80) {
                    val line = readLine(input)
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) headers[line.substring(0, colon).lowercase()] = line.substring(colon + 1).trim()
                }
                val chunked = headers["transfer-encoding"]?.contains("chunked", true) == true
                val expects = headers["expect"]?.contains("100-continue", true) == true
                val body = BodyStream(input, headers["content-length"]?.toLongOrNull() ?: 0L, chunked,
                    if (expects) ({ out.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray()); out.flush() }) else null)
                val request = HttpRequest(first[0], first[1], headers, body, c.inetAddress)
                val reply = runCatching { handler(request) }.getOrElse { HttpReply(500) }

                // il corpo non letto va scartato, altrimenti la richiesta dopo si legge male
                var keep = first[2] == "HTTP/1.1" && headers["connection"]?.contains("close", true) != true
                if (!body.finished) {
                    if (expects && !body.started) keep = false
                    else if ((headers["content-length"]?.toLongOrNull() ?: 0L) <= 1_000_000 && !chunked) {
                        val buf = ByteArray(8192)
                        while (body.read(buf) >= 0) { }
                    } else keep = false
                }

                val head = StringBuilder("HTTP/1.1 ${reply.code} ${reason(reply.code)}\r\n")
                reply.headers.forEach { head.append("${it.key}: ${it.value}\r\n") }
                head.append("Content-Length: ${reply.length}\r\n")
                head.append("Connection: ${if (keep) "keep-alive" else "close"}\r\n\r\n")
                out.write(head.toString().toByteArray())
                if (request.method != "HEAD") reply.write(out)
                out.flush()
                if (!keep) break
            }
        }
        open.remove(c)
        runCatching { c.close() }
    }

    private fun reason(code: Int) = when (code) {
        200 -> "OK"; 201 -> "Created"; 204 -> "No Content"; 206 -> "Partial Content"; 207 -> "Multi-Status"
        401 -> "Unauthorized"; 403 -> "Forbidden"; 404 -> "Not Found"; 405 -> "Method Not Allowed"
        409 -> "Conflict"; 412 -> "Precondition Failed"; 416 -> "Range Not Satisfiable"; 429 -> "Too Many Requests"
        501 -> "Not Implemented"; else -> "Error"
    }
}

/** Il file, o il pezzo chiesto con Range. */
fun fileReply(file: java.io.File, type: String, range: String?, extra: Map<String, String> = emptyMap()): HttpReply {
    val size = file.length()
    var start = 0L
    var end = size - 1
    var partial = false
    val m = range?.let { Regex("bytes=(\\d*)-(\\d*)").matchEntire(it.trim()) }
    if (m != null && (m.groupValues[1].isNotEmpty() || m.groupValues[2].isNotEmpty())) {
        val a = m.groupValues[1].toLongOrNull()
        val b = m.groupValues[2].toLongOrNull()
        if (a == null) start = maxOf(0L, size - (b ?: 0L))
        else {
            start = a
            if (b != null) end = minOf(b, size - 1)
        }
        if (start > end) return HttpReply(416, mapOf("Content-Range" to "bytes */$size"))
        partial = true
    }
    val count = if (size == 0L) 0L else end - start + 1
    val headers = HashMap(extra)
    headers["Content-Type"] = type
    headers["Accept-Ranges"] = "bytes"
    if (partial) headers["Content-Range"] = "bytes $start-$end/$size"
    return HttpReply(if (partial) 206 else 200, headers, count) { out ->
        java.io.RandomAccessFile(file, "r").use { f ->
            f.seek(start)
            val buf = ByteArray(64 * 1024)
            var left = count
            while (left > 0) {
                val n = f.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) throw java.io.IOException("File cambiato")
                out.write(buf, 0, n)
                left -= n
            }
        }
    }
}

private val TYPES = mapOf(
    "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "gif" to "image/gif", "webp" to "image/webp",
    "bmp" to "image/bmp", "heic" to "image/heic",
    "mp4" to "video/mp4", "m4v" to "video/mp4", "mkv" to "video/x-matroska", "webm" to "video/webm",
    "avi" to "video/x-msvideo", "mov" to "video/quicktime", "3gp" to "video/3gpp", "ts" to "video/mp2t", "wmv" to "video/x-ms-wmv",
    "mp3" to "audio/mpeg", "flac" to "audio/flac", "wav" to "audio/wav", "ogg" to "audio/ogg", "opus" to "audio/ogg",
    "m4a" to "audio/mp4", "aac" to "audio/aac", "wma" to "audio/x-ms-wma",
    "txt" to "text/plain", "pdf" to "application/pdf",
)

fun typeOf(name: String): String = TYPES[name.substringAfterLast('.', "").lowercase()] ?: "application/octet-stream"

fun xmlEscape(s: String): String = buildString {
    for (ch in s) when (ch) {
        '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;"); '"' -> append("&quot;"); '\'' -> append("&apos;")
        else -> if (ch >= ' ' || ch == '\n' || ch == '\t') append(ch)
    }
}

/** Percorso virtuale codificato per un indirizzo: le barre restano. */
fun encodePath(path: String): String =
    path.split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
