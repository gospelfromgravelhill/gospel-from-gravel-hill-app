package ca.fromgravelhill.gospel.data

import ca.fromgravelhill.gospel.AppServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.SYSTEM

/**
 * Sends the PDF or picture itself (not just a link) to another app, such as WhatsApp, Messages or email,
 * so a tract can be handed on to someone who may not open a website.
 */
object SendFile {

    /** Makes a copy with a readable file name and opens the share sheet. Throws if it can't download the file. */
    suspend fun sendPdf(app: AppServices, title: String, pdfUrl: String, pageUrl: String) {
        val offline = app.offline
        val fs = FileSystem.SYSTEM
        val copy = withContext(Dispatchers.IO) {
            val source = offline.localCopy(pdfUrl) ?: offline.cachedFile(pdfUrl).also { offline.download(pdfUrl, it) }
            val dir = offline.shareDir
            fs.list(dir).forEach { fs.delete(it, mustExist = false) }
            val target = dir / (safeName(title) + "." + FileType.ending(pdfUrl))
            fs.copy(source, target)
            target
        }
        app.platform.shareFile(copy.toString(), FileType.mime(pdfUrl), title, "$title\n$pageUrl")
    }

    fun safeName(title: String): String =
        title.replace(Regex("[\\\\/:*?\"<>|]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(80)
            .ifBlank { "Gospel tract" }
}
