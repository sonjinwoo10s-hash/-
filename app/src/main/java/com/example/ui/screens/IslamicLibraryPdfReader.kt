package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.LibraryBook
import com.example.data.model.LibraryBookReadingState
import com.example.data.model.LibraryDownloadProgress
import com.example.data.model.LibraryReaderMode
import com.example.data.model.LibraryReaderSession
import com.example.data.model.PdfReadingTheme
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.SoftGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun IslamicLibraryPdfReader(
    session: LibraryReaderSession,
    darkMode: Boolean,
    readingState: LibraryBookReadingState,
    isBookDownloaded: Boolean,
    activeDownload: LibraryDownloadProgress?,
    onClose: () -> Unit,
    onRequestDownloadOffline: (LibraryBook) -> Unit,
    onSaveCachedToOffline: (LibraryBook) -> Unit,
    onOpenInNativePreview: (LibraryBook) -> Unit,
    onSwitchToOffline: (LibraryBook) -> Unit,
    onSaveLastPage: (bookId: String, pageIndex: Int, totalPages: Int) -> Unit,
    onToggleBookmark: (bookId: String, pageIndex: Int) -> Unit
) {
    BackHandler { onClose() }

    when (session.mode) {
        LibraryReaderMode.OFFLINE_PDF,
        LibraryReaderMode.ONLINE_NATIVE_CACHE_PDF -> {
            NativePdfReaderScreen(
                book = session.book,
                localFilePath = session.localFilePath.orEmpty(),
                isTemporaryOnlineCache = session.mode == LibraryReaderMode.ONLINE_NATIVE_CACHE_PDF,
                isBookDownloaded = isBookDownloaded,
                activeDownload = activeDownload,
                initialDarkMode = darkMode,
                readingState = readingState,
                onClose = onClose,
                onSavePermanentlyOffline = { onSaveCachedToOffline(session.book) },
                onSaveLastPage = onSaveLastPage,
                onToggleBookmark = onToggleBookmark
            )
        }
        LibraryReaderMode.ONLINE_ARCHIVE_EMBED -> {
            ArchiveOrgEmbedPdfReader(
                book = session.book,
                embedUrl = session.archiveEmbedUrl.orEmpty(),
                isBookDownloaded = isBookDownloaded,
                activeDownload = activeDownload,
                onClose = onClose,
                onRequestDownloadOffline = { onRequestDownloadOffline(session.book) },
                onOpenInNativePreview = { onOpenInNativePreview(session.book) },
                onSwitchToOffline = { onSwitchToOffline(session.book) }
            )
        }
    }
}

private class NativePdfDocumentController(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer
) {
    val mutex = Mutex()
    val pageCount: Int = renderer.pageCount

    // Memory-safe LRU bitmap cache (up to 12% of max JVM heap, capped at 32 MB)
    private val cacheKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .coerceIn(6 * 1024L, 32 * 1024L)
        .toInt()

    private val bitmapCache = object : LruCache<Int, Bitmap>(cacheKb) {
        override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        bitmapCache.get(pageIndex)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                bitmapCache.get(pageIndex)?.let { cached ->
                    if (!cached.isRecycled) return@withLock cached
                }
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val safeTargetW = targetWidthPx.coerceIn(600, 1800)
                        val scale = safeTargetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val bmpW = (page.width * scale).toInt().coerceIn(300, 1800)
                        val bmpH = (page.height * scale).toInt().coerceIn(400, 2800)
                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmapCache.put(pageIndex, bitmap)
                        bitmap
                    }
                }.getOrNull()
            }
        }
    }

    fun close() {
        runCatching { bitmapCache.evictAll() }
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

@Composable
private fun NativePdfReaderScreen(
    book: LibraryBook,
    localFilePath: String,
    isTemporaryOnlineCache: Boolean,
    isBookDownloaded: Boolean,
    activeDownload: LibraryDownloadProgress?,
    initialDarkMode: Boolean,
    readingState: LibraryBookReadingState,
    onClose: () -> Unit,
    onSavePermanentlyOffline: () -> Unit,
    onSaveLastPage: (bookId: String, pageIndex: Int, totalPages: Int) -> Unit,
    onToggleBookmark: (bookId: String, pageIndex: Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val isDownloadingThis = activeDownload?.bookId == book.id
    var readingTheme by remember(initialDarkMode) {
        mutableStateOf(if (initialDarkMode) PdfReadingTheme.NIGHT else PdfReadingTheme.LIGHT)
    }
    var controlsVisible by remember { mutableStateOf(true) }
    var showGoToPageDialog by remember { mutableStateOf(false) }

    // Zoom & pan state (pinch-to-zoom + double-tap zoom)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }

    var controller by remember(localFilePath) { mutableStateOf<NativePdfDocumentController?>(null) }
    var openError by remember(localFilePath) { mutableStateOf<String?>(null) }
    var isOpening by remember(localFilePath) { mutableStateOf(true) }

    LaunchedEffect(localFilePath) {
        isOpening = true
        openError = null
        val opened = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(localFilePath)
                if (!file.exists() || !file.canRead()) {
                    throw IllegalStateException("ملف الكتاب غير موجود")
                }
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    val renderer = PdfRenderer(pfd)
                    if (renderer.pageCount <= 0) {
                        renderer.close()
                        pfd.close()
                        throw IllegalStateException("الملف لا يحتوي على صفحات صالحة")
                    }
                    NativePdfDocumentController(pfd, renderer)
                } catch (t: Throwable) {
                    runCatching { pfd.close() }
                    throw t
                }
            }
        }
        opened.onSuccess { doc ->
            controller = doc
        }.onFailure { err ->
            openError = err.message ?: "تعذر فتح ملف PDF"
        }
        isOpening = false
    }

    DisposableEffect(controller) {
        val currentDoc = controller
        onDispose {
            currentDoc?.close()
        }
    }

    val totalPages = controller?.pageCount ?: 0
    val initialPage = readingState.lastPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)

    // Restore last read page once PdfRenderer is ready
    var restoredInitialPage by remember(localFilePath) { mutableStateOf(false) }
    LaunchedEffect(totalPages) {
        if (totalPages > 0 && !restoredInitialPage) {
            restoredInitialPage = true
            val safeTarget = readingState.lastPage.coerceIn(0, totalPages - 1)
            if (safeTarget > 0) {
                listState.scrollToItem(safeTarget)
            }
        }
    }

    val currentPageIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex.coerceAtLeast(0) }
    }

    // Automatically save last read page as user scrolls
    LaunchedEffect(listState, totalPages) {
        if (totalPages <= 0) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { pageIdx ->
                delay(350L)
                onSaveLastPage(book.id, pageIdx.coerceIn(0, totalPages - 1), totalPages)
            }
    }

    val canvasBgColor = when (readingTheme) {
        PdfReadingTheme.LIGHT -> Color(0xFFECEAE4)
        PdfReadingTheme.SEPIA -> Color(0xFFE6D9C0)
        PdfReadingTheme.NIGHT -> Color(0xFF0E1412)
    }

    val pageColorFilter = remember(readingTheme) {
        when (readingTheme) {
            PdfReadingTheme.LIGHT -> null
            PdfReadingTheme.SEPIA -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.96f, 0f, 0f, 0f, 8f,
                        0f, 0.91f, 0f, 0f, 4f,
                        0f, 0f, 0.80f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            PdfReadingTheme.NIGHT -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.88f, 0f, 0f, 0f, 236f,
                        0f, -0.88f, 0f, 0f, 234f,
                        0f, 0f, -0.85f, 0f, 226f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    }

    val isCurrentPageBookmarked = readingState.bookmarkedPage == currentPageIndex

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("native_pdf_reader_screen"),
        color = canvasBgColor
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val viewportWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(360f)
            val renderWidthPx = (viewportWidthPx * 1.6f).toInt().coerceIn(720, 1600)

            when {
                isOpening -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "جاري فتح الكتاب...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (readingTheme == PdfReadingTheme.NIGHT) Color.White else Color(0xFF1F2937)
                        )
                    }
                }
                openError != null || controller == null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = openError ?: "تعذر فتح ملف الكتاب",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = if (readingTheme == PdfReadingTheme.NIGHT) Color.White else Color(0xFF1F2937)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(onClick = onClose) {
                            Text("العودة للمكتبة")
                        }
                    }
                }
                else -> {
                    val activeDoc = controller!!
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // Multi-touch pinch-to-zoom & horizontal pan when zoomed (leaves 1-finger vertical scroll untouched!)
                            .pointerInput(viewportWidthPx) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val pointerCount = event.changes.count { it.pressed }
                                        if (pointerCount >= 2) {
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            val newScale = (zoomScale * zoomChange).coerceIn(1f, 3.0f)
                                            zoomScale = newScale
                                            val maxPan = ((viewportWidthPx * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                            panOffsetX = (panOffsetX + panChange.x).coerceIn(-maxPan, maxPan)
                                            event.changes.forEach { it.consume() }
                                        } else if (zoomScale > 1.02f && pointerCount == 1) {
                                            val panChange = event.calculatePan()
                                            if (kotlin.math.abs(panChange.x) > kotlin.math.abs(panChange.y)) {
                                                val maxPan = ((viewportWidthPx * (zoomScale - 1f)) / 2f).coerceAtLeast(0f)
                                                panOffsetX = (panOffsetX + panChange.x).coerceIn(-maxPan, maxPan)
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { controlsVisible = !controlsVisible },
                                    onDoubleTap = {
                                        if (zoomScale > 1.05f) {
                                            zoomScale = 1f
                                            panOffsetX = 0f
                                        } else {
                                            zoomScale = 2.15f
                                        }
                                    }
                                )
                            }
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = panOffsetX
                                },
                            contentPadding = PaddingValues(
                                top = if (isTemporaryOnlineCache && !isBookDownloaded) 124.dp else 88.dp,
                                bottom = 92.dp,
                                start = 10.dp,
                                end = 10.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                count = activeDoc.pageCount,
                                key = { pageIdx -> "${book.id}_page_$pageIdx" }
                            ) { pageIdx ->
                                NativePdfPageItem(
                                    controller = activeDoc,
                                    pageIndex = pageIdx,
                                    renderWidthPx = renderWidthPx,
                                    colorFilter = pageColorFilter,
                                    isNight = readingTheme == PdfReadingTheme.NIGHT
                                )
                            }
                        }
                    }
                }
            }

            // Google Drive-style Top Overlay Toolbar
            AnimatedVisibility(
                visible = controlsVisible,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(DeepGreen, EmeraldGreen)))
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pdf_reader_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "العودة للمكتبة",
                                tint = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val modeTag = if (isBookDownloaded) "أوفلاين" else "قراءة أونلاين"
                            Text(
                                text = "$modeTag • ${readingTheme.arabicLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF6DC97),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (zoomScale > 1.05f) {
                            IconButton(
                                onClick = {
                                    zoomScale = 1f
                                    panOffsetX = 0f
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("pdf_reset_zoom_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomOutMap,
                                    contentDescription = "إعادة ضبط التكبير",
                                    tint = SoftGold
                                )
                            }
                        }

                        // Reading theme cycle: Light -> Sepia -> Night
                        IconButton(
                            onClick = {
                                readingTheme = when (readingTheme) {
                                    PdfReadingTheme.LIGHT -> PdfReadingTheme.SEPIA
                                    PdfReadingTheme.SEPIA -> PdfReadingTheme.NIGHT
                                    PdfReadingTheme.NIGHT -> PdfReadingTheme.LIGHT
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pdf_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = when (readingTheme) {
                                    PdfReadingTheme.LIGHT -> Icons.Default.LightMode
                                    PdfReadingTheme.SEPIA -> Icons.Default.WbTwilight
                                    PdfReadingTheme.NIGHT -> Icons.Default.DarkMode
                                },
                                contentDescription = "تبديل وضع القراءة الليلي والنهاري",
                                tint = if (readingTheme == PdfReadingTheme.LIGHT) Color.White else SoftGold
                            )
                        }

                        // Go to page
                        if (totalPages > 0) {
                            IconButton(
                                onClick = { showGoToPageDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("pdf_go_to_page_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatListNumbered,
                                    contentDescription = "الانتقال إلى صفحة",
                                    tint = Color.White
                                )
                            }

                            // Bookmark toggle
                            IconButton(
                                onClick = { onToggleBookmark(book.id, currentPageIndex) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("pdf_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isCurrentPageBookmarked) {
                                        Icons.Filled.Bookmark
                                    } else {
                                        Icons.Filled.BookmarkBorder
                                    },
                                    contentDescription = "حفظ علامة مرجعية للصفحة",
                                    tint = if (isCurrentPageBookmarked) SoftGold else Color.White
                                )
                            }
                        }
                    }

                    // Permanent Save Offline Bar when viewing an online cached PDF
                    if (isTemporaryOnlineCache) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.22f))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isBookDownloaded) {
                                    "تم حفظ الكتاب في مكتبتك للقراءة بدون إنترنت"
                                } else {
                                    "معاينة مؤقتة — احفظ الكتاب للقراءة أوفلاين دائماً"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isBookDownloaded) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SoftGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "محفوظ",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = SoftGold
                                    )
                                }
                            } else {
                                Button(
                                    onClick = onSavePermanentlyOffline,
                                    enabled = !isDownloadingThis,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SoftGold,
                                        contentColor = Color(0xFF1A1405)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("native_online_save_offline_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "حفظ أوفلاين",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "حفظ أوفلاين",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Google Drive-style Page Indicator Pill + Optional Saved Bookmark Jump
            if (totalPages > 0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = DeepGreen.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.7f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showGoToPageDialog = true }
                            .testTag("pdf_floating_page_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = SoftGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${currentPageIndex + 1} / $totalPages",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    val savedBookmark = readingState.bookmarkedPage
                    if (savedBookmark != null && savedBookmark != currentPageIndex && savedBookmark in 0 until totalPages) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SoftGold,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    scope.launch { listState.scrollToItem(savedBookmark) }
                                }
                                .testTag("pdf_jump_bookmark_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bookmark,
                                    contentDescription = "الانتقال للعلامة",
                                    tint = Color(0xFF1A1405),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "ص ${savedBookmark + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1A1405)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoToPageDialog && totalPages > 0) {
        GoToPdfPageDialog(
            currentPageOneBased = currentPageIndex + 1,
            totalPages = totalPages,
            onDismiss = { showGoToPageDialog = false },
            onConfirmPage = { oneBased ->
                val targetIdx = (oneBased - 1).coerceIn(0, totalPages - 1)
                showGoToPageDialog = false
                scope.launch {
                    listState.scrollToItem(targetIdx)
                }
            }
        )
    }
}

@Composable
private fun NativePdfPageItem(
    controller: NativePdfDocumentController,
    pageIndex: Int,
    renderWidthPx: Int,
    colorFilter: ColorFilter?,
    isNight: Boolean
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = controller, key2 = pageIndex) {
        value = controller.renderPage(pageIndex, renderWidthPx)
    }

    val bmp = bitmap
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 3.dp, shape = RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(if (isNight) Color(0xFF18201D) else Color.White)
    ) {
        if (bmp != null && !bmp.isRecycled) {
            val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 1.8f)
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "صفحة ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "صفحة ${pageIndex + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isNight) Color(0xFF9CA3AF) else Color(0xFF6B7280)
                    )
                }
            }
        }
    }
}

@Composable
private fun GoToPdfPageDialog(
    currentPageOneBased: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onConfirmPage: (Int) -> Unit
) {
    var pageInput by remember { mutableStateOf(currentPageOneBased.toString()) }
    val parsedPage = pageInput.trim().toIntOrNull()
    val isValid = parsedPage != null && parsedPage in 1..totalPages

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "الانتقال إلى صفحة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "أدخل رقم الصفحة من 1 إلى $totalPages",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { next ->
                        pageInput = next.filter { it.isDigit() }.take(5)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("رقم الصفحة") },
                    isError = pageInput.isNotBlank() && !isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("go_to_page_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedPage?.let(onConfirmPage) },
                enabled = isValid,
                modifier = Modifier.testTag("go_to_page_confirm_button")
            ) {
                Text("انتقال")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

/**
 * Dedicated Archive.org Embed WebView reader (`https://archive.org/embed/<identifier>`)
 * replacing Google Docs gview so Archive.org books load reliably without "No preview available".
 * Also includes top-bar buttons to open in the native PdfRenderer or download permanently offline.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ArchiveOrgEmbedPdfReader(
    book: LibraryBook,
    embedUrl: String,
    isBookDownloaded: Boolean,
    activeDownload: LibraryDownloadProgress?,
    onClose: () -> Unit,
    onRequestDownloadOffline: () -> Unit,
    onOpenInNativePreview: () -> Unit,
    onSwitchToOffline: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    val isDownloadingThis = activeDownload?.bookId == book.id
    var isLoadingPage by remember(embedUrl) { mutableStateOf(true) }
    var loadProgress by remember(embedUrl) { mutableIntStateOf(10) }
    var loadError by remember(embedUrl) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(embedUrl) { mutableIntStateOf(0) }

    val activeUrl = remember(embedUrl, reloadNonce) { embedUrl }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("archive_embed_pdf_reader_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Top Bar with Book Title, Native Reader option, & Permanent Offline Download Action
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(DeepGreen, EmeraldGreen)))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("online_pdf_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "العودة للمكتبة",
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "عارض Archive.org • ${book.author}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF6DC97),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    when {
                        isBookDownloaded -> {
                            Button(
                                onClick = onSwitchToOffline,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SoftGold,
                                    contentColor = Color(0xFF1A1405)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("online_switch_to_offline_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "فتح أوفلاين",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        isDownloadingThis -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = SoftGold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val pct = ((activeDownload?.progressFraction ?: 0f) * 100).toInt()
                                    Text(
                                        text = if (pct > 0) "$pct%" else "...",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        else -> {
                            Button(
                                onClick = onRequestDownloadOffline,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SoftGold,
                                    contentColor = Color(0xFF1A1405)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("online_download_offline_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "تحميل أوفلاين",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "تحميل أوفلاين",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            loadError = null
                            isLoadingPage = true
                            reloadNonce++
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("online_pdf_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "إعادة تحميل العارض",
                            tint = Color.White
                        )
                    }
                }
            }

            if (isLoadingPage) {
                LinearProgressIndicator(
                    progress = { (loadProgress / 100f).coerceIn(0.08f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = SoftGold,
                    trackColor = islamic.emeraldSoft
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (loadError != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "تعذر تحميل العارض المدمج",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = loadError ?: "يمكنك فتح الكتاب مباشرة في القارئ الداخلي أو تحميله أوفلاين.",
                            style = MaterialTheme.typography.bodySmall,
                            color = islamic.textMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onOpenInNativePreview) {
                                Text("فتح بالقارئ الداخلي")
                            }
                            if (!isBookDownloaded && !isDownloadingThis) {
                                Button(onClick = onRequestDownloadOffline) {
                                    Text("تحميل أوفلاين")
                                }
                            }
                        }
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.cacheMode = WebSettings.LOAD_DEFAULT

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                        if (newProgress >= 95) {
                                            isLoadingPage = false
                                        }
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val host = request?.url?.host?.lowercase().orEmpty()
                                        val isHttps = request?.url?.scheme.equals("https", ignoreCase = true)
                                        // Allow Archive.org embed & bookreader assets inside WebView
                                        return !(isHttps && (host == "archive.org" || host.endsWith(".archive.org")))
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoadingPage = false
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isLoadingPage = false
                                            loadError = "تأكد من الاتصال بالإنترنت أو افتح الكتاب مباشرة بالقارئ الداخلي."
                                        }
                                    }
                                }
                                loadUrl(activeUrl)
                            }
                        },
                        update = { webView ->
                            val key = "$activeUrl#$reloadNonce"
                            if (webView.tag != key) {
                                webView.tag = key
                                webView.loadUrl(activeUrl)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isLoadingPage) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, islamic.border),
                                shadowElevation = 4.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "جاري تحميل عارض الكتاب...",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
