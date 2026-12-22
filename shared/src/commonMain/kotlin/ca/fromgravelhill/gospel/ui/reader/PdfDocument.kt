package ca.fromgravelhill.gospel.ui.reader

import androidx.compose.ui.graphics.ImageBitmap

/**
 * One PDF opened for reading. Android draws pages with its built-in PdfRenderer;
 * iPhone draws them with Apple's PDFKit (iosApp/iosApp/AppBridge.swift).
 */
interface PdfDocument {
    val pageCount: Int

    /** Width divided by height for a page. */
    fun aspect(index: Int): Float

    /** Draws one page [widthPx] wide on a white background. */
    suspend fun render(index: Int, widthPx: Int): ImageBitmap?

    suspend fun close()
}
