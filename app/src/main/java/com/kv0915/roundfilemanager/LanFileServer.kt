package com.kv0915.roundfilemanager

import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.io.FileInputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

class LanFileServer(
    private val rootDir: File,
    private val downloadDir: File,
    port: Int = 8080,
    private val onFilesChanged: () -> Unit
) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        return try {
            when {
                session.method == Method.POST && session.uri == "/upload" -> handleUpload(session)
                session.method == Method.GET && session.uri == "/download" -> handleDownload(session)
                else -> handleBrowse(session)
            }
        } catch (e: Exception) {
            newFixedLengthResponse(
                Response.Status.INTERNAL_ERROR,
                "text/plain; charset=utf-8",
                "Server error: ${e.message}"
            )
        }
    }

    private fun handleUpload(session: IHTTPSession): Response {
        val tempFiles = HashMap<String, String>()
        session.parseBody(tempFiles)

        if (!downloadDir.exists()) {
            downloadDir.mkdirs()
        }

        val rawName = session.parms["file"]
            ?: session.parameters["file"]?.firstOrNull()
            ?: "upload_${System.currentTimeMillis()}"
        val safeName = sanitizeFileName(rawName)

        val tempPath = tempFiles["file"] ?: tempFiles.values.firstOrNull()
            ?: return newFixedLengthResponse(
                Response.Status.BAD_REQUEST,
                "text/plain; charset=utf-8",
                "No file received"
            )

        val srcFile = File(tempPath)
        if (!srcFile.exists()) {
            return newFixedLengthResponse(
                Response.Status.BAD_REQUEST,
                "text/plain; charset=utf-8",
                "Temp file missing"
            )
        }

        val destFile = resolveUniqueFile(downloadDir, safeName)
        srcFile.inputStream().use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        onFilesChanged()

        return newFixedLengthResponse(
            Response.Status.OK,
            "application/json; charset=utf-8",
            """{"ok":true,"name":"${escapeJson(destFile.name)}"}"""
        )
    }

    private fun handleDownload(session: IHTTPSession): Response {
        val relPath = session.parms["path"] ?: return newFixedLengthResponse(
            Response.Status.BAD_REQUEST,
            "text/plain; charset=utf-8",
            "Missing path"
        )
        val target = resolveSafePath(relPath) ?: return newFixedLengthResponse(
            Response.Status.FORBIDDEN,
            "text/plain; charset=utf-8",
            "Access denied"
        )
        if (!target.exists() || !target.isFile || !target.canRead()) {
            return newFixedLengthResponse(
                Response.Status.NOT_FOUND,
                "text/plain; charset=utf-8",
                "File not found"
            )
        }

        val mime = guessMimeType(target.extension)
        val fis = FileInputStream(target)
        val response = newChunkedResponse(Response.Status.OK, mime, fis)
        val encodedName = URLEncoder.encode(target.name, "UTF-8").replace("+", "%20")
        response.addHeader(
            "Content-Disposition",
            "attachment; filename=\"${target.name.replace("\"", "_")}\"; filename*=UTF-8''$encodedName"
        )
        response.addHeader("Content-Length", target.length().toString())
        return response
    }

    private fun handleBrowse(session: IHTTPSession): Response {
        val relDir = session.parms["dir"].orEmpty()
        val currentDir = if (relDir.isBlank()) rootDir else (resolveSafePath(relDir) ?: rootDir)
        val actualDir = if (currentDir.exists() && currentDir.isDirectory) currentDir else rootDir

        val entries = FileUtils.listDirectory(actualDir)
        val currentRel = relativePath(actualDir)
        val parentRel = if (actualDir.canonicalPath != rootDir.canonicalPath) {
            actualDir.parentFile?.let { relativePath(it) } ?: ""
        } else {
            null
        }

        val html = buildHtmlPage(currentRel, parentRel, entries)
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html)
    }

    private fun resolveSafePath(relPath: String): File? {
        return try {
            val decoded = URLDecoder.decode(relPath, "UTF-8")
            val candidate = if (decoded.isBlank()) rootDir else File(rootDir, decoded)
            val rootCanonical = rootDir.canonicalPath
            val candCanonical = candidate.canonicalPath
            if (candCanonical == rootCanonical || candCanonical.startsWith("$rootCanonical${File.separator}")) {
                candidate
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun relativePath(file: File): String {
        val rootCanonical = rootDir.canonicalPath
        val fileCanonical = file.canonicalPath
        return if (fileCanonical == rootCanonical) {
            ""
        } else {
            fileCanonical.removePrefix(rootCanonical).trimStart(File.separatorChar)
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.replace(Regex("[\\x00-\\x1F:*?\"<>|]"), "_")
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") {
            "upload_${System.currentTimeMillis()}"
        } else {
            cleaned
        }
    }

    private fun resolveUniqueFile(dir: File, name: String): File {
        val initial = File(dir, name)
        if (!initial.exists()) return initial
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = File(dir, "${stem}_$index$ext")
            if (!candidate.exists()) return candidate
            index++
        }
    }

    private fun guessMimeType(ext: String): String {
        return when (ext.lowercase(Locale.ROOT)) {
            "txt", "log", "md", "csv" -> "text/plain; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeJson(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

    private fun buildHtmlPage(
        currentRel: String,
        parentRel: String?,
        entries: List<FileEntry>
    ): String {
        val displayPath = if (currentRel.isBlank()) "/" else "/$currentRel"
        val rows = StringBuilder()

        if (parentRel != null) {
            val encodedParent = URLEncoder.encode(parentRel, "UTF-8")
            rows.append(
                """<a class="row folder" href="/?dir=$encodedParent"><span class="icon">..</span><span class="name">Parent Directory</span><span class="meta"></span></a>"""
            )
        }

        for (entry in entries) {
            val rel = relativePath(entry.file)
            val encodedRel = URLEncoder.encode(rel, "UTF-8")
            val safeName = escapeHtml(entry.name)
            if (entry.isDirectory) {
                rows.append(
                    """<a class="row folder" href="/?dir=$encodedRel"><span class="icon">DIR</span><span class="name">$safeName</span><span class="meta">Folder</span></a>"""
                )
            } else {
                val sizeStr = escapeHtml(FileUtils.formatFileSize(entry.sizeBytes))
                rows.append(
                    """<a class="row file" href="/download?path=$encodedRel"><span class="icon">FILE</span><span class="name">$safeName</span><span class="meta">$sizeStr</span></a>"""
                )
            }
        }

        if (entries.isEmpty() && parentRel == null) {
            rows.append("""<div class="empty">Empty directory</div>""")
        }

        return """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>RoundFileManager LAN</title>
<style>
  :root {
    --bg: #0b0e13;
    --card: #141922;
    --border: #232b38;
    --text: #f1f5f9;
    --muted: #94a3b8;
    --accent: #7dd3fc;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0;
    padding: 20px;
    background: var(--bg);
    color: var(--text);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  }
  .wrap { max-width: 720px; margin: 0 auto; }
  h1 { font-size: 20px; margin: 0 0 6px; font-weight: 600; }
  .sub { color: var(--muted); font-size: 13px; margin-bottom: 18px; }
  .upload-box {
    background: var(--card);
    border: 1px dashed #38bdf8;
    border-radius: 14px;
    padding: 18px;
    text-align: center;
    margin-bottom: 20px;
  }
  .upload-box.drag { background: #172334; }
  .btn {
    display: inline-block;
    background: #0284c7;
    color: #fff;
    border: none;
    border-radius: 10px;
    padding: 10px 18px;
    font-size: 14px;
    font-weight: 500;
    cursor: pointer;
  }
  .btn:hover { background: #0369a1; }
  #fileInput { display: none; }
  #status { margin-top: 10px; font-size: 13px; color: var(--accent); min-height: 18px; }
  .path-bar {
    font-size: 13px;
    color: var(--muted);
    background: var(--card);
    border: 1px solid var(--border);
    padding: 10px 14px;
    border-radius: 10px;
    margin-bottom: 10px;
    word-break: break-all;
  }
  .list {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: 14px;
    overflow: hidden;
  }
  .row {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px 14px;
    text-decoration: none;
    color: var(--text);
    border-bottom: 1px solid var(--border);
  }
  .row:last-child { border-bottom: none; }
  .row:hover { background: #1b2230; }
  .icon {
    font-size: 11px;
    font-weight: 700;
    padding: 3px 7px;
    border-radius: 6px;
    background: #1e293b;
    color: var(--accent);
    flex-shrink: 0;
  }
  .row.file .icon { color: #cbd5e1; }
  .name {
    flex: 1;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: 14px;
  }
  .meta { color: var(--muted); font-size: 12px; flex-shrink: 0; }
  .empty { padding: 24px; text-align: center; color: var(--muted); font-size: 14px; }
</style>
</head>
<body>
<div class="wrap">
  <h1>RoundFileManager</h1>
  <div class="sub">Upload files directly to /sdcard/Download or browse &amp; download watch files.</div>

  <div class="upload-box" id="dropZone">
    <input type="file" id="fileInput" multiple>
    <button class="btn" onclick="document.getElementById('fileInput').click()">Select Files to Upload</button>
    <div style="margin-top:8px;font-size:12px;color:#94a3b8;">or drag &amp; drop files here</div>
    <div id="status"></div>
  </div>

  <div class="path-bar">Path: ${escapeHtml(displayPath)}</div>
  <div class="list">$rows</div>
</div>
<script>
const input = document.getElementById('fileInput');
const dropZone = document.getElementById('dropZone');
const statusEl = document.getElementById('status');

async function uploadFiles(fileList) {
  if (!fileList || !fileList.length) return;
  let ok = 0;
  for (let i = 0; i < fileList.length; i++) {
    const f = fileList[i];
    statusEl.textContent = 'Uploading (' + (i + 1) + '/' + fileList.length + '): ' + f.name;
    const fd = new FormData();
    fd.append('file', f, f.name);
    const res = await fetch('/upload', { method: 'POST', body: fd });
    if (res.ok) ok++;
  }
  statusEl.textContent = 'Uploaded ' + ok + ' / ' + fileList.length + ' file(s) to Download.';
  setTimeout(() => location.reload(), 700);
}

input.addEventListener('change', e => uploadFiles(e.target.files));
dropZone.addEventListener('dragover', e => { e.preventDefault(); dropZone.classList.add('drag'); });
dropZone.addEventListener('dragleave', () => dropZone.classList.remove('drag'));
dropZone.addEventListener('drop', e => {
  e.preventDefault();
  dropZone.classList.remove('drag');
  uploadFiles(e.dataTransfer.files);
});
</script>
</body>
</html>
        """.trimIndent()
    }

    companion object {
        fun startAvailable(
            rootDir: File,
            downloadDir: File,
            onFilesChanged: () -> Unit
        ): Pair<LanFileServer, Int>? {
            for (port in 8080..8090) {
                try {
                    val server = LanFileServer(rootDir, downloadDir, port, onFilesChanged)
                    server.start(SOCKET_READ_TIMEOUT, false)
                    return server to port
                } catch (_: Exception) {
                    // Try next port
                }
            }
            return null
        }
    }
}
