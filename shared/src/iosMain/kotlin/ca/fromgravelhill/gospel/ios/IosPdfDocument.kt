package ca.fromgravelhill.gospel.ios

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import ca.fromgravelhill.gospel.ui.reader.PdfDocument
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.posix.memcpy

/** A PDF drawn page by page by the Swift side (PDFKit), shown by the shared reader. */
class IosPdfDocument private constructor(
    private val bridge: IosBridge,
    private val handle: Int,
) : PdfDocument {
    private val lock = Mutex()
    private var closed = false
    override val pageCount: Int = bridge.pdfPageCount(handle)
    private val aspects = FloatArray(pageCount) { bridge.pdfPageAspect(handle, it) }

    override fun aspect(index: Int): Float = aspects.getOrElse(index) { 0.7f }.coerceIn(0.2f, 20f)

    override suspend fun render(index: Int, widthPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (closed) return@withLock null
            val w = widthPx.coerceIn(200, 2000)
            val h = (w / aspect(index)).toInt().coerceAtLeast(1)
            val data = bridge.pdfRenderPage(handle, index, w, h) ?: return@withLock null
            val bytes = data.toByteArray()
            if (bytes.isEmpty()) return@withLock null
            runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
        }
    }

    override suspend fun close() = lock.withLock {
        if (!closed) {
            closed = true
            bridge.pdfClose(handle)
        }
    }

    companion object {
        fun open(bridge: IosBridge, path: String): IosPdfDocument? {
            val handle = bridge.pdfOpen(path)
            if (handle < 0) return null
            if (bridge.pdfPageCount(handle) <= 0) {
                bridge.pdfClose(handle)
                return null
            }
            return IosPdfDocument(bridge, handle)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
internal fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val bytes = ByteArray(size)
    if (size > 0) {
        bytes.usePinned { pinned -> memcpy(pinned.addressOf(0), this.bytes, length) }
    }
    return bytes
}
