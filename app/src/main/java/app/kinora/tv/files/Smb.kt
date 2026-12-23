package app.kinora.tv.files

import jcifs.CIFSContext
import jcifs.SmbConstants
import jcifs.SmbResource
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbAuthException
import jcifs.smb.SmbFile
import jcifs.smb.SmbRandomAccessFile
import java.io.Closeable
import java.io.IOException
import java.io.InterruptedIOException
import java.util.Properties
import java.util.TreeMap
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

data class Login(val user: String, val password: String)

/** Shared folders of computers and NAS (SMB 2 and 3). */
object Smb {
    /** Set by the app: the saved login of a host. */
    var logins: (host: String) -> Login? = { null }

    private fun context(ipcSigning: Boolean): CIFSContext {
        val p = Properties()
        p["jcifs.smb.client.minVersion"] = "SMB202"
        p["jcifs.smb.client.maxVersion"] = "SMB311"
        p["jcifs.resolveOrder"] = "DNS"
        p["jcifs.smb.client.dfs.disabled"] = "true"
        p["jcifs.smb.client.connTimeout"] = "7000"
        p["jcifs.smb.client.responseTimeout"] = "15000"
        p["jcifs.smb.client.soTimeout"] = "35000"
        p["jcifs.smb.client.ipcSigningEnforced"] = ipcSigning.toString()
        return BaseContext(PropertyConfiguration(p))
    }

    private val forUsers by lazy { context(ipcSigning = true) }

    /** Guests have no key to sign with, so signing would make their share list unreadable. */
    private val forGuests by lazy { context(ipcSigning = false).withGuestCrendentials() }

    fun host(location: String) = location.removePrefix("smb://").substringBefore('/')

    private fun open(location: String, folder: Boolean): SmbFile {
        val host = host(location)
        val login = logins(host)
        val ctx = if (login == null) {
            forGuests
        } else {
            val domain = login.user.substringBefore('\\', "")
            forUsers.withCredentials(NtlmPasswordAuthenticator(domain, login.user.substringAfter('\\'), login.password))
        }
        // one name at a time, so that '#', '?' and '%' in names are not taken for parts of the address
        val names = location.removePrefix("smb://$host").split('/').filter { it.isNotEmpty() }.map(Files::decode)
        var file = SmbFile("smb://$host/", ctx)
        names.forEachIndexed { i, name ->
            file = SmbFile(file as SmbResource, if (folder || i < names.lastIndex) "$name/" else name)
        }
        return file
    }

    private inline fun <T> checked(location: String, block: () -> T): T = try {
        block()
    } catch (e: SmbAuthException) {
        throw LoginNeeded(host(location)).apply { initCause(e) }
    }

    fun list(location: String): List<Entry> = checked(location) {
        open(location, folder = true).use { dir ->
            dir.listFiles().mapNotNull { f ->
                f.use {
                    val name = f.name.trimEnd('/')
                    val kind = f.type
                    when {
                        name.endsWith("$") -> null // administrative shares
                        kind == SmbConstants.TYPE_PRINTER || kind == SmbConstants.TYPE_NAMED_PIPE -> null
                        kind == SmbConstants.TYPE_SHARE -> Entry(name, Files.child(location, name), true)
                        f.isDirectory -> Entry(name, Files.child(location, name), true)
                        else -> Entry(name, Files.child(location, name), false, f.length())
                    }
                }
            }
        }
    }

    /**
     * Random access to a file. One request carries at most 64 KB and waits for its answer, which over Wi-Fi is too slow
     * for 4K films, so while the file is read in order several parts are requested at once.
     */
    class Reader(private val location: String) : Closeable {
        private class Handle(location: String) : Closeable {
            private val file = open(location, folder = false)
            val input: SmbRandomAccessFile = try {
                checked(location) { SmbRandomAccessFile(file, "r") }
            } catch (e: Throwable) {
                file.close()
                throw e
            }

            override fun close() = file.use { input.close() }
        }

        private val free = LinkedBlockingDeque<Handle>()
        private val pool = Executors.newFixedThreadPool(THREADS)
        private val parts = TreeMap<Long, Future<ByteArray>>()
        private var last = -1L
        val length: Long

        init {
            try {
                val first = Handle(location)
                free += first
                length = first.input.length()
            } catch (e: Throwable) {
                pool.shutdown()
                free.forEach { it.close() }
                throw e
            }
        }

        private fun load(part: Long): ByteArray {
            val handle = free.poll() ?: Handle(location)
            try {
                val data = ByteArray(minOf(PART, length - part * PART).toInt())
                handle.input.seek(part * PART)
                handle.input.readFully(data)
                return data
            } finally {
                free += handle
            }
        }

        /** Returns the number of bytes read, -1 at the end. */
        fun read(position: Long, target: ByteArray, offset: Int, count: Int): Int {
            if (position >= length) return -1
            val part = position / PART
            if (part != last) {
                val inOrder = part == last + 1 && last >= 0
                val needed = part..minOf(if (inOrder) part + AHEAD else part, (length - 1) / PART)
                parts.keys.filter { it !in needed }.forEach { parts.remove(it)?.cancel(false) }
                for (i in needed) parts.getOrPut(i) { pool.submit(Callable { load(i) }) }
                last = part
            }
            val data = try {
                parts.getValue(part).get()
            } catch (e: ExecutionException) {
                last = -1
                parts.remove(part)
                throw e.cause as? IOException ?: IOException(e.cause)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException()
            }
            val at = (position - part * PART).toInt()
            val n = minOf(count, data.size - at)
            data.copyInto(target, offset, at, at + n)
            return n
        }

        override fun close() {
            parts.values.forEach { it.cancel(false) }
            // closes the files after the requests under way; the player does not have to wait for that
            pool.shutdown()
            thread(name = "smb-close") {
                pool.awaitTermination(30, TimeUnit.SECONDS)
                free.forEach { runCatching { it.close() } }
            }
        }

        private companion object {
            const val PART = 256L * 1024
            const val THREADS = 4
            const val AHEAD = 6
        }
    }
}
