package app.kinora.tv

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.kinora.tv.files.Login
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** [folder] is where the rest of the queue comes from; null for videos opened from other apps. */
data class Recent(val name: String, val location: String, val folder: String?)
data class Server(val name: String, val host: String)

/** Settings, recent videos, positions and network computers, kept between launches. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val positions = context.getSharedPreferences("positions", Context.MODE_PRIVATE)

    /** null = the language of the device */
    var language by mutableStateOf(Lang.of(prefs.getString("language", null)))
        private set
    var resume by mutableStateOf(prefs.getBoolean("resume", true))
        private set
    var subScale by mutableStateOf(prefs.getFloat("sub_scale", 1f))
        private set
    var subBackground by mutableStateOf(prefs.getBoolean("sub_background", false))
        private set
    var recent by mutableStateOf(load("recent") { Recent(it.getString("name"), it.getString("location"), it.optString("folder").ifEmpty { null }) })
        private set
    var servers by mutableStateOf(load("servers") { Server(it.getString("name"), it.getString("host")) })
        private set

    fun changeLanguage(l: Lang?) {
        language = l
        prefs.edit { putString("language", l?.code) }
    }

    fun changeResume(on: Boolean) {
        resume = on
        prefs.edit { putBoolean("resume", on) }
    }

    fun changeSubScale(v: Float) {
        subScale = v.coerceIn(0.5f, 2.5f)
        prefs.edit { putFloat("sub_scale", subScale) }
    }

    fun changeSubBackground(on: Boolean) {
        subBackground = on
        prefs.edit { putBoolean("sub_background", on) }
    }

    fun addRecent(r: Recent) = saveRecent((listOf(r) + recent.filter { it.location != r.location }).take(RECENT_MAX))
    fun clearRecent() = saveRecent(emptyList())

    private fun saveRecent(list: List<Recent>) {
        recent = list
        save("recent", list) { JSONObject().put("name", it.name).put("location", it.location).put("folder", it.folder ?: "") }
    }

    fun position(location: String): Long = positions.getLong(location, 0)

    /** The same rule as on computers: not the first seconds and not the end titles. */
    fun rememberPosition(location: String, position: Long, duration: Long) = positions.edit {
        if (position > 20_000 && position < duration * 0.95) putLong(location, position) else remove(location)
    }

    fun addServer(s: Server) = saveServers(servers.filter { it.host != s.host } + s)

    fun removeServer(host: String) {
        saveServers(servers.filter { it.host != host })
        prefs.edit { remove("login:$host") }
    }

    private fun saveServers(list: List<Server>) {
        servers = list
        save("servers", list) { JSONObject().put("name", it.name).put("host", it.host) }
    }

    fun login(host: String): Login? = runCatching {
        val o = JSONObject(Secret.open(prefs.getString("login:$host", null) ?: return null))
        Login(o.getString("user"), o.getString("password"))
    }.getOrNull()

    fun saveLogin(host: String, login: Login) {
        val text = JSONObject().put("user", login.user).put("password", login.password).toString()
        prefs.edit { putString("login:$host", Secret.seal(text)) }
    }

    private fun <T> load(key: String, read: (JSONObject) -> T): List<T> = runCatching {
        val a = JSONArray(prefs.getString(key, "[]"))
        (0 until a.length()).map { read(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun <T> save(key: String, list: List<T>, write: (T) -> JSONObject) =
        prefs.edit { putString(key, JSONArray(list.map(write)).toString()) }

    private companion object {
        const val RECENT_MAX = 12
    }
}

/** Encrypts saved passwords with a key that never leaves the device's key storage. */
private object Secret {
    private const val ALIAS = "logins"
    private const val MODE = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(spec) }.generateKey()
    }

    fun seal(text: String): String {
        val c = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = c.doFinal(text.toByteArray())
        return Base64.encodeToString(c.iv + data, Base64.NO_WRAP)
    }

    fun open(text: String): String {
        val b = Base64.decode(text, Base64.NO_WRAP)
        val c = Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
        return String(c.doFinal(b, 12, b.size - 12))
    }
}
