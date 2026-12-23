package app.kinora.tv.files

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File
import java.net.Inet4Address

/** A drive of this device; [description] is the system's own name of it. */
data class Drive(val description: String, val location: String, val removable: Boolean)

fun drives(context: Context): List<Drive> {
    val manager = context.getSystemService(StorageManager::class.java)
    if (Build.VERSION.SDK_INT >= 30) {
        return manager.storageVolumes.filter { it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY }
            .mapNotNull { v -> v.directory?.let { Drive(v.getDescription(context), Files.ofPath(it.path), v.isRemovable) } }
    }
    // Older systems do not tell the folders of drives, but the app's own folder is on each of them.
    val own = Environment.getExternalStorageDirectory().path
    val roots = context.getExternalFilesDirs(null).filterNotNull().map { it.path.substringBefore("/Android/") } +
        File("/storage").listFiles().orEmpty().filter { it.name != "self" && it.name != "emulated" && it.canRead() }.map { it.path }
    return roots.distinct().map { Drive(File(it).name, Files.ofPath(it), it != own) }
}

/** Finds computers and NAS that announce shared folders (macOS, Linux, most NAS). Windows has to be added by address. */
class ShareFinder(context: Context, private val found: (name: String, host: String) -> Unit) : NsdManager.DiscoveryListener {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val waiting = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    fun start() = nsd.discoverServices("_smb._tcp", NsdManager.PROTOCOL_DNS_SD, this)
    fun stop() {
        runCatching { nsd.stopServiceDiscovery(this) } // throws if the search has not started
    }

    override fun onServiceFound(info: NsdServiceInfo) {
        synchronized(waiting) { waiting += info }
        next()
    }

    /** The system resolves one service at a time. */
    private fun next() {
        val info = synchronized(waiting) {
            if (resolving) return
            (waiting.removeFirstOrNull() ?: return).also { resolving = true }
        }
        @Suppress("DEPRECATION")
        nsd.resolveService(info, object : NsdManager.ResolveListener {
            override fun onServiceResolved(info: NsdServiceInfo) {
                val all = if (Build.VERSION.SDK_INT >= 34) info.hostAddresses else listOfNotNull(info.host)
                all.firstOrNull { it is Inet4Address }?.hostAddress?.let { found(info.serviceName, it) }
                done()
            }

            override fun onResolveFailed(info: NsdServiceInfo, error: Int) = done()

            private fun done() {
                synchronized(waiting) { resolving = false }
                next()
            }
        })
    }

    override fun onServiceLost(info: NsdServiceInfo) {}
    override fun onDiscoveryStarted(type: String) {}
    override fun onDiscoveryStopped(type: String) {}
    override fun onStartDiscoveryFailed(type: String, error: Int) {}
    override fun onStopDiscoveryFailed(type: String, error: Int) {}
}
