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
import androidx.documentfile.provider.DocumentFile
import com.kv0915.roundfilemanager.ui.RoundFileManagerScreen
import java.io.File
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private var hasUsableAccess by mutableStateOf(false)
    private var hasManageAllFiles by mutableStateOf(false)
    private var rootDir by mutableStateOf(FileUtils.getDownloadDir())
    private var currentDir by mutableStateOf(FileUtils.getDownloadDir())
    private var entries by mutableStateOf<List<FileEntry>>(emptyList())
    private var entriesPathKey by mutableStateOf("")
    private var lanUrl by mutableStateOf<String?>(null)

    private var safStack by mutableStateOf<List<Pair<Uri, String>>>(emptyList())

    private var lanServer: LanFileServer? = null
    private var triedInitialPermissionPrompt = false
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val legacyPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshStorageState()
    }

    private val safTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
            }
            val title = DocumentFile.fromTreeUri(this, uri)?.name ?: "Folder"
            safStack = listOf(uri to title)
            loadCurrentEntriesAsync()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshStorageState()

        if (!hasUsableAccess && !triedInitialPermissionPrompt) {
            triedInitialPermissionPrompt = true
            requestAllFilesAccessSafely(isUserInitiated = false)
        }

        setContent {
            val isSafMode = safStack.isNotEmpty()
            val canGoBack = if (isSafMode) {
                true
            } else {
                currentDir.canonicalPath != rootDir.canonicalPath
            }
            val currentTitle = if (isSafMode) {
                safStack.last().second
            } else if (currentDir.canonicalPath == rootDir.canonicalPath) {
                if (hasUsableAccess) "SDCard" else "Download"
            } else {
                currentDir.name
            }

            val currentPathKey = if (isSafMode) {
                safStack.last().first.toString()
            } else {
                currentDir.canonicalPath
            }

            RoundFileManagerScreen(
                currentTitle = currentTitle,
                currentPathKey = currentPathKey,
                entriesPathKey = entriesPathKey,
                canGoBack = canGoBack,
                entries = entries,
                hasUsableAccess = hasUsableAccess,
                hasManageAllFiles = hasManageAllFiles,
                isSafMode = isSafMode,
                lanUrl = lanUrl,
                onNavigateInto = { entry ->
                    val uri = entry.contentUri
                    if (uri != null) {
                        safStack = safStack + (uri to entry.name)
                    } else {
                        currentDir = entry.file
                    }
                    loadCurrentEntriesAsync()
                },
                onNavigateUp = {
                    if (safStack.isNotEmpty()) {
                        safStack = safStack.dropLast(1)
                        loadCurrentEntriesAsync()
                    } else {
                        val parent = currentDir.parentFile
                        if (parent != null && currentDir.canonicalPath != rootDir.canonicalPath) {
                            currentDir = parent
                            loadCurrentEntriesAsync()
                        }
                    }
                },
                onRequestAllFilesAccess = { requestAllFilesAccessSafely(isUserInitiated = true) },
                onOpenSafPicker = { openSafPickerSafely() },
                onOpenApk = { entry ->
                    val uri = entry.contentUri
                    val ok = if (uri != null) {
                        FileUtils.openUriWithSystem(this, uri, "apk")
                    } else {
                        FileUtils.installApk(this, entry.file)
                    }
                    if (!ok) {
                        showToast(getString(R.string.install_apk_error))
                    }
                },
                onOpenWithSystem = { entry ->
                    val uri = entry.contentUri
                    val ok = if (uri != null) {
                        FileUtils.openUriWithSystem(this, uri, entry.extension)
                    } else {
                        FileUtils.openFileWithSystem(this, entry.file, entry.extension)
                    }
                    if (!ok) {
                        showToast(getString(R.string.unsupported_file))
                    }
                },
                onDeleteEntry = { entry ->
                    ioExecutor.execute {
                        val deleted = if (entry.contentUri != null) {
                            DocumentFile.fromSingleUri(this, entry.contentUri)?.delete() == true
                        } else {
                            FileUtils.deleteRecursively(entry.file)
                        }
                        if (deleted) {
                            loadCurrentEntriesAsync()
                        }
                    }
                },
                onRenameEntry = { entry, newName ->
                    ioExecutor.execute {
                        val renamed = if (entry.contentUri != null) {
                            DocumentFile.fromSingleUri(this, entry.contentUri)?.renameTo(newName) == true
                        } else {
                            FileUtils.renameFile(entry.file, newName)
                        }
                        if (renamed) {
                            loadCurrentEntriesAsync()
                        }
                    }
                },
                onStartLanServer = { startLanServer() },
                onStopLanServer = { stopLanServer() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStorageState()
    }

    override fun onDestroy() {
        stopLanServer()
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun refreshStorageState() {
        val manageAll = FileUtils.hasAllFilesAccess()
        val usable = FileUtils.hasUsableStorageAccess(this)
        val newRoot = FileUtils.getDefaultRootDir(usable)
        val rootChanged = newRoot.canonicalPath != rootDir.canonicalPath
        hasManageAllFiles = manageAll
        hasUsableAccess = usable
        rootDir = newRoot
        if (rootChanged || !currentDir.exists() || !currentDir.canRead()) {
            currentDir = newRoot
        }
        loadCurrentEntriesAsync()
    }

    private fun loadCurrentEntriesAsync() {
        val safUri = safStack.lastOrNull()?.first
        val targetDir = currentDir
        val pathKey = safUri?.toString() ?: targetDir.canonicalPath
        ioExecutor.execute {
            val loaded = if (safUri != null) {
                FileUtils.listDocumentDirectory(this, safUri)
            } else {
                FileUtils.listDirectory(targetDir)
            }
            runOnUiThread {
                entries = loaded
                entriesPathKey = pathKey
            }
        }
    }

    private fun openSafPickerSafely() {
        try {
            safTreeLauncher.launch(null)
        } catch (_: Exception) {
            showToast(getString(R.string.storage_rom_limited))
        }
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
        }

        try {
            val fallbackIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            startActivity(fallbackIntent)
            return
        } catch (_: Exception) {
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
            onFilesChanged = { loadCurrentEntriesAsync() }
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
