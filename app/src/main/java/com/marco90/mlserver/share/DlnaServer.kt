package com.marco90.mlserver.share

import java.io.File
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.Inet4Address

/**
 * Musica, video e foto per TV e lettori della rete di casa (DLNA / UPnP).
 * DLNA non ha password: risponde solo a indirizzi della rete locale, e solo con file multimediali.
 */
class DlnaServer(
    port: Int,
    private val tree: ShareTree,
    private val name: String,
    private val uuid: String,
) {
    private val http = MiniHttp(port, { isLocalPeer(it, false) }, ::handle)
    private var ssdp: MulticastSocket? = null
    @Volatile private var closed = false
    private val group = InetAddress.getByName("239.255.255.250")
    private val device = "urn:schemas-upnp-org:device:MediaServer:1"
    private val directory = "urn:schemas-upnp-org:service:ContentDirectory:1"
    private val connection = "urn:schemas-upnp-org:service:ConnectionManager:1"
    private val kinds = listOf("upnp:rootdevice", "uuid:$uuid", device, directory, connection)

    val localPort: Int get() = http.localPort

    fun start() {
        http.start()
        runCatching { startDiscovery() }.onFailure { stop(); throw it }
    }

    fun stop() {
        closed = true
        val s = ssdp
        ssdp = null
        if (s != null) Thread {
            runCatching { announce(s, alive = false) }
            s.close()
        }.start()
        http.stop()
    }

    // ---------- Annuncio in rete (SSDP) ----------

    private fun interfaces(): List<Pair<NetworkInterface, Inet4Address>> = NetworkInterface.getNetworkInterfaces().toList()
        .filter { runCatching { it.isUp && !it.isLoopback && it.supportsMulticast() }.getOrDefault(false) }
        .mapNotNull { n -> n.inetAddresses.toList().filterIsInstance<Inet4Address>().firstOrNull { it.isSiteLocalAddress }?.let { n to it } }

    private fun startDiscovery() {
        val s = MulticastSocket(null as java.net.SocketAddress?)
        s.reuseAddress = true
        s.bind(InetSocketAddress(1900))
        interfaces().forEach { (n, _) -> runCatching { s.joinGroup(InetSocketAddress(group, 1900), n) } }
        s.soTimeout = 1000
        ssdp = s
        Thread {
            var next = 0L
            val buf = ByteArray(2048)
            while (!closed && !s.isClosed) {
                if (System.currentTimeMillis() >= next) {
                    runCatching { announce(s, alive = true) }
                    next = System.currentTimeMillis() + 60_000
                }
                val packet = DatagramPacket(buf, buf.size)
                if (runCatching { s.receive(packet) }.isFailure) continue
                runCatching { answer(s, packet) }
            }
        }.apply { isDaemon = true }.start()
    }

    private fun usn(kind: String) = if (kind.startsWith("uuid:")) kind else "uuid:$uuid::$kind"

    /** L'indirizzo del telefono nella stessa rete di chi chiede. */
    private fun addressFor(peer: InetAddress): String? {
        val p = peer.address
        val all = interfaces()
        for ((n, a) in all) {
            val bits = n.interfaceAddresses.firstOrNull { it.address == a }?.networkPrefixLength?.toInt() ?: continue
            val mine = a.address
            if (p.size == 4 && (0 until bits).all { (p[it / 8].toInt() shr (7 - it % 8) and 1) == (mine[it / 8].toInt() shr (7 - it % 8) and 1) })
                return a.hostAddress
        }
        return all.firstOrNull()?.second?.hostAddress
    }

    private fun answer(s: MulticastSocket, packet: DatagramPacket) {
        val text = String(packet.data, 0, packet.length)
        if (!text.startsWith("M-SEARCH") || !isLocalPeer(packet.address, false)) return
        val wanted = Regex("(?im)^ST:\\s*(.+?)\\s*$").find(text)?.groupValues?.get(1) ?: return
        val ip = addressFor(packet.address) ?: return
        for (kind in kinds.filter { wanted == "ssdp:all" || wanted == it }) {
            val reply = "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nEXT:\r\nLOCATION: http://$ip:$localPort/desc.xml\r\n" +
                "SERVER: Android UPnP/1.0 MlServer/1.0\r\nST: $kind\r\nUSN: ${usn(kind)}\r\n\r\n"
            val bytes = reply.toByteArray()
            s.send(DatagramPacket(bytes, bytes.size, packet.address, packet.port))
        }
    }

    private fun announce(s: MulticastSocket, alive: Boolean) {
        for ((n, a) in interfaces()) {
            runCatching { s.networkInterface = n }
            for (kind in kinds) {
                val more = if (alive) "CACHE-CONTROL: max-age=1800\r\nLOCATION: http://${a.hostAddress}:$localPort/desc.xml\r\nSERVER: Android UPnP/1.0 MlServer/1.0\r\n" else ""
                val bytes = ("NOTIFY * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n$more" +
                    "NT: $kind\r\nNTS: ssdp:${if (alive) "alive" else "byebye"}\r\nUSN: ${usn(kind)}\r\n\r\n").toByteArray()
                runCatching { s.send(DatagramPacket(bytes, bytes.size, group, 1900)) }
            }
        }
    }

    // ---------- Descrizione e catalogo ----------

    private fun handle(r: HttpRequest): HttpReply = when (r.target.substringBefore('?')) {
        "/desc.xml" -> HttpReply.xml(200, description())
        "/cd.xml" -> HttpReply.xml(200, scpd(mapOf(
            "Browse" to (listOf("ObjectID", "BrowseFlag", "Filter", "StartingIndex", "RequestedCount", "SortCriteria") to
                listOf("Result", "NumberReturned", "TotalMatches", "UpdateID")),
            "GetSearchCapabilities" to (emptyList<String>() to listOf("SearchCaps")),
            "GetSortCapabilities" to (emptyList<String>() to listOf("SortCaps")),
            "GetSystemUpdateID" to (emptyList<String>() to listOf("Id")),
        )))
        "/cm.xml" -> HttpReply.xml(200, scpd(mapOf(
            "GetProtocolInfo" to (emptyList<String>() to listOf("Source", "Sink")),
        )))
        "/ctl/cd", "/ctl/cm" -> control(r)
        "/media" -> media(r)
        else -> HttpReply(if (r.method == "SUBSCRIBE") 501 else 404)
    }

    private fun description() = "<?xml version=\"1.0\"?><root xmlns=\"urn:schemas-upnp-org:device-1-0\">" +
        "<specVersion><major>1</major><minor>0</minor></specVersion><device>" +
        "<deviceType>$device</deviceType><friendlyName>${xmlEscape(name)}</friendlyName>" +
        "<manufacturer>MLapps</manufacturer><modelName>MlServer</modelName><UDN>uuid:$uuid</UDN><serviceList>" +
        service(directory, "ContentDirectory", "cd") + service(connection, "ConnectionManager", "cm") +
        "</serviceList></device></root>"

    private fun service(type: String, id: String, path: String) =
        "<service><serviceType>$type</serviceType><serviceId>urn:upnp-org:serviceId:$id</serviceId>" +
            "<SCPDURL>/$path.xml</SCPDURL><controlURL>/ctl/$path</controlURL><eventSubURL>/evt/$path</eventSubURL></service>"

    private fun scpd(actions: Map<String, Pair<List<String>, List<String>>>): String {
        val list = actions.entries.joinToString("") { (action, args) ->
            val items = args.first.map { it to "in" } + args.second.map { it to "out" }
            "<action><name>$action</name><argumentList>" + items.joinToString("") { (n, d) ->
                "<argument><name>$n</name><direction>$d</direction><relatedStateVariable>A_$n</relatedStateVariable></argument>"
            } + "</argumentList></action>"
        }
        val vars = actions.values.flatMap { it.first + it.second }.distinct().joinToString("") {
            val type = if (it in setOf("StartingIndex", "RequestedCount", "NumberReturned", "TotalMatches", "UpdateID", "Id")) "ui4" else "string"
            "<stateVariable sendEvents=\"no\"><name>A_$it</name><dataType>$type</dataType></stateVariable>"
        }
        return "<?xml version=\"1.0\"?><scpd xmlns=\"urn:schemas-upnp-org:service-1-0\"><specVersion><major>1</major><minor>0</minor></specVersion>" +
            "<actionList>$list</actionList><serviceStateTable>$vars</serviceStateTable></scpd>"
    }

    private fun control(r: HttpRequest): HttpReply {
        val body = String(r.body.readBytes(), Charsets.UTF_8)
        val action = r.headers["soapaction"]?.trim('"')?.substringAfter('#') ?: return HttpReply(404)
        val service = if (r.target.startsWith("/ctl/cm")) connection else directory
        fun arg(n: String) = Regex("<(?:\\w+:)?$n[^>]*>([^<]*)</").find(body)?.groupValues?.get(1)?.let(::unescape).orEmpty()
        val values: List<Pair<String, String>> = when (action) {
            "Browse" -> browse(arg("ObjectID"), arg("BrowseFlag") == "BrowseMetadata",
                arg("StartingIndex").toIntOrNull() ?: 0, arg("RequestedCount").toIntOrNull() ?: 0,
                r.headers["host"].orEmpty()) ?: return HttpReply.xml(500, fault(701, "No such object"))
            "GetSearchCapabilities" -> listOf("SearchCaps" to "")
            "GetSortCapabilities" -> listOf("SortCaps" to "")
            "GetSystemUpdateID" -> listOf("Id" to "1")
            "GetProtocolInfo" -> listOf("Source" to "http-get:*:*:*", "Sink" to "")
            else -> return HttpReply.xml(500, fault(401, "Invalid Action"))
        }
        return HttpReply.xml(200, envelope("<u:${action}Response xmlns:u=\"$service\">" +
            values.joinToString("") { "<${it.first}>${xmlEscape(it.second)}</${it.first}>" } + "</u:${action}Response>"))
    }

    private fun envelope(body: String) = "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
        "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
        "<s:Body>$body</s:Body></s:Envelope>"

    private fun fault(code: Int, text: String) = envelope("<s:Fault><faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring>" +
        "<detail><UPnPError xmlns=\"urn:schemas-upnp-org:control-1-0\"><errorCode>$code</errorCode><errorDescription>$text</errorDescription></UPnPError></detail></s:Fault>")

    private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")

    private fun isMedia(name: String) = typeOf(name).let { it.startsWith("audio/") || it.startsWith("video/") || it.startsWith("image/") }

    private fun children(dir: File) = tree.list(dir).filter { (n, f) -> f.isDirectory || isMedia(n) }
        .sortedWith(compareBy({ !it.second.isDirectory }, { it.first.lowercase() }))

    /** L'identificativo è il percorso virtuale; "0" è la radice. */
    private fun browse(id: String, metadata: Boolean, start: Int, count: Int, host: String): List<Pair<String, String>>? {
        val path = if (id == "0") "" else id.trim('/')
        val file = tree.resolve("/$path") ?: return null
        if (!file.exists()) return null
        val parent = if (path.isEmpty()) "-1" else path.substringBeforeLast('/', "").ifEmpty { "0" }
        val items: List<Triple<String, String, File>>
        val total: Int
        if (metadata) {
            items = listOf(Triple(path, if (path.isEmpty()) name else path.substringAfterLast('/'), file))
            total = 1
        } else {
            val all = if (file.isDirectory) children(file) else emptyList()
            total = all.size
            items = all.drop(start).let { if (count > 0) it.take(count) else it }
                .map { (n, f) -> Triple(if (path.isEmpty()) n else "$path/$n", n, f) }
        }
        val didl = StringBuilder("<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" " +
            "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">")
        for ((p, title, f) in items) {
            val itemId = xmlEscape(p.ifEmpty { "0" })
            val up = xmlEscape(if (metadata) parent else path.ifEmpty { "0" })
            if (f.isDirectory) {
                didl.append("<container id=\"$itemId\" parentID=\"$up\" restricted=\"1\"><dc:title>").append(xmlEscape(title))
                    .append("</dc:title><upnp:class>object.container.storageFolder</upnp:class></container>")
            } else {
                val type = typeOf(title)
                val cls = when {
                    type.startsWith("audio/") -> "object.item.audioItem.musicTrack"
                    type.startsWith("video/") -> "object.item.videoItem"
                    else -> "object.item.imageItem.photo"
                }
                didl.append("<item id=\"$itemId\" parentID=\"$up\" restricted=\"1\"><dc:title>").append(xmlEscape(title.substringBeforeLast('.')))
                    .append("</dc:title><upnp:class>$cls</upnp:class><res protocolInfo=\"http-get:*:$type:DLNA.ORG_OP=01\" size=\"${f.length()}\">")
                    .append(xmlEscape("http://$host/media?path=" + java.net.URLEncoder.encode(p, "UTF-8"))).append("</res></item>")
            }
        }
        didl.append("</DIDL-Lite>")
        return listOf("Result" to didl.toString(), "NumberReturned" to "${items.size}", "TotalMatches" to "$total", "UpdateID" to "1")
    }

    private fun media(r: HttpRequest): HttpReply {
        val file = r.query["path"]?.let { tree.resolve("/$it") }
        if (file == null || !file.isFile || !isMedia(file.name)) return HttpReply(404)
        return fileReply(file, typeOf(file.name), r.headers["range"], mapOf(
            "transferMode.dlna.org" to if (typeOf(file.name).startsWith("image/")) "Interactive" else "Streaming",
            "contentFeatures.dlna.org" to "DLNA.ORG_OP=01",
        ))
    }
}
