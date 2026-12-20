package ca.fromgravelhill.gospel.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.NewContentAlerts
import ca.fromgravelhill.gospel.data.Offline
import ca.fromgravelhill.gospel.data.SendFile
import kotlinx.coroutines.CancellationException
import ca.fromgravelhill.gospel.gospelApp
import kotlinx.coroutines.launch

/** Save for offline / Saving 40% / Saved on phone. Works for one PDF or a set of recordings. */
@Composable
fun SaveButton(ref: ItemRef, urls: List<String>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.gospelApp
    val scope = rememberCoroutineScope()
    val progress by Offline.progress.collectAsStateWithLifecycle()
    val changes by Offline.changes.collectAsStateWithLifecycle()
    var confirmRemove by remember { mutableStateOf(false) }
    if (urls.isEmpty()) return

    val savedCount = remember(changes, progress, urls) { urls.count { Offline.isSaved(context, it) } }
    val active = urls.mapNotNull { progress[it] }
    val overall = (savedCount + active.sum()) / urls.size

    when {
        savedCount == urls.size -> OutlinedButton(onClick = { confirmRemove = true }, modifier = modifier) {
            Icon(Icons.Filled.DownloadDone, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Saved on phone")
        }
        active.isNotEmpty() -> OutlinedButton(onClick = { confirmRemove = true }, modifier = modifier) {
            CircularProgressIndicator(progress = { overall }, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("Saving… ${(overall * 100).toInt()}%")
        }
        else -> OutlinedButton(
            onClick = {
                urls.forEach { Offline.save(context, it) }
                scope.launch { app.prefs.setOffline(ref, true) }
            },
            modifier = modifier,
        ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (savedCount > 0) "Save the rest" else "Save for offline")
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove from your phone?") },
            text = { Text("You can save it again at any time. It will still be available online.") },
            confirmButton = {
                TextButton(onClick = {
                    urls.forEach { Offline.remove(context, it) }
                    scope.launch { app.prefs.setOffline(ref, false) }
                    confirmRemove = false
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Keep") } },
        )
    }
}

/** Sends the PDF file itself to another app. Downloads it first if it isn't on the phone yet. */
@Composable
fun SendPdfButton(title: String, pdfUrl: String, pageUrl: String, label: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = {
            if (!busy) {
                busy = true
                scope.launch {
                    try {
                        SendFile.sendPdf(context, title, pdfUrl, pageUrl)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, "The file could not be downloaded. Check your connection and try again.", Toast.LENGTH_LONG).show()
                    } finally {
                        busy = false
                    }
                }
            }
        },
        enabled = !busy,
        modifier = modifier,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(if (busy) "Preparing…" else label)
    }
}

@Composable
fun FavouriteButton(ref: ItemRef) {
    val app = LocalContext.current.gospelApp
    val scope = rememberCoroutineScope()
    val favourites by app.prefs.favourites.collectAsStateWithLifecycle(initialValue = emptySet())
    val isFav = ref.key() in favourites
    IconButton(onClick = { scope.launch { app.prefs.toggleFavourite(ref) } }) {
        Icon(
            if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (isFav) "Remove from favourites" else "Add to favourites",
            tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Turns new-content alerts on or off, asking Android for permission to show notices when needed. */
@Composable
fun rememberAlertSwitch(): (Boolean) -> Unit {
    val context = LocalContext.current
    val catalog by context.gospelApp.catalog.catalog.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        NewContentAlerts.setEnabled(context, granted, catalog)
        if (!granted) {
            Toast.makeText(context, "Notices are off. You can allow them later in your phone's settings for this app.", Toast.LENGTH_LONG).show()
        }
    }
    return { on ->
        when {
            !on -> NewContentAlerts.setEnabled(context, false, catalog)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NewContentAlerts.canNotify(context) ->
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> NewContentAlerts.setEnabled(context, true, catalog)
        }
    }
}
