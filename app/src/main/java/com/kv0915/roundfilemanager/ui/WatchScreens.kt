package com.kv0915.roundfilemanager.ui

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

private val PureBlack = Color(0xFF000000)
private val SurfaceCard = Color(0xFF151A22)
private val BorderSubtle = Color(0xFF232B36)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFF9AA5B4)
private val AccentBlue = Color(0xFF81D4FA)
private val AccentBlueBg = Color(0xFF132A3E)
private val DangerRed = Color(0xFFE57373)
private val DangerRedBg = Color(0xFF2D1414)
private val ItemShape = RoundedCornerShape(26.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoundFileManagerScreen(
    currentTitle: String,
    currentPathKey: String,
    entriesPathKey: String,
    canGoBack: Boolean,
    entries: List<FileEntry>,
    hasUsableAccess: Boolean,
    hasManageAllFiles: Boolean,
    isSafMode: Boolean,
    lanUrl: String?,
    onNavigateInto: (FileEntry) -> Unit,
    onNavigateUp: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onOpenSafPicker: () -> Unit,
    onOpenApk: (FileEntry) -> Unit,
    onOpenWithSystem: (FileEntry) -> Unit,
    onDeleteEntry: (FileEntry) -> Unit,
    onRenameEntry: (FileEntry, String) -> Unit,
    onStartLanServer: () -> Unit,
    onStopLanServer: () -> Unit
) {
    var textViewerEntry by remember { mutableStateOf<FileEntry?>(null) }
    var imageViewerState by remember { mutableStateOf<Pair<List<FileEntry>, Int>?>(null) }
    var menuEntry by remember { mutableStateOf<FileEntry?>(null) }
    var renameEntry by remember { mutableStateOf<FileEntry?>(null) }
    var deleteConfirmEntry by remember { mutableStateOf<FileEntry?>(null) }
    var detailsEntry by remember { mutableStateOf<FileEntry?>(null) }

    val listState = rememberLazyListState()
    val scrollPositions = remember { mutableMapOf<String, Pair<Int, Int>>() }
    var lastRestoredKey by remember { mutableStateOf("") }

    val navigateIntoSavingScroll: (FileEntry) -> Unit = { entry ->
        scrollPositions[currentPathKey] =
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        onNavigateInto(entry)
    }

    val navigateUpClearingScroll: () -> Unit = {
        scrollPositions.remove(currentPathKey)
        onNavigateUp()
    }

    val canHandleBack = lanUrl != null ||
        textViewerEntry != null ||
        imageViewerState != null ||
        menuEntry != null ||
        renameEntry != null ||
        deleteConfirmEntry != null ||
        detailsEntry != null ||
        canGoBack

    val handleBack: () -> Unit = {
        when {
            renameEntry != null -> renameEntry = null
            deleteConfirmEntry != null -> deleteConfirmEntry = null
            detailsEntry != null -> detailsEntry = null
            menuEntry != null -> menuEntry = null
            textViewerEntry != null -> textViewerEntry = null
            imageViewerState != null -> imageViewerState = null
            lanUrl != null -> onStopLanServer()
            canGoBack -> navigateUpClearingScroll()
        }
    }

    BackHandler(enabled = canHandleBack) {
        handleBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .pointerInput(canHandleBack) {
                if (!canHandleBack) return@pointerInput
                val edgeThresholdPx = 44.dp.toPx()
                val triggerDistancePx = 56.dp.toPx()
                var startedFromLeftEdge = false
                var totalDragX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        startedFromLeftEdge = offset.x <= edgeThresholdPx
                        totalDragX = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (startedFromLeftEdge) {
                            totalDragX += dragAmount
                            if (totalDragX >= triggerDistancePx) {
                                startedFromLeftEdge = false
                                handleBack()
                            }
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        startedFromLeftEdge = false
                        totalDragX = 0f
                    },
                    onDragCancel = {
                        startedFromLeftEdge = false
                        totalDragX = 0f
                    }
                )
            }
    ) {
        val focusRequester = remember { FocusRequester() }
        val coroutineScope = rememberCoroutineScope()

        LaunchedEffect(currentPathKey, entriesPathKey) {
            if (entriesPathKey == currentPathKey && lastRestoredKey != currentPathKey) {
                val saved = scrollPositions[currentPathKey]
                if (saved != null) {
                    val maxIndex = (entries.size).coerceAtLeast(0)
                    listState.scrollToItem(saved.first.coerceIn(0, maxIndex), saved.second)
                } else {
                    listState.scrollToItem(0, 0)
                }
                lastRestoredKey = currentPathKey
            }
            focusRequester.requestFocus()
        }

        val imageEntries = remember(entries) {
            entries.filter { !it.isDirectory && FileUtils.isImageFile(it.extension) }
        }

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
            item(key = "lan_transfer_btn") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .background(AccentBlueBg, RoundedCornerShape(24.dp))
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

            if (!hasUsableAccess && !isSafMode) {
                item(key = "fallback_banner") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .background(SurfaceCard, RoundedCornerShape(18.dp))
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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp)
                    ) {
                        Text(
                            text = if (!hasManageAllFiles && !isSafMode) {
                                stringResource(R.string.scoped_empty_hint)
                            } else {
                                stringResource(R.string.empty_folder)
                            },
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        if (!hasManageAllFiles && !isSafMode) {
                            CenteredPillButton(
                                text = stringResource(R.string.saf_open_folder),
                                textColor = AccentBlue,
                                bgColor = AccentBlueBg,
                                borderColor = AccentBlue.copy(alpha = 0.5f),
                                onClick = onOpenSafPicker
                            )
                        }
                    }
                }
            } else {
                items(
                    items = entries,
                    key = { it.contentUri?.toString() ?: it.file.absolutePath }
                ) { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .background(SurfaceCard, ItemShape)
                            .combinedClickable(
                                onClick = {
                                    when {
                                        entry.isDirectory -> navigateIntoSavingScroll(entry)
                                        FileUtils.isTextFile(entry.extension) -> textViewerEntry = entry
                                        FileUtils.isImageFile(entry.extension) -> {
                                            val idx = imageEntries.indexOfFirst {
                                                (it.contentUri ?: it.file.absolutePath) ==
                                                    (entry.contentUri ?: entry.file.absolutePath)
                                            }.coerceAtLeast(0)
                                            imageViewerState = imageEntries to idx
                                        }
                                        FileUtils.isApkFile(entry.extension) -> onOpenApk(entry)
                                        else -> onOpenWithSystem(entry)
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
                            if (!entry.isDirectory && entry.sizeLabel.isNotEmpty()) {
                                Text(
                                    text = entry.sizeLabel,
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
                    .background(PureBlack.copy(alpha = 0.88f), RoundedCornerShape(18.dp))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                    .then(
                        if (canGoBack) Modifier.clickable { navigateUpClearingScroll() } else Modifier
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
                    text = currentTitle,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        textViewerEntry?.let { entry ->
            TextReaderOverlay(
                entry = entry,
                onClose = { textViewerEntry = null }
            )
        }

        imageViewerState?.let { (images, startIndex) ->
            ImageViewerOverlay(
                images = images,
                initialIndex = startIndex,
                onClose = { imageViewerState = null }
            )
        }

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

        detailsEntry?.let { entry ->
            DetailsOverlay(
                entry = entry,
                onDismiss = { detailsEntry = null }
            )
        }

        lanUrl?.let { url ->
            LanServerOverlay(
                url = url,
                onStop = onStopLanServer
            )
        }
    }
}

@Composable
private fun TextReaderOverlay(entry: FileEntry, onClose: () -> Unit) {
    val context = LocalContext.current
    var chunks by remember(entry) { mutableStateOf<List<String>?>(null) }
    val errorMsg = stringResource(R.string.read_error)

    LaunchedEffect(entry) {
        chunks = withContext(Dispatchers.IO) {
            try {
                val uri = entry.contentUri
                val rawLines = if (uri != null) {
                    FileUtils.readTextPreviewLines(context, uri, maxLines = 600)
                } else {
                    FileUtils.readTextPreviewLines(entry.file, maxLines = 600)
                }
                rawLines.chunked(12).map { it.joinToString("\n") }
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
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                    true
                }
                .focusRequester(focusRequester)
                .focusable()
        ) {
            item(key = "title") {
                Text(
                    text = entry.name,
                    color = AccentBlue,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            val contentChunks = chunks
            if (contentChunks == null) {
                item(key = "loading") {
                    Text(text = "...", color = TextSecondary, fontSize = 16.sp)
                }
            } else {
                items(contentChunks) { block ->
                    Text(
                        text = block,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                }
            }
        }

        // Fixed centered top Back pill so user can always exit immediately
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
                    .background(PureBlack.copy(alpha = 0.90f), RoundedCornerShape(18.dp))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "‹",
                    color = AccentBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.back),
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageViewerOverlay(
    images: List<FileEntry>,
    initialIndex: Int,
    onClose: () -> Unit
) {
    if (images.isEmpty()) {
        onClose()
        return
    }
    val safeInitial = initialIndex.coerceIn(0, images.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial) { images.size }
    var isCurrentZoomed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        HorizontalPager(
            state = pagerState,
            beyondBoundsPageCount = 1,
            userScrollEnabled = !isCurrentZoomed,
            key = { idx -> images[idx].contentUri?.toString() ?: images[idx].file.absolutePath },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val entry = images[page]
            ZoomableImagePage(
                entry = entry,
                isActivePage = page == pagerState.currentPage,
                onZoomChanged = { zoomed ->
                    if (page == pagerState.currentPage) {
                        isCurrentZoomed = zoomed
                    }
                },
                onSingleTap = onClose
            )
        }
    }
}

@Composable
private fun ZoomableImagePage(
    entry: FileEntry,
    isActivePage: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    onSingleTap: () -> Unit
) {
    val context = LocalContext.current
    var bitmap by remember(entry) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(entry) { mutableStateOf(true) }
    var scale by remember(entry) { mutableFloatStateOf(1f) }
    var offset by remember(entry) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(entry) {
        isLoading = true
        bitmap = withContext(Dispatchers.IO) {
            val uri = entry.contentUri
            val decoded = if (uri != null) {
                FileUtils.decodeSampledBitmap(context, uri, maxDim = 720)
            } else {
                FileUtils.decodeSampledBitmap(entry.file, maxDim = 720)
            }
            decoded?.prepareToDraw()
            decoded
        }
        isLoading = false
    }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) {
            scale = 1f
            offset = Offset.Zero
        }
        onZoomChanged(scale > 1.05f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(entry) {
                detectTapGestures(
                    onTap = {
                        if (scale <= 1.05f) {
                            onSingleTap()
                        } else {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        }
                    },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomChanged(true)
                        }
                    }
                )
            }
            .pointerInput(entry) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || scale > 1.05f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                            if (newScale <= 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                                onZoomChanged(false)
                            } else {
                                scale = newScale
                                val maxOffsetX = size.width * (newScale - 1f) / 2f
                                val maxOffsetY = size.height * (newScale - 1f) / 2f
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxOffsetX, maxOffsetX),
                                    y = (offset.y + panChange.y).coerceIn(-maxOffsetY, maxOffsetY)
                                )
                                onZoomChanged(true)
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val bmp = bitmap
        when {
            bmp != null -> {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = entry.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }
            !isLoading -> {
                Text(
                    text = stringResource(R.string.read_error),
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }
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
            if (!entry.isDirectory && entry.sizeLabel.isNotEmpty()) {
                Text(
                    text = entry.sizeLabel,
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
                text = entry.contentUri?.toString() ?: entry.file.absolutePath,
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
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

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
            .widthIn(min = 120.dp, max = 220.dp)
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
