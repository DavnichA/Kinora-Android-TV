package app.kinora.tv

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.kinora.tv.files.Dlna
import app.kinora.tv.files.Drive
import app.kinora.tv.files.Entry
import app.kinora.tv.files.Files
import app.kinora.tv.files.Login
import app.kinora.tv.files.LoginNeeded
import app.kinora.tv.files.ShareFinder
import app.kinora.tv.files.Smb
import app.kinora.tv.files.drives
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class KinoraApp : Application() {
    val kinora by lazy { Kinora(this) }
}

sealed class Screen {
    data object Home : Screen()
    data object Settings : Screen()
    data object AddServer : Screen()
    data object Player : Screen()

    /** An open folder. It keeps its contents and focus, so going back is instant. */
    class Folder(val title: String, val location: String) : Screen() {
        var entries by mutableStateOf<List<Entry>?>(null)
        var error by mutableStateOf<String?>(null)
        var loginHost by mutableStateOf<String?>(null)
        var focused: String? = null
    }
}

/** The state of the whole app, independent of the activity. */
class Kinora(private val app: Application) {
    private val scope: CoroutineScope = MainScope()
    val store = Store(app)
    val player = Player(app, store, scope, { lang }, ::closePlayer)

    val lang: Lang get() = store.language ?: Lang.system()
    fun tr(k: K) = k.text(lang)

    val screens = mutableStateListOf<Screen>(Screen.Home)
    val screen get() = screens.last()

    var drives by mutableStateOf<List<Drive>>(emptyList())
        private set
    var foundShares by mutableStateOf<List<Server>>(emptyList())
        private set
    var mediaServers by mutableStateOf<List<Entry>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var opening by mutableStateOf(false)
        private set
    var homeFocus: String? = null

    private var search: Job? = null

    init {
        Smb.logins = store::login
    }

    fun refreshDrives() {
        drives = drives(app)
    }

    /** Looks for computers and media servers in the home network. */
    fun searchNetwork() {
        if (search?.isActive == true) return
        search = scope.launch {
            searching = true
            val finder = ShareFinder(app) { name, host ->
                scope.launch { foundShares = foundShares.filter { it.host != host } + Server(name, host) }
            }
            runCatching { finder.start() }
            withContext(Dispatchers.IO) {
                runCatching {
                    Dlna.discover { e ->
                        scope.launch { mediaServers = mediaServers.filter { it.location != e.location } + e }
                    }
                }
            }
            delay(2000)
            finder.stop()
            searching = false
        }
    }

    fun back(): Boolean {
        if (screens.size == 1) return false
        if (screen == Screen.Player) player.close()
        screens.removeAt(screens.lastIndex)
        return true
    }

    private fun closePlayer() {
        if (screen == Screen.Player) back()
    }

    fun openFolder(title: String, location: String) {
        val folder = Screen.Folder(title, location)
        screens += folder
        load(folder)
    }

    fun load(folder: Screen.Folder) {
        folder.entries = null
        folder.error = null
        folder.loginHost = null
        scope.launch {
            try {
                folder.entries = withContext(Dispatchers.IO) { Files.list(folder.location) }
            } catch (e: LoginNeeded) {
                folder.loginHost = e.host
            } catch (e: Exception) {
                Log.w("Kinora", "cannot open a folder", e)
                folder.error = e.message ?: e.javaClass.simpleName
            }
        }
    }

    fun signIn(folder: Screen.Folder, host: String, login: Login) {
        store.saveLogin(host, login)
        if (store.servers.none { it.host == host }) {
            store.addServer(foundShares.find { it.host == host } ?: Server(host, host))
        }
        load(folder)
    }

    /** Accepts what people type: "192.168.1.5", "smb://nas/films", "\\nas\films". */
    fun addServer(address: String, login: Login?) {
        val clean = address.trim().replace('\\', '/').removePrefix("smb:").trim('/')
        val host = clean.substringBefore('/')
        if (host.isEmpty()) return
        store.addServer(Server(host, host))
        if (login != null) store.saveLogin(host, login)
        back()
        openFolder(host, "smb://$host/" + clean.substringAfter('/', "").split('/').joinToString("/") { Files.encode(it) })
    }

    fun playFrom(folder: Screen.Folder, entry: Entry) = start(folder.entries.orEmpty(), entry, folder.location)

    private fun start(entries: List<Entry>, entry: Entry, folder: String?) {
        val videos = entries.filter { !it.isFolder && !isSubtitle(it.name) }
        val at = videos.indexOfFirst { it.location == entry.location }
        if (screen != Screen.Player) screens += Screen.Player
        player.play(if (at < 0) listOf(entry) else videos, maxOf(at, 0), entries.filter { isSubtitle(it.name) }, folder)
    }

    /** Opens one video together with the rest of its folder. */
    fun playRecent(r: Recent) {
        if (opening) return
        opening = true
        scope.launch {
            val entries = r.folder?.let { runCatching { withContext(Dispatchers.IO) { Files.list(it) } }.getOrNull() }.orEmpty()
            opening = false
            start(entries, Entry(r.name, r.location, false), r.folder)
        }
    }

    fun openUri(uri: Uri) {
        @Suppress("ControlFlowWithEmptyBody")
        while (back());
        val path = uri.path
        if (uri.scheme == "file" && path != null) {
            val location = Files.ofPath(File(path).canonicalPath) // "/sdcard" is a link
            playRecent(Recent(path.substringAfterLast('/'), location, Files.parent(location)))
        } else {
            playRecent(Recent(uri.lastPathSegment ?: uri.toString(), uri.toString(), null))
        }
    }
}
