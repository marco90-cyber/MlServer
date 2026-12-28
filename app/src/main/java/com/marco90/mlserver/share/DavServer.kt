package com.marco90.mlserver.share

import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Disco di rete (WebDAV): in Windows, macOS e Linux le cartelle del telefono compaiono come un disco.
 * L'accesso usa Digest: la password non viaggia in chiaro e Windows la accetta anche senza HTTPS.
 */
class DavServer(
    port: Int,
    private val tree: ShareTree,
    private val user: String,
    private val password: String,
    private val readOnly: Boolean,
    private val changed: (File) -> Unit = {},
) {
    private val realm = "MlServer"
    private val nonce = ByteArray(16).also { SecureRandom().nextBytes(it) }.let { hex(it) }
    private val failures = ConcurrentHashMap<String, Pair<Int, Long>>()
    private val seen = ConcurrentHashMap<String, Long>()
    private val http = MiniHttp(port, { isLocalPeer(it, true) }, ::handle)

    val localPort: Int get() = http.localPort
    fun start() = http.start()
    fun stop() = http.stop()

    fun recentClients(): Set<String> {
        val limit = System.currentTimeMillis() - 60_000
        seen.entries.removeIf { it.value < limit }
        return seen.keys.toSet()
    }

    private fun handle(r: HttpRequest): HttpReply {
        if (r.method == "OPTIONS") return HttpReply(200, mapOf(
            "DAV" to "1, 2",
            "MS-Author-Via" to "DAV",
            "Allow" to "OPTIONS, GET, HEAD, PUT, DELETE, PROPFIND, PROPPATCH, MKCOL, COPY, MOVE, LOCK, UNLOCK",
        ))
        val ip = r.client.hostAddress ?: "?"
        val now = System.currentTimeMillis()
        val (count, since) = failures[ip] ?: (0 to now)
        if (count >= 10 && now - since < 5 * 60_000) return HttpReply(429)
        if (!authorized(r)) {
            // la prima richiesta arriva sempre senza credenziali: non è un tentativo sbagliato
            if (r.headers["authorization"] != null) failures[ip] = if (count >= 10) 1 to now else (count + 1) to now
            return HttpReply(401, mapOf("WWW-Authenticate" to "Digest realm=\"$realm\", qop=\"auth\", nonce=\"$nonce\", algorithm=MD5"))
        }
        failures.remove(ip)
        seen[ip] = now

        val vpath = r.path
        val file = tree.resolve(vpath) ?: return HttpReply(403)
        val writes = r.method in setOf("PUT", "DELETE", "MKCOL", "MOVE", "COPY", "PROPPATCH")
        if (writes && readOnly) return HttpReply(403)
        return when (r.method) {
            "PROPFIND" -> propfind(r, vpath, file)
            "PROPPATCH" -> proppatch(vpath)
            "GET", "HEAD" -> if (file.isFile) fileReply(file, typeOf(file.name), r.headers["range"], mapOf("Last-Modified" to httpDate(file.lastModified())))
                else HttpReply(if (file.isDirectory) 405 else 404)
            "PUT" -> put(r, file)
            "DELETE" -> delete(file)
            "MKCOL" -> mkcol(file)
            "MOVE" -> transfer(r, file, move = true)
            "COPY" -> transfer(r, file, move = false)
            "LOCK" -> lock(vpath, file)
            "UNLOCK" -> HttpReply(204)
            else -> HttpReply(501)
        }
    }

    private fun authorized(r: HttpRequest): Boolean {
        val h = r.headers["authorization"] ?: return false
        if (!h.startsWith("Digest ", true)) return false
        val p = Regex("(\\w+)=(?:\"((?:\\\\.|[^\"\\\\])*)\"|([^\\s,]+))").findAll(h.substring(7))
            .associate { it.groupValues[1].lowercase() to (it.groupValues[2].ifEmpty { it.groupValues[3] }) }
        val name = p["username"]?.replace("\\\\", "\\") ?: return false
        // Windows può anteporre il nome del computer: PC\utente
        if (!name.substringAfterLast('\\').equals(user, true)) return false
        if (p["nonce"] != nonce || p["uri"] == null) return false
        if (path(p["uri"]!!) != path(r.target)) return false
        val ha1 = md5("$name:$realm:$password")
        val ha2 = md5("${r.method}:${p["uri"]}")
        val expected = if (p["qop"] != null) md5("$ha1:$nonce:${p["nc"]}:${p["cnonce"]}:${p["qop"]}:$ha2")
        else md5("$ha1:$nonce:$ha2")
        return MessageDigest.isEqual(expected.toByteArray(), (p["response"] ?: "").lowercase().toByteArray())
    }

    /** Il solo percorso, decodificato, di un indirizzo completo o parziale. */
    private fun path(target: String): String {
        val raw = if (target.startsWith("http://", true) || target.startsWith("https://", true))
            "/" + target.substringAfter("//").substringAfter('/', "") else target
        return decodePath(raw.substringBefore('?')).trimEnd('/')
    }

    private fun propfind(r: HttpRequest, vpath: String, file: File): HttpReply {
        if (!file.exists()) return HttpReply(404)
        val base = "/" + vpath.trim('/')
        val xml = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?><D:multistatus xmlns:D=\"DAV:\">")
        entry(xml, base, base.substringAfterLast('/'), file)
        if (file.isDirectory && r.headers["depth"] != "0") {
            for ((name, f) in tree.list(file)) entry(xml, base.trimEnd('/') + "/" + name, name, f)
        }
        xml.append("</D:multistatus>")
        return HttpReply.xml(207, xml.toString())
    }

    private fun entry(xml: StringBuilder, vpath: String, name: String, f: File) {
        val dir = f.isDirectory
        val href = encodePath(vpath).let { if (dir && !it.endsWith("/")) "$it/" else it }
        xml.append("<D:response><D:href>").append(xmlEscape(href)).append("</D:href><D:propstat><D:prop>")
        xml.append("<D:displayname>").append(xmlEscape(name)).append("</D:displayname>")
        xml.append("<D:getlastmodified>").append(httpDate(f.lastModified())).append("</D:getlastmodified>")
        xml.append("<D:creationdate>").append(isoDate(f.lastModified())).append("</D:creationdate>")
        if (dir) {
            xml.append("<D:resourcetype><D:collection/></D:resourcetype>")
            xml.append("<D:quota-available-bytes>").append(f.usableSpace).append("</D:quota-available-bytes>")
            xml.append("<D:quota-used-bytes>").append(f.totalSpace - f.usableSpace).append("</D:quota-used-bytes>")
        } else {
            xml.append("<D:resourcetype/><D:getcontentlength>").append(f.length()).append("</D:getcontentlength>")
            xml.append("<D:getcontenttype>").append(typeOf(name)).append("</D:getcontenttype>")
        }
        xml.append("<D:supportedlock><D:lockentry><D:lockscope><D:exclusive/></D:lockscope><D:locktype><D:write/></D:locktype></D:lockentry></D:supportedlock>")
        xml.append("</D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>")
    }

    /** Windows vuole impostare data e attributi dopo una copia: si conferma e basta. */
    private fun proppatch(vpath: String): HttpReply = HttpReply.xml(207,
        "<?xml version=\"1.0\" encoding=\"utf-8\"?><D:multistatus xmlns:D=\"DAV:\"><D:response><D:href>" +
            xmlEscape(encodePath(vpath)) + "</D:href><D:propstat><D:prop/><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response></D:multistatus>")

    private fun put(r: HttpRequest, file: File): HttpReply {
        val dir = file.parentFile
        if (file.isDirectory || tree.isRoot(file)) return HttpReply(405)
        if (dir == null || !dir.isDirectory) return HttpReply(409)
        val existed = file.exists()
        val part = File(dir, ".mlserver-${UUID.randomUUID()}.part")
        try {
            part.outputStream().use { r.body.copyTo(it, 64 * 1024) }
            // si sostituisce solo a invio completo: se si interrompe, il file di prima resta
            if (!part.renameTo(file)) return HttpReply(409)
        } finally {
            part.delete()
        }
        changed(file)
        return HttpReply(if (existed) 204 else 201)
    }

    private fun delete(file: File): HttpReply {
        if (tree.isRoot(file)) return HttpReply(403)
        if (!file.exists()) return HttpReply(404)
        val ok = deleteTree(file)
        changed(file)
        return HttpReply(if (ok) 204 else 409)
    }

    /** Elimina senza entrare nelle cartelle raggiunte da un collegamento. */
    private fun deleteTree(f: File): Boolean {
        if (java.nio.file.Files.isSymbolicLink(f.toPath())) return f.delete()
        if (f.isDirectory) f.listFiles()?.forEach { deleteTree(it) }
        return f.delete()
    }

    private fun mkcol(file: File): HttpReply {
        if (file.exists()) return HttpReply(405)
        if (file.parentFile?.isDirectory != true) return HttpReply(409)
        if (!file.mkdir()) return HttpReply(409)
        changed(file)
        return HttpReply(201)
    }

    private fun transfer(r: HttpRequest, from: File, move: Boolean): HttpReply {
        if (!from.exists()) return HttpReply(404)
        if (move && tree.isRoot(from)) return HttpReply(403)
        val header = r.headers["destination"] ?: return HttpReply(409)
        val dest = runCatching { URI(header).rawPath }.getOrNull() ?: header
        val to = tree.resolve(decodePath(dest)) ?: return HttpReply(403)
        if (tree.isRoot(to)) return HttpReply(403)
        if (to.parentFile?.isDirectory != true) return HttpReply(409)
        val a = from.canonicalPath
        val b = to.canonicalPath
        if (a == b || b.startsWith("$a/") || a.startsWith("$b/")) return HttpReply(403)
        val existed = to.exists()
        if (existed && r.headers["overwrite"]?.trim().equals("F", true)) return HttpReply(412)
        // quello che c'era si mette da parte e si elimina solo se tutto è andato bene
        val aside = if (existed) File(to.parentFile, ".mlserver-${UUID.randomUUID()}.old") else null
        if (aside != null && !to.renameTo(aside)) return HttpReply(409)
        val ok = runCatching {
            if (move && from.renameTo(to)) true
            else {
                // tra memoria interna e scheda SD non si può rinominare: si copia
                if (!from.copyRecursively(to)) return@runCatching false
                to.setLastModified(from.lastModified())
                if (move) deleteTree(from)
                true
            }
        }.getOrDefault(false)
        if (ok) aside?.let { deleteTree(it) }
        else {
            if (from.exists()) deleteTree(to)
            aside?.renameTo(to)
            return HttpReply(409)
        }
        changed(from)
        changed(to)
        return HttpReply(if (existed) 204 else 201)
    }

    /** Blocco solo di facciata: senza, Windows apre il disco in sola lettura. */
    private fun lock(vpath: String, file: File): HttpReply {
        var code = 200
        if (!file.exists()) {
            if (readOnly || file.parentFile?.isDirectory != true || !file.createNewFile()) return HttpReply(403)
            code = 201
        }
        val token = "opaquelocktoken:${UUID.randomUUID()}"
        return HttpReply.xml(code,
            "<?xml version=\"1.0\" encoding=\"utf-8\"?><D:prop xmlns:D=\"DAV:\"><D:lockdiscovery><D:activelock>" +
                "<D:locktype><D:write/></D:locktype><D:lockscope><D:exclusive/></D:lockscope><D:depth>0</D:depth>" +
                "<D:timeout>Second-3600</D:timeout><D:locktoken><D:href>$token</D:href></D:locktoken>" +
                "<D:lockroot><D:href>${xmlEscape(encodePath(vpath))}</D:href></D:lockroot></D:activelock></D:lockdiscovery></D:prop>",
            mapOf("Lock-Token" to "<$token>"))
    }

    private fun httpDate(time: Long) = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("GMT") }.format(Date(time))

    private fun isoDate(time: Long) = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("GMT") }.format(Date(time))

    private fun md5(s: String) = hex(MessageDigest.getInstance("MD5").digest(s.toByteArray()))
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
