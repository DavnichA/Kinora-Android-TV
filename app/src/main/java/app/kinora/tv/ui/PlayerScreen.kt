package app.kinora.tv.ui

import android.graphics.Color as AndroidColor
import android.view.KeyEvent
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import app.kinora.tv.K
import app.kinora.tv.Kinora
import app.kinora.tv.Player
import app.kinora.tv.R
import app.kinora.tv.Range
import app.kinora.tv.Track
import app.kinora.tv.baseName
import app.kinora.tv.files.Files
import app.kinora.tv.formatTime
import app.kinora.tv.resolutionLabel
import kotlinx.coroutines.delay

private enum class Panel(val icon: ImageVector, val title: K) {
    Subtitles(Icons.Subtitles, K.Subtitles),
    Audio(Icons.Audio, K.AudioTrack),
    Picture(Icons.Tune, K.Picture),
    Playlist(Icons.List, K.Playlist),
    Info(Icons.Info, K.Info),
}

private const val HIDE_AFTER = 4000L
private const val STEP = 10_000L
private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** Holding the button rewinds faster and faster. */
private fun step(repeat: Int) = when {
    repeat > 30 -> 60_000L
    repeat > 10 -> 30_000L
    else -> STEP
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(app: Kinora) {
    val p = app.player
    var controls by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    /** The button that gets the focus when the controls appear. */
    var button by remember { mutableStateOf<Panel?>(null) }
    var resize by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var activity by remember { mutableIntStateOf(0) }
    val root = remember { FocusRequester() }

    fun showControls() {
        button = null
        controls = true
    }

    LaunchedEffect(controls, activity, p.playing) {
        if (controls && p.playing) {
            delay(HIDE_AFTER)
            controls = false
        }
    }
    // without controls the screen itself listens to the remote
    LaunchedEffect(controls, panel) { if (!controls && panel == null) root.requestFocus() }
    fun back() {
        if (panel != null) {
            button = panel
            panel = null
            controls = true
        } else if (controls && p.playing) {
            controls = false
        } else {
            app.back()
        }
    }
    BackHandler { back() }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onPreviewKeyEvent { event ->
                val e = event.nativeKeyEvent
                activity++
                // Compose would first use this button to take the focus away from the chosen control
                if (e.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (e.action == KeyEvent.ACTION_UP) back()
                    return@onPreviewKeyEvent true
                }
                mediaKey(app, e) { panel = it; controls = false }
            }
            .onKeyEvent { event ->
                val e = event.nativeKeyEvent
                if (controls || panel != null) return@onKeyEvent false
                val down = e.action == KeyEvent.ACTION_DOWN
                when (e.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> if (down) p.seekBy(-step(e.repeatCount))
                    KeyEvent.KEYCODE_DPAD_RIGHT -> if (down) p.seekBy(step(e.repeatCount))
                    // on release: otherwise the release would press the button that has just appeared
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_SPACE -> if (!down) {
                        p.togglePlay()
                        showControls()
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> if (down) showControls()
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusRequester(root).focusable(),
    ) {
        val scale = app.store.subScale
        val background = app.store.subBackground
        val raised = panel == null && (controls || p.seekTarget != null)
        AndroidView(
            { LayoutInflater.from(it).inflate(R.layout.player, null) as PlayerView },
            Modifier.fillMaxSize(),
            onRelease = { it.player = null },
            update = { v ->
                v.player = p.exo
                v.keepScreenOn = p.playing || p.buffering
                v.resizeMode = resize
                v.subtitleView?.run {
                    setBottomPaddingFraction(if (raised) 0.26f else SubtitleView.DEFAULT_BOTTOM_PADDING_FRACTION)
                    setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * scale)
                    setStyle(
                        CaptionStyleCompat(
                            AndroidColor.WHITE, if (background) 0xB0000000.toInt() else AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE, AndroidColor.BLACK, null,
                        ),
                    )
                }
            },
        )

        if (p.buffering && p.error == null) Box(Modifier.align(Alignment.Center)) { Txt(app.tr(K.Connecting), color = DIM, size = 18) }
        val message = p.error ?: p.warning
        if (message != null) {
            Box(Modifier.align(Alignment.Center).widthIn(max = 640.dp).clip(RoundedCornerShape(16.dp)).background(PANEL).padding(24.dp)) {
                Txt(message, color = ERROR, size = 18, lines = 5)
            }
        }
        if (controls && panel == null) Header(app, p)
        if ((controls || p.seekTarget != null) && panel == null) {
            Controls(app, p, controls, button) { panel = it; controls = false }
        }
        panel?.let { SidePanel(app, p, it, resize) { r -> resize = r } }
    }
}

/** Buttons that work in any state. Returns whether the key was one of them. */
private fun mediaKey(app: Kinora, e: KeyEvent, open: (Panel) -> Unit): Boolean {
    val p = app.player
    val action: () -> Unit = when (e.keyCode) {
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> p::togglePlay
        KeyEvent.KEYCODE_MEDIA_PLAY -> p::resume
        KeyEvent.KEYCODE_MEDIA_PAUSE -> p::pause
        KeyEvent.KEYCODE_MEDIA_STOP -> ({ app.back() })
        KeyEvent.KEYCODE_MEDIA_NEXT -> ({ p.step(1) })
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> ({ p.step(-1) })
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD -> ({ p.seekBy(step(e.repeatCount)) })
        KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD -> ({ p.seekBy(-step(e.repeatCount)) })
        KeyEvent.KEYCODE_CAPTIONS -> ({ open(Panel.Subtitles) })
        KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> ({ open(Panel.Audio) })
        KeyEvent.KEYCODE_INFO -> ({ open(Panel.Info) })
        KeyEvent.KEYCODE_MENU -> ({ open(Panel.Picture) })
        else -> return false
    }
    val seeks = e.keyCode in setOf(
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_REWIND,
        KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD, KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD,
    )
    if (e.action == KeyEvent.ACTION_DOWN && (e.repeatCount == 0 || seeks)) action()
    return true
}

private val shade = Color.Black.copy(alpha = 0.75f)

@Composable
private fun BoxScope.Header(app: Kinora, p: Player) {
    Row(
        Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(shade, Color.Transparent)))
            .padding(horizontal = EDGE_X).padding(top = EDGE_Y, bottom = 36.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Txt(baseName(p.current?.name.orEmpty()), Modifier.weight(1f), size = 20, bold = true)
        val i = p.info
        if (i.codec.isEmpty()) return@Row
        Badge(i.audio)
        Badge(i.codec)
        Badge(resolutionLabel(i.width, i.height))
        Badge(i.range.label, rangeColors(i.range), dark = i.range.isHdr && i.range !is Range.DolbyVision)
    }
}

private fun rangeColors(r: Range): Pair<Color, Color>? = when (r) {
    is Range.DolbyVision -> Color(124, 92, 255) to Color(226, 84, 190)
    Range.Hdr10Plus -> Color(255, 214, 92) to Color(255, 122, 72)
    Range.Hdr10 -> Color(255, 206, 84) to Color(255, 160, 64)
    Range.Hlg -> Color(110, 226, 190) to Color(64, 176, 240)
    Range.Sdr -> null
}

@Composable
private fun BoxScope.Controls(app: Kinora, p: Player, buttons: Boolean, focused: Panel?, open: (Panel) -> Unit) {
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, shade)))
            .padding(horizontal = EDGE_X).padding(top = 48.dp, bottom = EDGE_Y),
    ) {
        SeekBar(p, buttons)
        if (!buttons) return@Column
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Spaced(10.dp) {
                if (p.has(-1)) Round(Icons.Previous, app.tr(K.Previous)) { p.step(-1) }
                Round(if (p.playing) Icons.Pause else Icons.Play, app.tr(K.PlayPause), first = focused == null) { p.togglePlay() }
                if (p.has(1)) Round(Icons.Next, app.tr(K.NextItem)) { p.step(1) }
            }
            Spacer(Modifier.weight(1f))
            if (p.speed != 1f) Txt("${p.speed}×", Modifier.padding(end = 14.dp), color = ACCENT)
            Spaced(10.dp) {
                for (it in Panel.entries) {
                    if (it == Panel.Playlist && p.queue.size < 2) continue
                    Round(it.icon, app.tr(it.title), first = focused == it, atEdge = it == Panel.Info) { open(it) }
                }
            }
        }
    }
}

/** A round button; its name appears below while it is chosen. */
@Composable
private fun Round(icon: ImageVector, name: String, first: Boolean = false, atEdge: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.onFocusChanged { focused = it.hasFocus }, horizontalAlignment = Alignment.CenterHorizontally) {
        Pick(onClick, Modifier.size(48.dp), first, radius = 24.dp, fill = Color(18, 20, 27, 190), grow = 1.1f) {
            Box(Modifier.align(Alignment.Center)) { Icon(icon) }
        }
        Box(Modifier.width(48.dp).height(22.dp).padding(top = 5.dp), Alignment.TopCenter) {
            if (focused) Label(name, atEdge)
        }
    }
}

/** Text that may be wider than its place. */
@Composable
private fun Label(text: String, atEdge: Boolean) = Layout({ Txt(text, size = 12) }) { items, limits ->
    val t = items[0].measure(Constraints())
    layout(limits.minWidth, t.height) { t.place((limits.maxWidth - t.width) / (if (atEdge) 1 else 2), 0) }
}

@Composable
private fun SeekBar(p: Player, active: Boolean) {
    var focused by remember { mutableStateOf(false) }
    val at = p.seekTarget ?: p.position
    val part = if (p.duration > 0) (at.toFloat() / p.duration).coerceIn(0f, 1f) else 0f
    val bar = Modifier.onFocusChanged { focused = it.isFocused }
        .onKeyEvent { event ->
            val e = event.nativeKeyEvent
            val way = when (e.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) p.togglePlay()
                    return@onKeyEvent true
                }
                else -> return@onKeyEvent false
            }
            if (e.action == KeyEvent.ACTION_DOWN) p.seekBy(way * step(e.repeatCount))
            true
        }
        .focusable(active)
    Row(verticalAlignment = Alignment.CenterVertically) {
        val bright = focused || p.seekTarget != null
        Txt(formatTime(at), Modifier.width(72.dp), bold = bright)
        BoxWithConstraints(bar.weight(1f).height(28.dp), Alignment.CenterStart) {
            val h = if (bright) 8.dp else 4.dp
            Box(Modifier.fillMaxWidth().height(h).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
            Box(Modifier.fillMaxWidth(part).height(h).clip(CircleShape).background(ACCENT))
            if (bright) Box(Modifier.offset(x = (maxWidth - 18.dp) * part).size(18.dp).clip(CircleShape).background(Color.White))
        }
        Box(Modifier.width(84.dp), Alignment.CenterEnd) { Txt("-" + formatTime(p.duration - at), color = DIM) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun BoxScope.SidePanel(app: Kinora, p: Player, panel: Panel, resize: Int, onResize: (Int) -> Unit) {
    Column(
        Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(400.dp).background(PANEL).padding(horizontal = 16.dp).padding(top = EDGE_Y),
    ) {
        Txt(app.tr(panel.title), Modifier.padding(start = 8.dp, bottom = 10.dp), size = 20, bold = true)
        val list = rememberLazyListState(if (panel == Panel.Playlist) maxOf(p.index - 2, 0) else 0)
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(8.dp, 8.dp, 8.dp, EDGE_Y), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (panel) {
                Panel.Audio -> {
                    if (p.audioTracks.isEmpty()) item { Choice(app.tr(K.Off), true, true) {} }
                    tracks(p.audioTracks, p, p.audioTracks.indexOfFirst { it.selected }.coerceAtLeast(0))
                }
                Panel.Subtitles -> {
                    val on = p.subTracks.indexOfFirst { it.selected }
                    item { Choice(app.tr(K.Off), on < 0, on < 0) { p.subtitlesOff() } }
                    tracks(p.subTracks, p, on)
                    item { Heading(app.tr(K.SubSize)) }
                    items(SCALES) { s -> Choice("${(s * 100).toInt()}%", app.store.subScale == s) { app.store.changeSubScale(s) } }
                }
                Panel.Picture -> {
                    item { Heading(app.tr(K.Aspect)) }
                    val modes = listOf(
                        K.Fit to AspectRatioFrameLayout.RESIZE_MODE_FIT,
                        K.Zoom to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                        K.Stretch to AspectRatioFrameLayout.RESIZE_MODE_FILL,
                    )
                    items(modes) { (name, mode) -> Choice(app.tr(name), resize == mode, resize == mode) { onResize(mode) } }
                    item { Heading(app.tr(K.Speed)) }
                    items(SPEEDS) { s -> Choice("$s×", p.speed == s) { p.changeSpeed(s) } }
                }
                Panel.Playlist -> itemsIndexed(p.queue) { i, e -> Choice(baseName(e.name), i == p.index, i == p.index) { p.load(i) } }
                Panel.Info -> itemsIndexed(facts(app, p)) { i, (name, value) -> Fact(name, value, i == 0) }
            }
        }
    }
}

private fun LazyListScope.tracks(list: List<Track>, p: Player, first: Int) =
    itemsIndexed(list) { i, t -> Choice(t.title.ifEmpty { "${i + 1}" }, t.selected, i == first, !t.supported) { p.select(t) } }

@Composable
private fun Choice(title: String, on: Boolean, first: Boolean = false, dim: Boolean = false, onClick: () -> Unit) {
    // the focus goes to the chosen line once, when the panel opens, not each time another line is chosen
    val start = remember { first }
    Line(title, onClick, icon = if (on) Icons.Check else null, first = start, dim = dim)
}

private fun facts(app: Kinora, p: Player): List<Pair<String, String>> {
    val i = p.info
    val item = p.current ?: return emptyList()
    val range = (i.range as? Range.DolbyVision)?.takeIf { it.profile > 0 }?.let { "Dolby Vision, ${app.tr(K.Profile)} ${it.profile}" } ?: i.range.label
    val output = if (!i.range.isHdr || p.displayShows(i.range)) i.range.label else app.tr(K.OutputTone)
    // names of the decoders that come with Android itself, not with the chip
    val software = listOf("OMX.google.", "c2.android.", "c2.google.").any { p.decoder.startsWith(it) }
    val address = if (item.location.startsWith("file:") || item.location.startsWith("smb:")) Files.decode(item.location).removePrefix("file://") else item.location
    return listOf(
        app.tr(K.DynamicRange) to range,
        app.tr(K.Output) to output,
        app.tr(K.Resolution) to if (i.width > 0) "${i.width}×${i.height}" else "",
        app.tr(K.FrameRate) to if (i.fps > 0) "%.3f".format(i.fps).trimEnd('0').trimEnd('.', ',') else "",
        app.tr(K.VideoCodec) to if (i.bits > 0) "${i.codec}, ${i.bits} ${app.tr(K.Bit)}" else i.codec,
        app.tr(K.Color) to i.color,
        app.tr(K.Peak) to if (i.peak > 0) "${i.peak} ${app.tr(K.Nits)}" else "",
        app.tr(K.Decoder) to if (p.decoder.isEmpty()) "" else app.tr(if (software) K.Software else K.Hardware),
        app.tr(K.AudioTrack) to i.audio,
        app.tr(K.FileSize) to if (item.size > 0) size(item.size) else "",
        app.tr(K.Location) to address,
    ).filter { it.second.isNotEmpty() }
}

/** Can be focused, so that the remote scrolls the list. */
@Composable
private fun Fact(name: String, value: String, first: Boolean) {
    val requester = remember { FocusRequester() }
    if (first) LaunchedEffect(Unit) { requester.requestFocus() }
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (focused) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .focusRequester(requester).onFocusChanged { focused = it.isFocused }.focusable().padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Txt(name, size = 13, color = DIM)
        Txt(value, lines = 5)
    }
}
