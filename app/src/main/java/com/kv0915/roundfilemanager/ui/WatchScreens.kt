package com.kv0915.roundfilemanager.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kv0915.roundfilemanager.FileEntry
import com.kv0915.roundfilemanager.FileUtils
import com.kv0915.roundfilemanager.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val PureBlack = Color(0xFF000000)
private val SurfaceCard = Color(0xFF12161C)
private val BorderSubtle = Color(0xFF232B36)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFF9AA5B4)
private val AccentBlue = Color(0xFF81D4FA)
private val AccentBlueBg = Color(0xFF132A3E)
private val DangerRed = Color(0xFFE57373)
private val DangerRedBg = Color(0xFF2D1414)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoundFileManagerScreen(
    currentDir: File,
    rootDir: File,
    entries: List<FileEntry>,
    hasAllAccess: Boolean,
    lanUrl: String?,
    onNavigateInto: (File) -> Unit,
    onNavigateUp: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onOpenApk: (File) -> Unit,
    onDeleteEntry: (FileEntry) -> Unit,
    onRenameEntry: (FileEntry, String) -> Unit,
    onStartLanServer: () -> Unit,
    onStopLanServer: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var textViewerFile by remember { mutableStateOf<File?>(null) }
    var imageViewerFile by remember { mutableStateOf<File?>(null) }
    var menuEntry by remember { mutableStateOf<FileEntry?>(null) }
    var renameEntry by remember { mutableStateOf<FileEntry?>(null) }
    var deleteConfirmEntry by remember { mutableStateOf<FileEntry?>(null) }
    var detailsEntry by remember { mutableStateOf<FileEntry?>(null) }

    val canGoBack = currentDir.canonicalPath != rootDir.canonicalPath

    BackHandler(
        enabled = lanUrl != null ||
            textViewerFile != null ||
            imageViewerFile != null ||
            menuEntry != null ||
            renameEntry != null ||
            deleteConfirmEntry != null ||
            detailsEntry != null ||
            canGoBack
    ) {
        when {
            renameEntry != null -> renameEntry = null
            deleteConfirmEntry != null -> deleteConfirmEntry = null
            detailsEntry != null -> detailsEntry = null
            menuEntry != null -> menuEntry = null
            textViewerFile != null -> textViewerFile = null
            imageViewerFile != null -> imageViewerFile = null
            lanUrl != null -> onStopLanServer()
            canGoBack -> onNavigateUp()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        val listState = rememberLazyListState()
        val focusRequester = remember { FocusRequester() }
        val coroutineScope = rememberCoroutineScope()

        LaunchedEffect(currentDir) {
            listState.scrollToItem(0)
            focusRequester.requestFocus()
        }

        val unsupportedMsg = stringResource(R.string.unsupported_file)

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 48.dp, bottom = 48.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    coroutineScope.launch {
                        listState.scrollBy(event.verticalScrollPixels)
                    }
                    true
                }
                .focusRequester(focusRequester)
                .focusable()
        ) {
            // Prominent LAN Transfer button at top of home screen
            item(key = "lan_transfer_btn") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(AccentBlueBg)
                        .border(1.dp, AccentBlue.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                        .clickable { onStartLanServer() }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    WifiTransferIcon(tint = AccentBlue, size = 18.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.lan_transfer),
                        color = AccentBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!hasAllAccess) {
                item(key = "fallback_banner") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                            .clickable { onRequestAllFilesAccess() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.fallback_notice),
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.grant_access),
                            color = AccentBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (entries.isEmpty()) {
                item(key = "empty_state") {
                    Text(
                        text = stringResource(R.string.empty_folder),
                        color = TextSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(entries, key = { it.file.absolutePath }) { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(26.dp))
                            .combinedClickable(
                                onClick = {
                                    when {
                                        entry.isDirectory -> onNavigateInto(entry.file)
                                        FileUtils.isTextFile(entry.extension) -> textViewerFile = entry.file
                                        FileUtils.isImageFile(entry.extension) -> imageViewerFile = entry.file
                                        FileUtils.isApkFile(entry.extension) -> onOpenApk(entry.file)
                                        else -> onShowMessage(unsupportedMsg)
                                    }
                                },
                                onLongClick = { menuEntry = entry }
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        if (entry.isDirectory) {
                            FolderIcon()
                        } else {
                            FileTypeIcon(extension = entry.extension)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!entry.isDirectory) {
                                Text(
                                    text = FileUtils.formatFileSize(entry.sizeBytes),
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Centered top header (never in corners) showing short dir name + back button
        val shortDirName = if (currentDir.canonicalPath == rootDir.canonicalPath) {
            if (hasAllAccess) "SDCard" else "Download"
        } else {
            currentDir.name
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, start = 52.dp, end = 52.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(PureBlack.copy(alpha = 0.88f))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                    .then(
                        if (canGoBack) Modifier.clickable { onNavigateUp() } else Modifier
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                if (canGoBack) {
                    Text(
                        text = "‹",
                        color = AccentBlue,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = shortDirName,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Built-in Text Reader
        textViewerFile?.let { file ->
            TextReaderOverlay(
                file = file,
                onClose = { textViewerFile = null }
            )
        }

        // Built-in Fullscreen Image Viewer
        imageViewerFile?.let { file ->
            ImageViewerOverlay(
                file = file,
                onClose = { imageViewerFile = null }
            )
        }

        // Long-press centered action menu
        menuEntry?.let { entry ->
            ActionMenuOverlay(
                entry = entry,
                onRename = {
                    menuEntry = null
                    renameEntry = entry
                },
                onDelete = {
                    menuEntry = null
                    deleteConfirmEntry = entry
                },
                onDetails = {
                    menuEntry = null
                    detailsEntry = entry
                },
                onDismiss = { menuEntry = null }
            )
        }

        // Rename dialog
        renameEntry?.let { entry ->
            RenameOverlay(
                entry = entry,
                onConfirm = { newName ->
                    renameEntry = null
                    onRenameEntry(entry, newName)
                },
                onDismiss = { renameEntry = null }
            )
        }

        // Delete confirm dialog
        deleteConfirmEntry?.let { entry ->
            DeleteConfirmOverlay(
                entry = entry,
                onConfirm = {
                    deleteConfirmEntry = null
                    onDeleteEntry(entry)
                },
                onDismiss = { deleteConfirmEntry = null }
            )
        }

        // Details dialog
        detailsEntry?.let { entry ->
            DetailsOverlay(
                entry = entry,
                onDismiss = { detailsEntry = null }
            )
        }

        // LAN Server overlay
        lanUrl?.let { url ->
            LanServerOverlay(
                url = url,
                onStop = onStopLanServer
            )
        }
    }
}

@Composable
private fun TextReaderOverlay(file: File, onClose: () -> Unit) {
    var lines by remember(file) { mutableStateOf<List<String>?>(null) }
    val errorMsg = stringResource(R.string.read_error)

    LaunchedEffect(file) {
        lines = withContext(Dispatchers.IO) {
            try {
                file.readLines().take(2000)
            } catch (_: Exception) {
                listOf(errorMsg)
            }
        }
    }

    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 48.dp, bottom = 48.dp, start = 20.dp, end = 20.dp),
            modifier = Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                    true
                }
                .focusRequester(focusRequester)
                .focusable()
        ) {
            item {
                Text(
                    text = file.name,
                    color = AccentBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            val contentLines = lines
            if (contentLines == null) {
                item {
                    Text(text = "...", color = TextSecondary, fontSize = 16.sp)
                }
            } else {
                items(contentLines) { line ->
                    Text(
                        text = line,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CenteredPillButton(
                        text = stringResource(R.string.back),
                        onClick = onClose
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageViewerOverlay(file: File, onClose: () -> Unit) {
    var bitmap by remember(file) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(file) {
        bitmap = withContext(Dispatchers.IO) {
            FileUtils.decodeSampledBitmap(file, maxDim = 900)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .clickable { onClose() }
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = file.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = stringResource(R.string.read_error),
                color = TextSecondary,
                fontSize = 14.sp
            )
        }

        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 14.dp)
        ) {
            CenteredPillButton(
                text = stringResource(R.string.back),
                onClick = onClose
            )
        }
    }
}

@Composable
private fun ActionMenuOverlay(
    entry: FileEntry,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack.copy(alpha = 0.94f))
            .clickable(enabled = false) {}
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 24.dp)
        ) {
            Text(
                text = entry.name,
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            CenteredPillButton(text = stringResource(R.string.rename), onClick = onRename)
            CenteredPillButton(
                text = stringResource(R.string.delete),
                textColor = DangerRed,
                bgColor = DangerRedBg,
                borderColor = DangerRed.copy(alpha = 0.5f),
                onClick = onDelete
            )
            CenteredPillButton(text = stringResource(R.string.details), onClick = onDetails)
            CenteredPillButton(
                text = stringResource(R.string.cancel),
                textColor = TextSecondary,
                onClick = onDismiss
            )
        }
    }
}

@Composable
private fun RenameOverlay(
    entry: FileEntry,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(entry) { mutableStateOf(entry.name) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack.copy(alpha = 0.96f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.rename),
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.rename_hint), color = TextSecondary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = AccentBlue,
                    unfocusedBorderColor = BorderSubtle,
                    cursorColor = AccentBlue
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CenteredPillButton(
                    text = stringResource(R.string.cancel),
                    textColor = TextSecondary,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                CenteredPillButton(
                    text = stringResource(R.string.confirm),
                    textColor = AccentBlue,
                    bgColor = AccentBlueBg,
                    borderColor = AccentBlue.copy(alpha = 0.5f),
                    onClick = { onConfirm(text) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DeleteConfirmOverlay(
    entry: FileEntry,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack.copy(alpha = 0.96f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.delete_confirm_msg),
                color = TextPrimary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = entry.name,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            CenteredPillButton(
                text = stringResource(R.string.delete),
                textColor = DangerRed,
                bgColor = DangerRedBg,
                borderColor = DangerRed.copy(alpha = 0.6f),
                onClick = onConfirm
            )
            CenteredPillButton(
                text = stringResource(R.string.cancel),
                textColor = TextSecondary,
                onClick = onDismiss
            )
        }
    }
}

@Composable
private fun DetailsOverlay(
    entry: FileEntry,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack.copy(alpha = 0.96f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
        ) {
            Text(
                text = entry.name,
                color = AccentBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!entry.isDirectory) {
                Text(
                    text = FileUtils.formatFileSize(entry.sizeBytes),
                    color = TextPrimary,
                    fontSize = 13.sp
                )
            }
            Text(
                text = FileUtils.formatTimestamp(entry.lastModified),
                color = TextSecondary,
                fontSize = 12.sp
            )
            Text(
                text = entry.file.absolutePath,
                color = TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            CenteredPillButton(
                text = stringResource(R.string.back),
                onClick = onDismiss
            )
        }
    }
}

@Composable
private fun LanServerOverlay(
    url: String,
    onStop: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
        ) {
            Text(
                text = stringResource(R.string.lan_server_running),
                color = TextSecondary,
                fontSize = 13.sp
            )
            Text(
                text = url,
                color = AccentBlue,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.lan_upload_hint),
                color = TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            CenteredPillButton(
                text = stringResource(R.string.stop_server),
                textColor = DangerRed,
                bgColor = DangerRedBg,
                borderColor = DangerRed.copy(alpha = 0.6f),
                onClick = onStop
            )
        }
    }
}

@Composable
private fun CenteredPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = TextPrimary,
    bgColor: Color = SurfaceCard,
    borderColor: Color = BorderSubtle
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(min = 120.dp, max = 200.dp)
            .defaultMinSize(minHeight = 46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(23.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
