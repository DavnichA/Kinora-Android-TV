package app.kinora.tv

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player.Listener
import androidx.media3.common.Player.STATE_BUFFERING
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.kinora.tv.files.Entry
import app.kinora.tv.files.MediaDataFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class Track(val title: String, val selected: Boolean, val supported: Boolean, internal val group: Tracks.Group)

/** Everything the info panel and the badges show. */
data class VideoInfo(
    val range: Range = Range.Sdr,
    val width: Int = 0,
    val height: Int = 0,
    val fps: Float = 0f,
    val bits: Int = 0,
    val codec: String = "",
    val color: String = "",
    val peak: Int = 0,
    val audio: String = "",
)

/** Plays a queue of videos with the system's hardware decoders, which is also what makes HDR and Dolby Vision work. */
@androidx.annotation.OptIn(UnstableApi::class)
class Player(
    private val context: Context,
    private val store: Store,
    private val scope: CoroutineScope,
    private val lang: () -> Lang,
    private val onFinished: () -> Unit,
) {
    private val data = MediaDataFactory(context)
    var exo by mutableStateOf<ExoPlayer?>(null)
        private set

    var queue by mutableStateOf<List<Entry>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set
    private var folder: String? = null
    private var subtitles: List<Entry> = emptyList()

    var position by mutableLongStateOf(0)
        private set
    var duration by mutableLongStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var warning by mutableStateOf<String?>(null)
        private set
    var audioTracks by mutableStateOf<List<Track>>(emptyList())
        private set
    var subTracks by mutableStateOf<List<Track>>(emptyList())
        private set
    var info by mutableStateOf(VideoInfo())
        private set
    var decoder by mutableStateOf("")
        private set
    var speed by mutableFloatStateOf(1f)
        private set

    /** Where the user is rewinding to, before the jump happens. */
    var seekTarget by mutableStateOf<Long?>(null)
        private set

    val current get() = queue.getOrNull(index)

    /** Chosen by hand; kept for the next episodes. null = the file decides, [OFF] = no subtitles. */
    private var audioChoice: Choice? = null
    private var subChoice: Choice? = null
    private var choicesApplied = false

    private data class Choice(val lang: String?, val label: String?)

    private var loading: Job? = null
    private var seeking: Job? = null
    private var ticker: Job? = null
    @Volatile private var dynamicMetadata = false
    /** What the decoder found in the video itself, for files without colour information. */
    @Volatile private var decodedFormat: MediaFormat? = null

    fun play(queue: List<Entry>, index: Int, subtitles: List<Entry>, folder: String?) {
        this.queue = queue
        this.subtitles = subtitles
        this.folder = folder
        audioChoice = null
        subChoice = null
        speed = 1f
        load(index)
    }

    fun has(delta: Int) = index + delta in queue.indices

    fun step(delta: Int) {
        if (has(delta)) load(index + delta)
    }

    fun load(i: Int) {
        savePosition()
        loading?.cancel()
        seeking?.cancel()
        val item = queue[i]
        index = i
        seekTarget = null
        error = null
        warning = null
        info = VideoInfo()
        decoder = ""
        dynamicMetadata = false
        decodedFormat = null
        audioTracks = emptyList()
        subTracks = emptyList()
        choicesApplied = false
        duration = 0
        buffering = true
        position = if (store.resume) store.position(item.location) else 0
        val start = position
        val player = exo ?: create()
        player.stop()
        player.clearMediaItems()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
        store.addRecent(Recent(item.name, item.location, folder))
        loading = scope.launch {
            val subs = withContext(Dispatchers.IO) { externalSubtitles(item) }
            player.setMediaItem(
                MediaItem.Builder().setUri(item.location).setSubtitleConfigurations(subs).build(),
                start,
            )
            player.prepare()
            player.play()
        }
    }

    private fun create(): ExoPlayer {
        // The device decodes what it can, FFmpeg decodes the remaining sound formats.
        val renderers = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        val player = ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(data))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(listener)
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long,
            ) {
                decoder = decoderName
            }
        })
        player.setVideoFrameMetadataListener { _, _, _, format ->
            if (format != null && format !== decodedFormat) {
                decodedFormat = format
                if (hasHdr10Plus(format)) dynamicMetadata = true
                scope.launch { exo?.let(::readInfo) }
            }
        }
        ticker = scope.launch {
            var n = 0
            while (true) {
                if (loading?.isActive != true) {
                    position = player.currentPosition
                    duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0
                }
                if (++n % 40 == 0 && playing) savePosition()
                delay(250)
            }
        }
        exo = player
        return player
    }

    private val listener = object : Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playing = isPlaying
            if (!isPlaying) savePosition()
        }

        override fun onPlaybackStateChanged(state: Int) {
            buffering = state == STATE_BUFFERING
            if (state == STATE_ENDED) {
                current?.let { store.rememberPosition(it.location, 0, 0) }
                if (has(1)) load(index + 1) else onFinished()
            }
        }

        override fun onPlayerError(e: PlaybackException) {
            buffering = false
            val beyond = exo?.currentTracks?.run { containsType(C.TRACK_TYPE_VIDEO) && !isTypeSupported(C.TRACK_TYPE_VIDEO) } == true
            val why = when (e.errorCode) {
                PlaybackException.ERROR_CODE_DECODING_FAILED if beyond -> K.NoVideoDecoder.text(lang())
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES -> K.NoVideoDecoder.text(lang())
                else -> e.cause?.message ?: e.errorCodeName
            }
            error = "${K.ErrPlay.text(lang())}: $why"
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (tracks.isEmpty) return
            if (!choicesApplied) {
                choicesApplied = true
                applyChoices(tracks)
            }
            audioTracks = rows(tracks, C.TRACK_TYPE_AUDIO)
            subTracks = rows(tracks, C.TRACK_TYPE_TEXT)
            exo?.let(::readInfo)
            warning = when {
                tracks.containsType(C.TRACK_TYPE_VIDEO) && !tracks.isTypeSupported(C.TRACK_TYPE_VIDEO, true) -> K.NoVideoDecoder.text(lang())
                tracks.containsType(C.TRACK_TYPE_AUDIO) && !tracks.isTypeSupported(C.TRACK_TYPE_AUDIO, true) -> K.NoAudioDecoder.text(lang())
                else -> null
            }
        }
    }

    private fun rows(tracks: Tracks, type: Int) = tracks.groups.filter { it.type == type }.map {
        Track(describe(it.getTrackFormat(0)), it.isSelected, it.isTrackSupported(0), it)
    }

    private fun describe(f: Format): String = listOfNotNull(
        f.language?.takeIf { it != C.LANGUAGE_UNDETERMINED }?.uppercase(),
        f.label,
        codecLabel(mime(f)).ifEmpty { null },
        f.channelCount.takeIf { it > 0 }?.let(::channelsLabel),
    ).joinToString(" · ")

    /** Subtitles are converted while loading, their original type moves to another field. */
    private fun mime(f: Format) = if (f.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) f.codecs else f.sampleMimeType

    private fun readInfo(p: ExoPlayer) {
        val v = p.videoFormat ?: p.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO }?.getTrackFormat(0) ?: return
        val color = v.colorInfo
        // the constants of Media3 are the same as those of MediaFormat
        fun decoded(key: String) = decodedFormat?.run { if (containsKey(key)) getInteger(key) else null }
        val transfer = when (color?.colorTransfer?.takeIf { it != Format.NO_VALUE } ?: decoded("color-transfer")) {
            C.COLOR_TRANSFER_ST2084 -> Transfer.PQ
            C.COLOR_TRANSFER_HLG -> Transfer.HLG
            else -> Transfer.SDR
        }
        val space = when (color?.colorSpace?.takeIf { it != Format.NO_VALUE } ?: decoded("color-standard")) {
            C.COLOR_SPACE_BT2020 -> "BT.2020"
            C.COLOR_SPACE_BT709 -> "BT.709"
            C.COLOR_SPACE_BT601 -> "BT.601"
            else -> null
        }
        val sound = p.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }?.getTrackFormat(0)
        info = VideoInfo(
            range = detectRange(v.sampleMimeType, v.codecs, transfer, dynamicMetadata),
            width = v.width.coerceAtLeast(0),
            height = v.height.coerceAtLeast(0),
            fps = v.frameRate.coerceAtLeast(0f),
            bits = color?.lumaBitdepth?.coerceAtLeast(0) ?: 0,
            codec = codecLabel(v.sampleMimeType),
            color = listOfNotNull(space, if (transfer == Transfer.SDR) null else transfer.name).joinToString(" · "),
            peak = color?.hdrStaticInfo?.let(::peakBrightness) ?: 0,
            audio = sound?.let { listOf(codecLabel(it.sampleMimeType), channelsLabel(it.channelCount)).joinToString(" ") }.orEmpty(),
        )
    }

    fun select(track: Track) {
        val f = track.group.getTrackFormat(0)
        val choice = Choice(f.language, f.label)
        if (track.group.type == C.TRACK_TYPE_AUDIO) audioChoice = choice else subChoice = choice
        exo?.let { override(it, track.group) }
    }

    fun subtitlesOff() {
        subChoice = OFF
        exo?.let { it.trackSelectionParameters = it.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build() }
    }

    private fun override(p: ExoPlayer, g: Tracks.Group) {
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(g.type, false)
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0))
            .build()
    }

    private fun applyChoices(tracks: Tracks) {
        val p = exo ?: return
        for ((type, choice) in listOf(C.TRACK_TYPE_AUDIO to audioChoice, C.TRACK_TYPE_TEXT to subChoice)) {
            if (choice == null) continue
            if (choice == OFF) {
                subtitlesOff()
                continue
            }
            val groups = tracks.groups.filter { it.type == type && it.isTrackSupported(0) }
            val same = groups.firstOrNull { it.getTrackFormat(0).run { language == choice.lang && label == choice.label } }
                ?: groups.firstOrNull { choice.lang != null && it.getTrackFormat(0).language == choice.lang }
            same?.let { override(p, it) }
        }
    }

    fun togglePlay() {
        val p = exo ?: return
        if (error != null) return load(index) // try again
        if (p.playWhenReady) p.pause() else resume()
    }

    fun pause() = exo?.pause() ?: Unit

    fun resume() {
        exo?.play()
    }

    /** Collects quick presses into one jump. */
    fun seekBy(ms: Long) {
        if (duration <= 0) return
        val target = ((seekTarget ?: position) + ms).coerceIn(0, maxOf(duration - 1000, 0))
        seekTarget = target
        seeking?.cancel()
        seeking = scope.launch {
            delay(450)
            exo?.seekTo(target)
            position = target
            seekTarget = null
        }
    }

    fun changeSpeed(v: Float) {
        speed = v
        exo?.setPlaybackSpeed(v)
    }

    /** The app went to the background: frees the decoder, which a TV often has only one of. */
    fun suspendPlayback() {
        loading?.cancel()
        savePosition()
        exo?.run {
            pause()
            stop()
        }
    }

    fun wake() {
        val p = exo ?: return
        if (p.mediaItemCount > 0) p.prepare() else load(index)
    }

    fun close() {
        savePosition()
        listOf(loading, seeking, ticker).forEach { it?.cancel() }
        exo?.release()
        exo = null
        queue = emptyList()
        playing = false
    }

    private fun savePosition() {
        val p = exo ?: return
        val item = current ?: return
        if (loading?.isActive == true || p.mediaItemCount == 0 || p.duration == C.TIME_UNSET) return
        store.rememberPosition(item.location, p.currentPosition, p.duration)
    }

    /** Subtitle files next to the video, converted to UTF-8: old ones are often in national encodings. */
    private fun externalSubtitles(video: Entry): List<MediaItem.SubtitleConfiguration> {
        val dir = File(context.cacheDir, "subtitles")
        dir.deleteRecursively()
        dir.mkdirs()
        return subtitles.mapIndexedNotNull { i, sub ->
            val suffix = subtitleSuffix(video.name, sub.name) ?: return@mapIndexedNotNull null
            if (sub.size > 10_000_000) return@mapIndexedNotNull null
            runCatching {
                val source = data.createDataSource()
                val bytes = try {
                    source.open(DataSpec(Uri.parse(sub.location)))
                    DataSourceUtil.readToEnd(source)
                } finally {
                    source.close()
                }
                val file = File(dir, "$i")
                file.writeText(decodeText(bytes, lang()))
                val code = suffix.split('.', '_', '-', ' ').firstOrNull { it.length in 2..3 && it.all(Char::isLetter) }
                MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(file))
                    .setMimeType(subtitleMime(sub.name))
                    .setLanguage(code)
                    .setLabel(if (suffix.isEmpty()) sub.name else suffix.takeIf { it != code })
                    .setSelectionFlags(if (suffix.isEmpty()) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }.getOrNull()
        }
    }

    /** Whether the TV itself shows this dynamic range; otherwise the device converts the picture. */
    fun displayShows(range: Range): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY) ?: return false
        @Suppress("DEPRECATION")
        val types = display.hdrCapabilities?.supportedHdrTypes ?: return false
        return when (range) {
            Range.Sdr -> true
            Range.Hdr10 -> Display.HdrCapabilities.HDR_TYPE_HDR10 in types
            // without its own mode HDR10+ is still HDR10
            Range.Hdr10Plus -> Display.HdrCapabilities.HDR_TYPE_HDR10 in types
            Range.Hlg -> Display.HdrCapabilities.HDR_TYPE_HLG in types
            is Range.DolbyVision -> Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION in types
        }
    }

    private companion object {
        val OFF = Choice("off", "off")
    }
}

/** Some decoders always have this key, so its contents are checked: HDR10+ data starts with the country code 0xB5. */
private fun hasHdr10Plus(format: MediaFormat): Boolean {
    if (Build.VERSION.SDK_INT < 29) return false
    val data = format.getByteBuffer(MediaFormat.KEY_HDR10_PLUS_INFO) ?: return false
    return data.remaining() > 1 && data.get(data.position()) == 0xB5.toByte()
}

/** Mastering display peak, nits, from CTA-861.3 static metadata (type 1, little endian). */
internal fun peakBrightness(info: ByteArray): Int =
    if (info.size < 19) 0 else (info[17].toInt() and 0xFF) or ((info[18].toInt() and 0xFF) shl 8)
