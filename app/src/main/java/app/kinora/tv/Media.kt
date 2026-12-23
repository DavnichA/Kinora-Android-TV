package app.kinora.tv

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/** Dynamic range of a video. */
sealed class Range(val label: String) {
    data object Sdr : Range("SDR")
    data object Hdr10 : Range("HDR10")
    data object Hdr10Plus : Range("HDR10+")
    data object Hlg : Range("HLG")

    /** [profile] 5, 7, 8 …; 0 = unknown. */
    data class DolbyVision(val profile: Int) : Range("DOLBY VISION")

    val isHdr get() = this != Sdr
}

enum class Transfer { SDR, PQ, HLG }

fun detectRange(mime: String?, codecs: String?, transfer: Transfer, dynamicMetadata: Boolean): Range = when {
    mime == "video/dolby-vision" || dolbyProfile(codecs) != null -> Range.DolbyVision(dolbyProfile(codecs) ?: 0)
    transfer == Transfer.PQ && dynamicMetadata -> Range.Hdr10Plus
    transfer == Transfer.PQ -> Range.Hdr10
    transfer == Transfer.HLG -> Range.Hlg
    else -> Range.Sdr
}

/** "dvhe.08.06" -> 8 */
fun dolbyProfile(codecs: String?): Int? =
    codecs?.let { Regex("""\bdv(?:he|h1|av|a1|c1|i1)\.(\d+)""").find(it) }?.groupValues?.get(1)?.toIntOrNull()

fun codecLabel(mime: String?): String = when (mime) {
    null -> ""
    "video/avc" -> "H.264"
    "video/hevc" -> "HEVC"
    "video/dolby-vision" -> "HEVC"
    "video/av01" -> "AV1"
    "video/x-vnd.on2.vp9" -> "VP9"
    "video/x-vnd.on2.vp8" -> "VP8"
    "video/mpeg2" -> "MPEG-2"
    "video/mp4v-es" -> "MPEG-4"
    "application/x-subrip" -> "SRT"
    "text/x-ssa" -> "ASS"
    "text/vtt" -> "WebVTT"
    "application/x-quicktime-tx3g" -> "TX3G"
    "application/pgs" -> "PGS"
    "application/vobsub" -> "VobSub"
    "application/dvbsubs" -> "DVB"
    "audio/ac3" -> "Dolby Digital"
    "audio/eac3" -> "Dolby Digital+"
    "audio/eac3-joc" -> "Dolby Digital+ Atmos"
    "audio/true-hd" -> "Dolby TrueHD"
    "audio/ac4" -> "Dolby AC-4"
    "audio/vnd.dts" -> "DTS"
    "audio/vnd.dts.hd", "audio/vnd.dts.hd;profile=lbr" -> "DTS-HD"
    "audio/vnd.dts.uhd;profile=p2" -> "DTS:X"
    "audio/mp4a-latm" -> "AAC"
    "audio/mpeg", "audio/mpeg-L2" -> "MP3"
    "audio/raw" -> "PCM"
    else -> mime.substringAfter('/').removePrefix("x-").uppercase()
}

fun channelsLabel(n: Int): String = when (n) {
    1 -> "1.0"
    2 -> "2.0"
    6 -> "5.1"
    7 -> "6.1"
    8 -> "7.1"
    else -> "${n}ch"
}

/** "4K", "1080p" … judged by both dimensions so that cinema crops keep their usual name. */
fun resolutionLabel(width: Int, height: Int): String {
    val w = maxOf(width, height)
    val h = minOf(width, height)
    return when {
        h <= 0 -> ""
        w >= 7000 || h >= 4000 -> "8K"
        w >= 3400 || h >= 2000 -> "4K"
        w >= 2500 || h >= 1400 -> "1440p"
        w >= 1800 || h >= 1000 -> "1080p"
        w >= 1200 || h >= 700 -> "720p"
        else -> "${h}p"
    }
}

fun formatTime(ms: Long): String {
    val s = maxOf(ms, 0) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** Containers that the Android player can open. */
private val VIDEO_EXT = setOf(
    "mkv", "mp4", "m4v", "mov", "webm", "avi", "ts", "m2ts", "mts", "mpg", "mpeg", "vob", "flv", "f4v", "3gp", "3g2",
)
private val SUB_MIME = mapOf(
    "srt" to "application/x-subrip",
    "ass" to "text/x-ssa",
    "ssa" to "text/x-ssa",
    "vtt" to "text/vtt",
)

private fun ext(name: String) = name.substringAfterLast('.', "").lowercase()
fun isVideo(name: String) = ext(name) in VIDEO_EXT
fun isSubtitle(name: String) = ext(name) in SUB_MIME
fun subtitleMime(name: String) = SUB_MIME.getValue(ext(name))
fun baseName(name: String) = if (isVideo(name) || isSubtitle(name)) name.substringBeforeLast('.') else name

/**
 * What the name of a subtitle file adds to the name of the video: "" for "Film.srt", "ru" for "Film.ru.srt",
 * null if the file belongs to another video.
 */
fun subtitleSuffix(video: String, subtitle: String): String? {
    val v = baseName(video)
    val s = baseName(subtitle)
    if (!s.startsWith(v, ignoreCase = true)) return null
    val rest = s.substring(v.length)
    return if (rest.isEmpty() || !rest[0].isLetterOrDigit()) rest.trim('.', '_', '-', ' ', '[', ']', '(', ')') else null
}

/** Compares names so that "Episode 2" comes before "Episode 10". */
val naturalOrder: Comparator<String> = Comparator { a, b ->
    val x = NUMBER_OR_TEXT.findAll(a.lowercase()).map { it.value }.toList()
    val y = NUMBER_OR_TEXT.findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(x.size, y.size)) {
        val dx = x[i][0] in '0'..'9'
        val dy = y[i][0] in '0'..'9'
        val c = when {
            dx && dy -> x[i].toBigInteger().compareTo(y[i].toBigInteger())
            dx != dy -> if (dx) -1 else 1
            else -> x[i].compareTo(y[i])
        }
        if (c != 0) return@Comparator c
    }
    if (x.size != y.size) x.size - y.size else a.compareTo(b)
}
private val NUMBER_OR_TEXT = Regex("[0-9]+|[^0-9]+")

/** Decodes a subtitle file: UTF-8, UTF-16 with a mark, otherwise the usual old encoding of [lang]. */
fun decodeText(bytes: ByteArray, lang: Lang): String {
    fun starts(vararg b: Int) = bytes.size >= b.size && b.indices.all { bytes[it] == b[it].toByte() }
    return when {
        starts(0xEF, 0xBB, 0xBF) -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        starts(0xFF, 0xFE) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        starts(0xFE, 0xFF) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        else -> try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            val name = when (lang) {
                Lang.RU, Lang.UK -> "windows-1251"
                Lang.ZH -> "GB18030"
                Lang.JA -> "Shift_JIS"
                else -> "windows-1252"
            }
            String(bytes, Charset.forName(name))
        }
    }
}
