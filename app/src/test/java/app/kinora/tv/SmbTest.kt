package app.kinora.tv

import app.kinora.tv.files.Files
import app.kinora.tv.files.Login
import app.kinora.tv.files.Smb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Reads a real shared folder. Runs only when told where it is:
 * `KINORA_SMB=smb://host/share/folder KINORA_SMB_USER=… KINORA_SMB_PASSWORD=… ./gradlew testDebugUnitTest --rerun`
 */
class SmbTest {
    @Test fun readsSharedFolder() {
        val folder = System.getenv("KINORA_SMB")
        assumeTrue(folder != null)
        Smb.logins = { System.getenv("KINORA_SMB_USER")?.let { u -> Login(u, System.getenv("KINORA_SMB_PASSWORD").orEmpty()) } }

        println("shares: " + runCatching { Files.list("smb://${Smb.host(folder!!)}/").map { it.name } }.onFailure { it.printStackTrace(System.out) })
        val entries = Files.list(folder!!)
        println("folder: " + entries.map { it.name to it.size })
        val file = entries.filter { !it.isFolder }.maxBy { it.size }

        val began = System.nanoTime()
        Smb.Reader(file.location).use { r ->
            assertEquals(file.size, r.length)
            val b = ByteArray(65536)
            var at = 0L
            val sum = java.util.zip.CRC32()
            while (true) {
                val n = r.read(at, b, 0, b.size)
                if (n < 0) break
                assertTrue(n > 0)
                at += n
                sum.update(b, 0, n)
            }
            assertEquals(file.size, at)
            println("crc32 %08x".format(sum.value))
            // back to the middle, as when rewinding
            assertTrue(r.read(file.size / 2, b, 0, 100) > 0)
        }
        val seconds = (System.nanoTime() - began) / 1e9
        println("read ${file.name}: %.0f Mbit/s".format(file.size * 8 / 1e6 / seconds))
    }
}
