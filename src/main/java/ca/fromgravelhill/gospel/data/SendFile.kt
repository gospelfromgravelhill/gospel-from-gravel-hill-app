package ca.fromgravelhill.gospel.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Sends the PDF or picture itself (not just a link) to another app, such as WhatsApp, Messages or email,
 * so a tract can be handed on to someone who may not open a website.
 */
object SendFile {

    /** Makes a copy with a readable file name and opens the share sheet. Throws if it can't download the file. */
    suspend fun sendPdf(context: Context, title: String, pdfUrl: String, pageUrl: String) {
        val source: File = withContext(Dispatchers.IO) {
            val local: File? = Offline.localCopy(context, pdfUrl)
            if (local != null) {
                local
            } else {
                val fresh: File = Offline.cachedFile(context, pdfUrl)
                Offline.download(pdfUrl, fresh)
                fresh
            }
        }
        val copy = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, safeName(title) + "." + FileType.ending(pdfUrl)).also { source.copyTo(it, overwrite = true) }
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", copy)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = FileType.mime(pdfUrl)
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$pageUrl")
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Send \"$title\"")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(chooser)
    }

    private fun safeName(title: String): String =
        title.replace(Regex("[\\\\/:*?\"<>|]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(80)
            .ifBlank { "Gospel tract" }
}
