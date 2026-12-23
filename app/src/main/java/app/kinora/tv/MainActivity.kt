package app.kinora.tv

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.kinora.tv.ui.AddServerScreen
import app.kinora.tv.ui.BG
import app.kinora.tv.ui.FolderScreen
import app.kinora.tv.ui.HomeScreen
import app.kinora.tv.ui.PlayerScreen
import app.kinora.tv.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val kinora get() = (application as KinoraApp).kinora
    private var filesAllowed by mutableStateOf(true)
    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    private val drivesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = kinora.refreshDrives()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerReceiver(drivesChanged, IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addDataScheme("file")
        })
        setContent {
            BackHandler(enabled = kinora.screens.size > 1) { kinora.back() }
            Box(Modifier.fillMaxSize().background(BG)) {
                when (val s = kinora.screen) {
                    Screen.Home -> HomeScreen(kinora, filesAllowed, ::allowFiles)
                    Screen.Settings -> SettingsScreen(kinora)
                    Screen.AddServer -> AddServerScreen(kinora)
                    Screen.Player -> PlayerScreen(kinora)
                    is Screen.Folder -> FolderScreen(kinora, s)
                }
            }
        }
        if (savedInstanceState == null) openFrom(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) intent.data?.let(kinora::openUri)
    }

    override fun onStart() {
        super.onStart()
        refresh()
        kinora.searchNetwork()
        kinora.player.wake()
    }

    override fun onStop() {
        kinora.player.suspendPlayback()
        super.onStop()
    }

    override fun onDestroy() {
        unregisterReceiver(drivesChanged)
        super.onDestroy()
    }

    private fun refresh() {
        filesAllowed = if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager() ||
                granted(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE)
        } else {
            granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        kinora.refreshDrives()
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** Full access is what shows subtitle files too; some TVs have no screen for it, then only videos are asked for. */
    private fun allowFiles() {
        if (Build.VERSION.SDK_INT < 30) return askPermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        val screens = listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        )
        for (i in screens) {
            try {
                return startActivity(i)
            } catch (_: ActivityNotFoundException) {
            }
        }
        askPermission.launch(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}
