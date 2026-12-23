package app.kinora.tv

import app.kinora.tv.files.Dlna
import app.kinora.tv.files.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTest {
    @Test fun textsAreComplete() {
        assertTrue(K.complete)
        assertEquals("Недавние", K.Recent.text(Lang.RU))
        assertEquals(Lang.ZH, Lang.of("zh_Hans_CN"))
        assertNull(Lang.of("xx"))
    }

    @Test fun ranges() {
        assertEquals(Range.DolbyVision(8), detectRange("video/dolby-vision", "dvhe.08.06", Transfer.PQ, false))
        assertEquals(Range.DolbyVision(5), detectRange("video/dolby-vision", "dvh1.05.06", Transfer.SDR, false))
        assertEquals(Range.Hdr10, detectRange("video/hevc", "hvc1.2.4.L153", Transfer.PQ, false))
        assertEquals(Range.Hdr10Plus, detectRange("video/hevc", null, Transfer.PQ, true))
        assertEquals(Range.Hlg, detectRange("video/hevc", null, Transfer.HLG, false))
        assertEquals(Range.Sdr, detectRange("video/avc", null, Transfer.SDR, false))
    }

    @Test fun labels() {
        assertEquals("4K", resolutionLabel(3840, 1600))
        assertEquals("1080p", resolutionLabel(1920, 800))
        assertEquals("576p", resolutionLabel(720, 576))
        assertEquals("1:02:03", formatTime(3_723_000))
        assertEquals("0:05", formatTime(5_400))
    }

    @Test fun natural() {
        val names = listOf("Episode 10", "episode 2", "Episode 1", "10", "9")
        assertEquals(listOf("9", "10", "Episode 1", "episode 2", "Episode 10"), names.sortedWith(naturalOrder))
    }

    @Test fun subtitleNames() {
        assertEquals("", subtitleSuffix("Film.mkv", "Film.srt"))
        assertEquals("ru", subtitleSuffix("Film.mkv", "film.ru.srt"))
        assertNull(subtitleSuffix("Film.mkv", "Film2.srt"))
        assertNull(subtitleSuffix("Episode 10.mkv", "Episode 1.srt"))
    }

    @Test fun subtitleEncodings() {
        assertEquals("Привет", decodeText("Привет".toByteArray(), Lang.EN))
        assertEquals("Привет", decodeText("Привет".toByteArray(charset("windows-1251")), Lang.RU))
        assertEquals("Hi", decodeText(byteArrayOf(-1, -2, 72, 0, 105, 0), Lang.EN))
    }

    @Test fun locations() {
        val file = Files.child("smb://nas/Films/", "50% + #1?.mkv")
        assertEquals("smb://nas/Films/50%25%20%2B%20%231%3F.mkv", file)
        assertEquals("smb://nas/Films", Files.parent(file))
        assertEquals("50% + #1?.mkv", Files.decode(file.substringAfterLast('/')))
        assertEquals("file:///storage/A%20B", Files.ofPath("/storage/A B"))
        assertNull(Files.parent("http://nas/1.mkv"))
    }

    @Test fun dlna() {
        val device = """<root xmlns="urn:schemas-upnp-org:device-1-0"><device><friendlyName>NAS</friendlyName><serviceList>
            <service><serviceType>urn:schemas-upnp-org:service:ConnectionManager:1</serviceType><controlURL>/cm</controlURL></service>
            <service><serviceType>urn:schemas-upnp-org:service:ContentDirectory:1</serviceType><controlURL>/ctl/cd</controlURL></service>
            </serviceList></device></root>"""
        val server = Dlna.parseDevice("http://10.0.0.2:8200/rootDesc.xml", device.toByteArray())!!
        assertEquals("NAS", server.name)
        assertEquals("dlna:http://10.0.0.2:8200/ctl/cd 0", server.location)
        val items = Dlna.parseItems("http://10.0.0.2:8200/ctl/cd", """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/">
            <container id="64${'$'}1" parentID="0"><dc:title>Films &amp; more</dc:title></container>
            <item id="1"><dc:title>Film</dc:title><res protocolInfo="http-get:*:image/jpeg:*">http://10.0.0.2/1.jpg</res><res size="123" protocolInfo="http-get:*:video/x-matroska:*">http://10.0.0.2/1.mkv</res></item>
            <item id="2"><dc:title>Song</dc:title><res protocolInfo="http-get:*:audio/mpeg:*">http://10.0.0.2/2.mp3</res></item></DIDL-Lite>""")
        assertEquals(listOf("Films & more", "Film"), items.map { it.name })
        assertEquals("dlna:http://10.0.0.2:8200/ctl/cd 64${'$'}1", items[0].location)
        assertEquals("http://10.0.0.2/1.mkv", items[1].location)
    }
}
