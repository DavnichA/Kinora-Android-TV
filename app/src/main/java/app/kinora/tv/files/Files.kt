package app.kinora.tv.files

import app.kinora.tv.isSubtitle
import app.kinora.tv.isVideo
import app.kinora.tv.naturalOrder
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * A folder or a file in a folder.
 *
 * [location] is a text that can be saved and opened again: `file:///…`, `smb://host/share/…` (both percent-encoded)
 * or, for folders of media servers, `dlna:<control address> <object id>`. Locations of videos are what the player opens.
 */
data class Entry(val name: String, val location: String, val isFolder: Boolean, val size: Long = 0)

/** The server wants a user name and a password, or did not accept the ones it got. */
class LoginNeeded(val host: String) : Exception()

/** Reads folders. Everything here blocks, call it from a background thread. */
object Files {
    fun list(folder: String): List<Entry> {
        val all = when {
            folder.startsWith("smb:") -> Smb.list(folder)
            folder.startsWith("dlna:") -> return Dlna.list(folder) // the server has its own order
            else -> listLocal(folder)
        }
        return all
            .filter { !it.name.startsWith(".") && (it.isFolder || isVideo(it.name) || isSubtitle(it.name)) }
            .sortedWith(compareBy<Entry> { !it.isFolder }.thenBy(naturalOrder) { it.name })
    }

    private fun listLocal(folder: String): List<Entry> {
        val dir = File(decode(folder.removePrefix("file://")))
        val files = dir.listFiles() ?: throw java.io.IOException(dir.path)
        return files.map {
            Entry(it.name, child(folder, it.name), it.isDirectory, if (it.isDirectory) 0 else it.length())
        }
    }

    fun ofPath(path: String) = "file://" + path.split('/').joinToString("/") { encode(it) }
    fun child(folder: String, name: String) = folder.trimEnd('/') + "/" + encode(name)

    /** The folder of a file, null where it cannot be told from the address. */
    fun parent(location: String): String? =
        if (location.startsWith("file:") || location.startsWith("smb:")) location.substringBeforeLast('/') else null

    fun encode(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    fun decode(s: String): String = URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")
}
