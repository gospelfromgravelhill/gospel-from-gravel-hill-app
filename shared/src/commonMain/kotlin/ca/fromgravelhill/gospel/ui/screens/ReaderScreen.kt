@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import ca.fromgravelhill.gospel.LocalApp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ca.fromgravelhill.gospel.data.Book
import ca.fromgravelhill.gospel.data.FileType
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.components.openWeb
import ca.fromgravelhill.gospel.ui.components.shareLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import androidx.compose.ui.graphics.ImageBitmap
import ca.fromgravelhill.gospel.data.SendFile
import ca.fromgravelhill.gospel.ui.reader.PdfDocument
import okio.Path
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface ReaderState {
    data class Loading(val progress: Float) : ReaderState
    data class Ready(val file: Path, val startPage: Int) : ReaderState
    data class Failed(val message: String) : ReaderState
}

/** Reads a PDF or a picture inside the app, page by page. Pinch or double-tap to zoom. */
@Composable
fun ReaderScreen(navigator: Navigator, kind: String, id: String, fileIndex: Int) {
    val catalog = rememberCatalog()
    val app = LocalApp.current
    val doc = catalog.readable(kind, id) ?: return NotFound(navigator)
    val extra = if (fileIndex > 0) (doc as? Book)?.files?.getOrNull(fileIndex - 1) else null
    val url = extra?.url ?: doc.pdf
    val title = if (extra != null) "${doc.title} – ${extra.label}" else doc.title

    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(url) { mutableStateOf<ReaderState>(ReaderState.Loading(0f)) }

    LaunchedEffect(url, attempt) {
        state = ReaderState.Loading(0f)
        app.prefs.setLastRead(ItemRef(kind, id))
        val start = app.prefs.page(url)
        val local = app.offline.localCopy(url)
        if (local != null) {
            state = ReaderState.Ready(local, start)
            return@LaunchedEffect
        }
        val target = app.offline.cachedFile(url)
        state = try {
            app.offline.download(url, target) { p -> state = ReaderState.Loading(p) }
            ReaderState.Ready(target, start)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ReaderState.Failed("This could not be downloaded. Check your internet connection and try again.")
        }
    }

    val current = state
    ScreenScaffold(
        title = title,
        onBack = navigator::back,
        actions = {
            IconButton(onClick = { shareLink(app, doc.title, doc.url) }) {
                Icon(Icons.Filled.Share, contentDescription = "Share")
            }
            if (current is ReaderState.Ready) {
                IconButton(onClick = {
                    scope.launch {
                        runCatching { SendFile.sendPdf(app, title, url, doc.url) }
                            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send the file")
                }
                IconButton(onClick = { app.platform.openInOtherApp(current.file.toString(), FileType.mime(url), url) }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in another app")
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            when (current) {
                is ReaderState.Loading -> Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Opening…", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    if (current.progress > 0f) {
                        LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.width(220.dp))
                    } else {
                        LinearProgressIndicator(modifier = Modifier.width(220.dp))
                    }
                }
                is ReaderState.Failed -> Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(current.message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { attempt++ }) { Text("Try again") }
                    TextButton(onClick = { openWeb(app, url) }) { Text("Open in the browser") }
                }
                is ReaderState.Ready -> PdfPages(
                    file = current.file,
                    startPage = current.startPage,
                    onPage = { page -> app.prefs.savePage(url, page) },
                    onBroken = {
                        // A damaged copy: remove it so the next try downloads it again.
                        if (app.offline.isInReadingCache(current.file)) app.offline.delete(current.file)
                        state = ReaderState.Failed("This file could not be opened. Please try again.")
                    },
                )
            }
        }
    }
}

@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun PdfPages(file: Path, startPage: Int, onPage: suspend (Int) -> Unit, onBroken: () -> Unit) {
    val app = LocalApp.current
    val pdf by produceState<PdfDocument?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) { app.platform.openPdf(file.toString()) }
        if (value == null) onBroken()
    }
    val doc = pdf
    val appScope = app.scope
    DisposableEffect(doc) {
        onDispose {
            if (doc != null) appScope.launch(Dispatchers.IO) { doc.close() }
        }
    }
    if (doc == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startPage.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0)))
    var scale by remember { mutableFloatStateOf(1f) }
    val renderScale = when {
        scale < 1.5f -> 1f
        scale < 2.5f -> 2f
        else -> 3f
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .debounce(800)
            .collect { onPage(it) }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Two fingers zoom; one finger scrolls as usual.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2) {
                            val zoom = event.calculateZoom()
                            if (zoom != 1f) {
                                scale = (scale * zoom).coerceIn(1f, 4f)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { scale = if (scale > 1.2f) 1f else 2.2f })
            },
    ) {
        val density = LocalDensity.current
        val viewWidth = maxWidth
        val pageWidthPx = with(density) { (viewWidth - 16.dp).toPx() }.toInt()
        val horizontal = rememberScrollState()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxHeight()
                .horizontalScroll(horizontal, enabled = scale > 1.01f)
                .width(viewWidth * scale),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(count = doc.pageCount, key = { it }) { index ->
                PdfPage(doc, index, (pageWidthPx * renderScale).toInt())
            }
        }

        val page = listState.firstVisibleItemIndex + 1
        if (doc.pageCount > 1) Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f),
        ) {
            Text(
                "Page $page of ${doc.pageCount}",
                color = MaterialTheme.colorScheme.inverseOnSurface,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun PdfPage(doc: PdfDocument, index: Int, widthPx: Int) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, doc, index, widthPx) {
        value = doc.render(index, widthPx)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(doc.aspect(index))
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        if (b != null) {
            Image(
                bitmap = b,
                contentDescription = "Page ${index + 1}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
        }
    }
}
