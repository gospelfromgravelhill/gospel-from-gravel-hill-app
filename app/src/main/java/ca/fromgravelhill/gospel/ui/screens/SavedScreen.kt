@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.data.Catalog
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.Kind
import ca.fromgravelhill.gospel.gospelApp
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.AudioTile
import ca.fromgravelhill.gospel.ui.components.CoverImage
import ca.fromgravelhill.gospel.ui.components.EmptyMessage

/** Favourites and everything saved for offline use. */
@Composable
fun SavedScreen(navigator: Navigator) {
    val app = LocalContext.current.gospelApp
    val catalog = rememberCatalog()
    val favourites by app.prefs.favourites.collectAsStateWithLifecycle(initialValue = emptySet())
    val offline by app.prefs.offlineItems.collectAsStateWithLifecycle(initialValue = emptySet())
    var tab by rememberSaveable { mutableIntStateOf(0) }

    ScreenScaffold(title = "Saved") { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Favourites") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("On this phone") })
                }
            }
            val keys = (if (tab == 0) favourites else offline).mapNotNull { ItemRef.parse(it) }
                .filter { exists(catalog, it) }
                .sortedBy { titleOf(catalog, it).lowercase() }
            if (keys.isEmpty()) {
                item {
                    if (tab == 0) {
                        EmptyMessage(
                            "No favourites yet",
                            "Tap the heart on any tract, article, book or message to find it here quickly.",
                        )
                    } else {
                        EmptyMessage(
                            "Nothing saved on this phone yet",
                            "Tap Save for offline on anything you want to read or hear without internet.",
                        )
                    }
                }
            }
            items(keys, key = { it.key() }) { ref ->
                SavedRow(catalog, ref, showSaved = tab == 0 && ref.key() in offline) {
                    if (ref.kind == Kind.AUDIO) navigator.open(Routes.session(ref.id)) else navigator.open(Routes.item(ref.kind, ref.id))
                }
            }
        }
    }
}

private fun exists(catalog: Catalog, ref: ItemRef) =
    if (ref.kind == Kind.AUDIO) catalog.session(ref.id) != null else catalog.readable(ref.kind, ref.id) != null

private fun titleOf(catalog: Catalog, ref: ItemRef) =
    if (ref.kind == Kind.AUDIO) catalog.session(ref.id)?.displayTitle ?: "" else catalog.readable(ref.kind, ref.id)?.title ?: ""

@Composable
private fun SavedRow(catalog: Catalog, ref: ItemRef, showSaved: Boolean, onClick: () -> Unit) {
    val readable = catalog.readable(ref.kind, ref.id)
    val session = if (ref.kind == Kind.AUDIO) catalog.session(ref.id) else null
    val label = when (ref.kind) {
        Kind.TRACT, Kind.ARTICLE, Kind.BOOK, Kind.CHART -> Kind.label(ref.kind)
        else -> "Audio · ${session?.tracks?.size ?: 0} recordings"
    }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            if (readable != null) CoverImage(readable.cover, readable.title, Modifier.width(44.dp), corner = 6.dp, wide = ref.kind == Kind.CHART)
            else AudioTile(Modifier.size(48.dp))
        },
        headlineContent = { Text(readable?.title ?: session?.displayTitle ?: "", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(listOfNotNull(label, readable?.author?.ifBlank { null }).joinToString(" · "), maxLines = 1)
        },
        trailingContent = {
            if (showSaved) {
                Icon(
                    Icons.Filled.DownloadDone,
                    contentDescription = "Saved on this phone",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
    )
}
