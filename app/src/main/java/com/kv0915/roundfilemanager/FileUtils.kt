package com.kv0915.roundfilemanager

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FileEntry(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String
)

object FileUtils {
    private val TEXT_EXTENSIONS = setOf("txt", "md", "json", "log", "xml", "csv", "ini", "conf")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    fun hasAllFilesAccess(): Boolean {
        return Environment.isExternalStorageManager()
    }

    fun hasLegacyStoragePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasUsableStorageAccess(context: Context): Boolean {
        if (hasAllFilesAccess()) return true
        if (!hasLegacyStoragePermission(context)) return false
        val ext = Environment.getExternalStorageDirectory()
        return ext.exists() && ext.canRead() && ext.listFiles() != null
    }

    fun getDownloadDir(): File {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getDefaultRootDir(hasAccess: Boolean): File {
        if (hasAccess) {
            val ext = Environment.getExternalStorageDirectory()
            if (ext.exists() && ext.canRead() && ext.listFiles() != null) {
                return ext
            }
        }
        return getDownloadDir()
    }

    fun listDirectory(dir: File): List<FileEntry> {
        val children = dir.listFiles() ?: return emptyList()
        return children
            .map { file ->
                val isDir = file.isDirectory
                FileEntry(
                    file = file,
                    name = file.name,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else file.length(),
                    lastModified = file.lastModified(),
                    extension = if (isDir) "" else file.extension.lowercase(Locale.ROOT)
                )
            }
            .sortedWith(
                compareByDescending<FileEntry> { it.isDirectory }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
    }

    fun isTextFile(ext: String): Boolean = ext.lowercase(Locale.ROOT) in TEXT_EXTENSIONS

    fun isImageFile(ext: String): Boolean = ext.lowercase(Locale.ROOT) in IMAGE_EXTENSIONS

    fun isApkFile(ext: String): Boolean = ext.lowercase(Locale.ROOT) == "apk"

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "-"
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun deleteRecursively(file: File): Boolean {
        return try {
            file.deleteRecursively()
        } catch (_: Exception) {
            false
        }
    }

    fun renameFile(file: File, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) {
            return false
        }
        val target = File(file.parentFile ?: return false, trimmed)
        if (target.exists()) return false
        return try {
            file.renameTo(target)
        } catch (_: Exception) {
            false
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun getLocalIpAddress(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            var fallbackIp: String? = null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses?.toList().orEmpty()
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (intf.name.startsWith("wlan", ignoreCase = true) ||
                            intf.name.startsWith("ap", ignoreCase = true)
                        ) {
                            return ip
                        }
                        if (addr.isSiteLocalAddress && fallbackIp == null) {
                            fallbackIp = ip
                        }
                    }
                }
            }
            fallbackIp
        } catch (_: Exception) {
            null
        }
    }

    fun decodeSampledBitmap(file: File, maxDim: Int = 1024): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
            var inSampleSize = 1
            val height = options.outHeight
            val width = options.outWidth
            if (height > maxDim || width > maxDim) {
                val halfHeight = height / 2
                val halfWidth = width / 2
                while (halfHeight / inSampleSize >= maxDim && halfWidth / inSampleSize >= maxDim) {
                    inSampleSize *= 2
                }
            }
            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
        } catch (_: Exception) {
            null
        }
    }
}
