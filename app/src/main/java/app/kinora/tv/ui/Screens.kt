package app.kinora.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import app.kinora.tv.K
import app.kinora.tv.Kinora
import app.kinora.tv.Lang
import app.kinora.tv.R
import app.kinora.tv.Screen
import app.kinora.tv.Server
import app.kinora.tv.baseName
import app.kinora.tv.formatTime
import app.kinora.tv.files.Entry
import app.kinora.tv.files.Files
import app.kinora.tv.files.Login
import app.kinora.tv.isSubtitle

private class Card(val key: String, val title: String, val icon: ImageVector, val note: String = "", val action: () -> Unit)

@Composable
fun HomeScreen(app: Kinora, filesAllowed: Boolean, allowFiles: () -> Unit) {
    val recent = app.store.recent.map { r ->
        Card("r:" + r.location, baseName(r.name), Icons.Movie, folderName(r.folder)) { app.playRecent(r) }
    }
    val local = if (filesAllowed) {
        app.drives.map { d ->
            val title = if (d.removable) d.description else app.tr(K.Storage)
            Card("d:" + d.location, title, Icons.Drive, if (d.removable) "USB" else "") { app.openFolder(title, d.location) }
        }
    } else {
        listOf(Card("allow", app.tr(K.AllowFiles), Icons.Folder, app.tr(K.AllowNote), allowFiles))
    }
    val saved = app.store.servers
    val shares = saved.map { s -> app.foundShares.find { it.host == s.host } ?: s } +
        app.foundShares.filter { f -> saved.none { it.host == f.host } }
    val network = shares.map { s -> Card("s:" + s.host, s.name, Icons.Computer, s.host) { app.openFolder(s.name, "smb://${s.host}/") } } +
        app.mediaServers.map { e -> Card(e.location, e.name, Icons.List, "DLNA") { app.openFolder(e.name, e.location) } } +
        Card("add", app.tr(K.AddServer), Icons.Add) { app.screens += Screen.AddServer }

    val all = recent + local + network
    // where the user was before, otherwise the first card
    val start = remember { (all.find { it.key == app.homeFocus } ?: all.first()).key }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(0f to ACCENT.copy(alpha = 0.20f), 0.65f to Color.Transparent))
            .verticalScroll(rememberScrollState()).padding(vertical = EDGE_Y),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = EDGE_X), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(40.dp).clip(RoundedCornerShape(9.dp)))
            Spacer(Modifier.width(14.dp))
            Txt("Kinora", Modifier.weight(1f), size = 26, bold = true)
            Pick({ app.screens += Screen.Settings }, onFocus = { app.homeFocus = null }) {
                Spaced(10.dp, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Icon(Icons.Settings, 20.dp)
                    Txt(app.tr(K.Settings))
                }
            }
        }
        if (recent.isNotEmpty()) Cards(app, app.tr(K.Recent), recent, start)
        Cards(app, app.tr(K.OnThisTv), local, start)
        Cards(app, app.tr(K.Network), network, start, if (app.searching) app.tr(K.Searching) else "")
    }
    if (app.opening) Box(Modifier.fillMaxSize().background(BG.copy(alpha = 0.7f)), Alignment.Center) { Txt(app.tr(K.Connecting), size = 20) }
}

private fun folderName(location: String?): String =
    if (location == null || location.startsWith("dlna:")) "" else Files.decode(location.trimEnd('/').substringAfterLast('/'))

@Composable
private fun Cards(app: Kinora, title: String, cards: List<Card>, start: String, note: String = "") {
    Row(Modifier.padding(start = EDGE_X, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Heading(title)
        if (note.isNotEmpty()) Txt(note, Modifier.padding(start = 14.dp), size = 13, color = DIM)
    }
    LazyRow(
        // "right" on the last card stays there instead of jumping to another row
        Modifier.focusProperties {
            onExit = { if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) cancelFocusChange() }
        }.focusGroup(),
        contentPadding = PaddingValues(horizontal = EDGE_X, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        state = rememberLazyListState(cards.indexOfFirst { it.key == start }.coerceAtLeast(0)),
    ) {
        items(cards, key = { it.key }) { c ->
            Pick(c.action, Modifier.size(204.dp, 112.dp), c.key == start, radius = 16.dp, onFocus = { app.homeFocus = c.key }) { focused ->
                Column(Modifier.fillMaxSize().padding(14.dp)) {
                    Icon(c.icon, 26.dp, if (focused) Color.White else ACCENT)
                    Spacer(Modifier.weight(1f))
                    Txt(c.title, bold = true, size = 15, lines = if (c.note.isEmpty()) 2 else 1)
                    if (c.note.isNotEmpty()) Txt(c.note, size = 12, color = if (focused) Color.White else DIM, lines = 2)
                }
            }
        }
    }
}

@Composable
private fun Page(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = EDGE_X).padding(top = EDGE_Y)) {
        Txt(title, Modifier.padding(bottom = 14.dp), size = 24, bold = true)
        content()
    }
}

@Composable
fun FolderScreen(app: Kinora, folder: Screen.Folder) = Page(folder.title) {
    val entries = folder.entries?.filter { !isSubtitle(it.name) || it.isFolder }
    val host = folder.loginHost
    when {
        host != null -> LoginForm(app, folder, host)
        folder.error != null -> Column {
            Txt("${app.tr(K.ErrOpen)}: ${folder.error}", Modifier.padding(bottom = 18.dp), color = ERROR, lines = 4)
            Button(app.tr(K.Retry), { app.load(folder) }, first = true)
        }
        entries == null -> Txt(app.tr(K.Connecting), color = DIM)
        entries.isEmpty() -> Txt(app.tr(K.Empty), color = DIM)
        else -> {
            val at = remember(entries.size) { entries.indexOfFirst { it.location == folder.focused }.coerceAtLeast(0) }
            LazyColumn(
                Modifier.fillMaxSize(),
                rememberLazyListState((at - 2).coerceAtLeast(0)),
                PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(entries) { i, e ->
                    Line(
                        if (e.isFolder) e.name else baseName(e.name),
                        { if (e.isFolder) app.openFolder(e.name, e.location) else app.playFrom(folder, e) },
                        note = note(app, e),
                        icon = if (e.isFolder) Icons.Folder else Icons.Movie,
                        first = i == at,
                        onFocus = { folder.focused = e.location },
                    )
                }
            }
        }
    }
}

private fun note(app: Kinora, e: Entry): String {
    val size = if (e.size > 0) size(e.size) else ""
    val at = if (!e.isFolder && app.store.resume) app.store.position(e.location) else 0
    return if (at > 0) "▶ ${formatTime(at)}   $size" else size
}

fun size(b: Long): String = if (b >= 1_000_000_000) "%.1f GB".format(b / 1e9) else "%.0f MB".format(b / 1e6)

@Composable
private fun LoginForm(app: Kinora, folder: Screen.Folder, host: String) {
    val old = remember { app.store.login(host) }
    var user by remember { mutableStateOf(old?.user.orEmpty()) }
    var password by remember { mutableStateOf("") }
    val go = { if (user.isNotBlank()) app.signIn(folder, host, Login(user.trim(), password)) }
    Column(Modifier.widthIn(max = 460.dp).verticalScroll(rememberScrollState()).imePadding(), Arrangement.spacedBy(12.dp)) {
        Txt(app.tr(if (old == null) K.SignIn else K.SignInFailed), color = if (old == null) DIM else ERROR, lines = 5)
        Field(app.tr(K.User), user, { user = it }, first = true)
        Field(app.tr(K.Password), password, { password = it }, password = true, last = true, onDone = go)
        Button(app.tr(K.Connect), go)
    }
}

@Composable
fun AddServerScreen(app: Kinora) = Page(app.tr(K.AddServer)) {
    var address by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val go = { app.addServer(address, if (user.isBlank()) null else Login(user.trim(), password)) }
    Column(Modifier.widthIn(max = 460.dp).verticalScroll(rememberScrollState()).imePadding(), Arrangement.spacedBy(12.dp)) {
        Field(app.tr(K.Address), address, { address = it }, first = true)
        Field(app.tr(K.User), user, { user = it })
        Field(app.tr(K.Password), password, { password = it }, password = true, last = true, onDone = go)
        Button(app.tr(K.Connect), go)
    }
}

@Composable
fun SettingsScreen(app: Kinora) = Page(app.tr(K.Settings)) {
    val store = app.store
    val onOff = { on: Boolean -> app.tr(if (on) K.On else K.Off) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = EDGE_Y),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Line(app.tr(K.Resume), { store.changeResume(!store.resume) }, note = onOff(store.resume), first = true) }
        item { Line(app.tr(K.SubSize), { store.changeSubScale(nextScale(store.subScale)) }, note = "${(store.subScale * 100).toInt()}%") }
        item { Line(app.tr(K.SubBack), { store.changeSubBackground(!store.subBackground) }, note = onOff(store.subBackground)) }
        if (store.recent.isNotEmpty()) {
            item { Line("${app.tr(K.Recent)}: ${app.tr(K.Clear).lowercase()}", { store.clearRecent() }, note = "${store.recent.size}") }
        }
        if (store.servers.isNotEmpty()) {
            item { Heading(app.tr(K.Network)) }
            items(store.servers, key = Server::host) { s -> Line(s.name, { store.removeServer(s.host) }, note = app.tr(K.Forget)) }
        }
        item { Heading(app.tr(K.Language)) }
        items(listOf<Lang?>(null) + Lang.entries) { l ->
            Line(
                l?.nativeName ?: "${app.tr(K.LangAuto)} (${Lang.system().nativeName})",
                { store.changeLanguage(l) },
                icon = if (store.language == l) Icons.Check else null,
            )
        }
    }
}

val SCALES = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
fun nextScale(v: Float) = SCALES.firstOrNull { it > v + 0.01f } ?: SCALES.first()
