package com.kv0915.roundfilemanager

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kv0915.roundfilemanager.ui.RoundFileManagerScreen
import java.io.File

class MainActivity : ComponentActivity() {

    private var hasAllAccess by mutableStateOf(false)
    private var rootDir by mutableStateOf(FileUtils.getDownloadDir())
    private var currentDir by mutableStateOf(FileUtils.getDownloadDir())
    private var entries by mutableStateOf<List<FileEntry>>(emptyList())
    private var lanUrl by mutableStateOf<String?>(null)

    private var lanServer: LanFileServer? = null
    private var triedInitialPermissionPrompt = false

    private val legacyPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshStorageState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshStorageState()

        if (!hasAllAccess && !triedInitialPermissionPrompt) {
            triedInitialPermissionPrompt = true
            requestAllFilesAccessSafely(isUserInitiated = false)
        }

        setContent {
            RoundFileManagerScreen(
                currentDir = currentDir,
                rootDir = rootDir,
                entries = entries,
                hasAllAccess = hasAllAccess,
                lanUrl = lanUrl,
                onNavigateInto = { dir ->
                    currentDir = dir
                    entries = FileUtils.listDirectory(dir)
                },
                onNavigateUp = {
                    val parent = currentDir.parentFile
                    if (parent != null && currentDir.canonicalPath != rootDir.canonicalPath) {
                        currentDir = parent
                        entries = FileUtils.listDirectory(parent)
                    }
                },
                onRequestAllFilesAccess = { requestAllFilesAccessSafely(isUserInitiated = true) },
                onOpenApk = { apkFile ->
                    if (!FileUtils.installApk(this, apkFile)) {
                        showToast(getString(R.string.install_apk_error))
                    }
                },
                onDeleteEntry = { entry ->
                    if (FileUtils.deleteRecursively(entry.file)) {
                        entries = FileUtils.listDirectory(currentDir)
                    }
                },
                onRenameEntry = { entry, newName ->
                    if (FileUtils.renameFile(entry.file, newName)) {
                        entries = FileUtils.listDirectory(currentDir)
                    }
                },
                onStartLanServer = { startLanServer() },
                onStopLanServer = { stopLanServer() },
                onShowMessage = { msg -> showToast(msg) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStorageState()
    }

    override fun onDestroy() {
        stopLanServer()
        super.onDestroy()
    }

    private fun refreshStorageState() {
        val granted = FileUtils.hasUsableStorageAccess(this)
        val newRoot = FileUtils.getDefaultRootDir(granted)
        val rootChanged = newRoot.canonicalPath != rootDir.canonicalPath
        hasAllAccess = granted
        rootDir = newRoot
        if (rootChanged || !currentDir.exists() || !currentDir.canRead()) {
            currentDir = newRoot
        }
        entries = FileUtils.listDirectory(currentDir)
    }

    private fun requestAllFilesAccessSafely(isUserInitiated: Boolean = true) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        } catch (_: Exception) {
            // Some watch ROMs do not export per-app all-files access settings screen
        }

        try {
            val fallbackIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            startActivity(fallbackIntent)
            return
        } catch (_: Exception) {
            // Some watch ROMs do not export general all-files access settings screen
        }

        if (!FileUtils.hasLegacyStoragePermission(this)) {
            try {
                legacyPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    )
                )
                return
            } catch (_: Exception) {
                // Fall through to app details
            }
        }

        if (isUserInitiated) {
            try {
                val detailsIntent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
                startActivity(detailsIntent)
                showToast(getString(R.string.all_files_rom_fallback))
            } catch (_: Exception) {
                showToast(getString(R.string.storage_rom_limited))
            }
        }
    }

    private fun startLanServer() {
        if (lanServer != null) return
        val ip = FileUtils.getLocalIpAddress()
        if (ip == null) {
            showToast(getString(R.string.no_wifi_ip))
            return
        }
        val started = LanFileServer.startAvailable(
            rootDir = rootDir,
            downloadDir = FileUtils.getDownloadDir(),
            onFilesChanged = {
                runOnUiThread {
                    entries = FileUtils.listDirectory(currentDir)
                }
            }
        )
        if (started == null) {
            showToast("HTTP server start failed")
            return
        }
        lanServer = started.first
        lanUrl = "http://$ip:${started.second}"
    }

    private fun stopLanServer() {
        try {
            lanServer?.stop()
        } catch (_: Exception) {
        }
        lanServer = null
        lanUrl = null
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
