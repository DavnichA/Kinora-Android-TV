package app.kinora.tv.files

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import javax.xml.parsers.DocumentBuilderFactory

/** Media servers (DLNA / UPnP): Plex, Jellyfin, MiniDLNA, routers with a disk, NAS … */
object Dlna {
    private const val SERVICE = "urn:schemas-upnp-org:service:ContentDirectory"
    private const val PAGE = 200

    /** Looks for servers and reports each one as it answers. Takes about [seconds]. */
    fun discover(seconds: Int = 4, found: (Entry) -> Unit) {
        val seen = HashSet<String>()
        DatagramSocket().use { socket ->
            socket.soTimeout = 500
            val group = InetAddress.getByName("239.255.255.250")
            val ask = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\n" +
                "ST: urn:schemas-upnp-org:device:MediaServer:1\r\n\r\n").toByteArray()
            val end = System.nanoTime() + seconds * 1_000_000_000L
            var sent = 0
            val buf = ByteArray(4096)
            while (System.nanoTime() < end) {
                if (sent < 3) {
                    socket.send(DatagramPacket(ask, ask.size, group, 1900))
                    sent++
                }
                val p = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(p)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                val address = header(String(p.data, 0, p.length), "location") ?: continue
                if (seen.add(address)) {
                    runCatching { describe(address) }.getOrNull()?.let(found)
                }
            }
        }
    }

    internal fun header(response: String, name: String): String? =
        response.lineSequence().firstOrNull { it.startsWith("$name:", ignoreCase = true) }?.substringAfter(':')?.trim()

    private fun describe(address: String): Entry? = parseDevice(address, request(address, null))

    internal fun parseDevice(address: String, xml: ByteArray): Entry? {
        val doc = parse(xml)
        val name = doc.all("friendlyName").firstOrNull()?.textContent?.trim().orEmpty()
        val service = doc.all("service").firstOrNull { it.text("serviceType").startsWith(SERVICE) } ?: return null
        val root = doc.text("URLBase").ifEmpty { address }
        val control = URL(URL(root), service.text("controlURL")).toString()
        return Entry(name.ifEmpty { URL(address).host }, "dlna:$control 0", true)
    }

    fun list(location: String): List<Entry> {
        val (control, id) = location.removePrefix("dlna:").split(' ', limit = 2)
        val out = ArrayList<Entry>()
        var start = 0
        while (true) {
            val body = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:Browse xmlns:u="$SERVICE:1"><ObjectID>${escape(id)}</ObjectID><BrowseFlag>BrowseDirectChildren</BrowseFlag><Filter>*</Filter><StartingIndex>$start</StartingIndex><RequestedCount>$PAGE</RequestedCount><SortCriteria></SortCriteria></u:Browse></s:Body></s:Envelope>"""
            val answer = parse(request(control, body))
            val returned = answer.text("NumberReturned").toIntOrNull() ?: 0
            out += parseItems(control, answer.text("Result"))
            start += returned
            if (returned == 0 || start >= (answer.text("TotalMatches").toIntOrNull() ?: 0)) return out
        }
    }

    internal fun parseItems(control: String, didl: String): List<Entry> {
        if (didl.isBlank()) return emptyList()
        return parse(didl.toByteArray()).children().mapNotNull { e ->
            val title = e.text("title")
            when (e.tag()) {
                "container" -> Entry(title, "dlna:$control ${e.getAttribute("id")}", true)
                "item" -> {
                    val video = e.all("res").firstOrNull {
                        val kind = it.getAttribute("protocolInfo")
                        kind.startsWith("http-get") && kind.contains(":video/")
                    } ?: return@mapNotNull null
                    Entry(title, video.textContent.trim(), false, video.getAttribute("size").toLongOrNull() ?: 0)
                }
                else -> null
            }
        }
    }

    private fun request(address: String, soap: String?): ByteArray {
        val c = URL(address).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 5000
            c.readTimeout = 15000
            if (soap != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
                c.setRequestProperty("SOAPACTION", "\"$SERVICE:1#Browse\"")
                c.outputStream.use { it.write(soap.toByteArray()) }
            }
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun parse(xml: ByteArray): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.inputStream()).documentElement

    // Servers use different namespace prefixes, so only local names are compared.
    private fun Element.tag() = tagName.substringAfter(':')
    private fun Element.children(): List<Element> =
        (0 until childNodes.length).map { childNodes.item(it) }.filter { it.nodeType == Node.ELEMENT_NODE }.map { it as Element }

    private fun Element.all(name: String): List<Element> =
        children().flatMap { (if (it.tag() == name) listOf(it) else emptyList()) + it.all(name) }

    private fun Element.text(name: String): String = all(name).firstOrNull()?.textContent?.trim().orEmpty()
}
