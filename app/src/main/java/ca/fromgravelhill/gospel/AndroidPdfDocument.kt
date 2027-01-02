package ca.fromgravelhill.gospel

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import ca.fromgravelhill.gospel.ui.reader.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Opens one PDF with Android's built-in PDF renderer. All rendering goes through one lock. */
class AndroidPdfDocument private constructor(
    private val fd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) : PdfDocument {
    private val lock = Mutex()
    override val pageCount: Int = renderer.pageCount
    private val aspects: FloatArray = FloatArray(pageCount) { i ->
        val page = renderer.openPage(i)
        try {
            if (page.height > 0) page.width.toFloat() / page.height else 0.7f
        } finally {
            page.close()
        }
    }
    private var closed = false

    override fun aspect(index: Int) = aspects.getOrElse(index) { 0.7f }.coerceIn(0.2f, 20f)

    override suspend fun render(index: Int, widthPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (closed) return@withLock null
            val page = renderer.openPage(index)
            try {
                val w = widthPx.coerceIn(200, 2000)
                val h = (w / aspect(index)).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(AndroidColor.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap.asImageBitmap()
            } finally {
                page.close()
            }
        }
    }

    override suspend fun close() = lock.withLock {
        if (!closed) {
            closed = true
            runCatching { renderer.close() }
            runCatching { fd.close() }
        }
        Unit
    }

    companion object {
        fun open(file: File): AndroidPdfDocument? = runCatching {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                AndroidPdfDocument(fd, PdfRenderer(fd))
            } catch (e: Exception) {
                fd.close()
                throw e
            }
        }.getOrNull()
    }
}

/**
 * A chart that is a picture, shown as a single page. It is read at about the size it will be shown,
 * so a very large picture doesn't fill the phone's memory.
 */
class AndroidPicture private constructor(private val file: File, private val width: Int, private val height: Int) : PdfDocument {
    override val pageCount = 1

    override fun aspect(index: Int) = (width.toFloat() / height).coerceIn(0.2f, 20f)

    override suspend fun render(index: Int, widthPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        var sample = 1
        while (width / (sample * 2) >= widthPx || width.toLong() * height / (sample.toLong() * sample) > MAX_PIXELS) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }

    override suspend fun close() = Unit

    companion object {
        private const val MAX_PIXELS = 12_000_000L

        fun open(file: File): AndroidPicture? {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, size)
            return if (size.outWidth > 0 && size.outHeight > 0) AndroidPicture(file, size.outWidth, size.outHeight) else null
        }
    }
}
