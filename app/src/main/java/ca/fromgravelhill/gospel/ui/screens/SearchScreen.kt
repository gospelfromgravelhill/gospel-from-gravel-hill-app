@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ca.fromgravelhill.gospel.data.AudioSession
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.Kind
import ca.fromgravelhill.gospel.data.PlayQueueItem
import ca.fromgravelhill.gospel.data.Readable
import ca.fromgravelhill.gospel.gospelApp
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.CoverImage
import ca.fromgravelhill.gospel.ui.components.EmptyMessage
import ca.fromgravelhill.gospel.ui.components.SectionTitle

private data class TrackHit(val session: AudioSession, val index: Int)

/** Searches every tract, article, book, message series and recording title. */
@Composable
fun SearchScreen(navigator: Navigator) {
    val catalog = rememberCatalog()
    val app = LocalContext.current.gospelApp
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val words = query.trim().lowercase().split(" ").filter { it.isNotBlank() }
    fun matches(text: String): Boolean {
        val t = text.lowercase()
        return words.all { t.contains(it) }
    }

    val readables: List<Readable> = remember(catalog, query) {
        if (words.isEmpty()) emptyList()
        else (catalog.tracts + catalog.articles + catalog.books).filter { r ->
            val extra = when (r) {
                is ca.fromgravelhill.gospel.data.Tract -> "${r.language} ${r.format}"
                is ca.fromgravelhill.gospel.data.Article -> r.series ?: ""
                else -> ""
            }
            matches("${r.title} ${r.author} $extra")
        }
    }
    val sessions = remember(catalog, query) {
        if (words.isEmpty()) emptyList() else catalog.audioSessions.filter { matches(it.title) }
    }
    val tracks = remember(catalog, query) {
        if (words.isEmpty()) emptyList()
        else catalog.audioSessions.flatMap { s ->
            s.tracks.mapIndexedNotNull { i, t -> if (matches("${t.title} ${s.title}")) TrackHit(s, i) else null }
        }.take(60)
    }

    androidx.compose.material3.Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = navigator::back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                SearchField(
                    value = query,
                    placeholder = "Search titles, authors and speakers",
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 8.dp)
                        .focusRequester(focus),
                ) { query = it }
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (words.isEmpty()) {
                item { EmptyMessage("Search everything", "Type a title, an author, a speaker, a language or a Bible book.") }
                return@LazyColumn
            }
            if (readables.isEmpty() && sessions.isEmpty() && tracks.isEmpty()) {
                item { EmptyMessage("Nothing found", "Try fewer or different words.") }
            }
            if (readables.isNotEmpty()) {
                item { SectionTitle("Reading (${readables.size})") }
                items(readables.take(80), key = { it.kind + it.id }) { r ->
                    ListItem(
                        modifier = Modifier.clickable { navigator.open(Routes.item(r.kind, r.id)) },
                        leadingContent = { CoverImage(r.cover, r.title, Modifier.width(40.dp), corner = 5.dp) },
                        headlineContent = { Text(r.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            val kind = when (r.kind) {
                                Kind.TRACT -> "Tract"
                                Kind.ARTICLE -> "Article"
                                else -> "Book"
                            }
                            Text(listOfNotNull(kind, r.author.ifBlank { null }).joinToString(" · "), maxLines = 1)
                        },
                    )
                }
            }
            if (sessions.isNotEmpty()) {
                item { SectionTitle("Audio series (${sessions.size})") }
                items(sessions.take(60), key = { "s" + it.id }) { s ->
                    SessionRow(s) { navigator.open(Routes.session(s.id)) }
                }
            }
            if (tracks.isNotEmpty()) {
                item { SectionTitle("Recordings") }
                items(tracks, key = { "t" + it.session.id + it.index }) { hit ->
                    val track = hit.session.tracks[hit.index]
                    ListItem(
                        modifier = Modifier.clickable {
                            val queue = hit.session.tracks.map {
                                PlayQueueItem(it.title, it.url, hit.session.displayTitle, ItemRef(Kind.AUDIO, hit.session.id).key())
                            }
                            app.player.play(queue, hit.index)
                        },
                        leadingContent = { Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        headlineContent = { Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(hit.session.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }
    }
}
