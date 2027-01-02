@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ca.fromgravelhill.gospel.data.Article
import ca.fromgravelhill.gospel.data.Book
import ca.fromgravelhill.gospel.data.Chart
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.Kind
import ca.fromgravelhill.gospel.data.PlayQueueItem
import ca.fromgravelhill.gospel.data.Tract
import ca.fromgravelhill.gospel.gospelApp
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.CoverImage
import ca.fromgravelhill.gospel.ui.components.FavouriteButton
import ca.fromgravelhill.gospel.ui.components.SaveButton
import ca.fromgravelhill.gospel.ui.components.SectionTitle
import ca.fromgravelhill.gospel.ui.components.SendPdfButton
import ca.fromgravelhill.gospel.ui.components.formatDate
import ca.fromgravelhill.gospel.ui.components.openWeb
import ca.fromgravelhill.gospel.ui.components.shareLink

/** Details for a tract, article, book or chart, with Read, Save and Share. */
@Composable
fun ItemScreen(navigator: Navigator, kind: String, id: String) {
    val catalog = rememberCatalog()
    val context = LocalContext.current
    val doc = catalog.readable(kind, id) ?: return NotFound(navigator)
    val ref = ItemRef(kind, id)
    val kindLabel = Kind.label(kind)

    ScreenScaffold(
        title = kindLabel,
        onBack = navigator::back,
        actions = {
            FavouriteButton(ref)
            IconButton(onClick = { shareLink(context, doc.title, doc.url) }) {
                Icon(Icons.Filled.Share, contentDescription = "Share")
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                if (doc is Chart) {
                    // A chart is wide, so it goes above its title in place of a small cover beside it.
                    CoverImage(
                        doc.cover,
                        doc.title,
                        Modifier
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .clickable { navigator.open(Routes.reader(kind, id)) },
                        wide = true,
                    )
                }
                Row(Modifier.padding(16.dp)) {
                    if (doc !is Chart) {
                        CoverImage(
                            doc.cover,
                            doc.title,
                            Modifier
                                .width(136.dp)
                                .clickable { navigator.open(Routes.reader(kind, id)) },
                        )
                        Spacer(Modifier.width(16.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(doc.title, style = MaterialTheme.typography.headlineSmall)
                        if (doc.author.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("by ${doc.author}", style = MaterialTheme.typography.bodyLarge)
                        }
                        Spacer(Modifier.height(8.dp))
                        val facts = buildList {
                            when (doc) {
                                is Tract -> {
                                    add(doc.language)
                                    if (doc.format != "Tract") add(doc.format)
                                }
                                is Article -> doc.series?.let { s -> add(if (doc.part != null) "$s, part ${doc.part}" else s) }
                                is Book -> {
                                    doc.pages?.let { add("$it pages") }
                                    if (doc.tracks.isNotEmpty()) add("Audiobook")
                                }
                            }
                            if (doc.date.isNotBlank()) add("Added ${formatDate(doc.date)}")
                        }
                        facts.forEach {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (doc is Tract && (doc.description.isNotBlank() || doc.scripture.isNotBlank() || doc.topics.isNotEmpty())) {
                item { TractSummary(doc, navigator) }
            }

            if (doc is Chart && (doc.description.isNotBlank() || doc.scripture.isNotBlank() || doc.subject.isNotBlank())) {
                item { ChartSummary(doc, navigator) }
            }

            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { navigator.open(Routes.reader(kind, id)) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                doc is Chart -> "Open the chart"
                                doc is Book && doc.pdfLabel.isNotBlank() -> "Read ${doc.pdfLabel.removeSuffix(" (PDF)")}"
                                else -> "Read"
                            },
                        )
                    }
                    SendPdfButton(
                        title = doc.title,
                        pdfUrl = doc.pdf,
                        pageUrl = doc.url,
                        label = "Send this ${kindLabel.lowercase()}",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SaveButton(ref, listOf(doc.pdf) + ((doc as? Book)?.files?.map { it.url } ?: emptyList()), Modifier.fillMaxWidth())
                    TextButton(onClick = { openWeb(context, doc.url) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open on the website")
                    }
                }
            }

            when (doc) {
                is Book -> bookExtras(doc, navigator)
                is Article -> doc.series?.let { series ->
                    val parts = catalog.seriesParts(series)
                    if (parts.size > 1) {
                        item { SectionTitle("In this series") }
                        items(parts, key = { it.id }) { part ->
                            val current = part.id == doc.id
                            ListItem(
                                modifier = Modifier.clickable(enabled = !current) { navigator.open(Routes.item(Kind.ARTICLE, part.id)) },
                                colors = ListItemDefaults.colors(
                                    containerColor = if (current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                ),
                                leadingContent = {
                                    Text(
                                        part.part?.toString() ?: "•",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(28.dp),
                                    )
                                },
                                headlineContent = { Text(part.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { if (current) Text("You are here") },
                            )
                        }
                    }
                }
                is Tract -> {
                    val base = doc.title.substringBefore(" (").trim().lowercase()
                    val others = catalog.tracts.filter { it.id != doc.id && it.title.substringBefore(" (").trim().lowercase() == base }
                    if (others.isNotEmpty()) {
                        item { SectionTitle("Also available") }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(others, key = { it.id }) { other ->
                                    Column(Modifier.width(104.dp)) {
                                        CoverTile(other, subtitle = listOf(other.language, other.format).joinToString(" · ")) {
                                            navigator.open(Routes.item(Kind.TRACT, other.id))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What the tract is about, its main Bible references, and its topics (tap one to see the others). */
@Composable
private fun TractSummary(tract: Tract, navigator: Navigator) {
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (tract.description.isNotBlank()) {
            Text(tract.description, style = MaterialTheme.typography.bodyLarge)
        }
        if (tract.scripture.isNotBlank()) {
            Text(tract.scripture, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (tract.topics.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tract.topics.forEach { topic ->
                    SuggestionChip(
                        onClick = {
                            LibraryTab.selected.value = 0
                            LibraryTab.topic.value = topic
                            navigator.freshTab(Routes.LIBRARY)
                        },
                        label = { Text(topic) },
                    )
                }
            }
        }
    }
}

/** What the chart is about, its Bible references, and its subject (tap it to see the others). */
@Composable
private fun ChartSummary(chart: Chart, navigator: Navigator) {
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (chart.description.isNotBlank()) {
            Text(chart.description, style = MaterialTheme.typography.bodyLarge)
        }
        if (chart.scripture.isNotBlank()) {
            Text(chart.scripture, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (chart.subject.isNotBlank()) {
            SuggestionChip(
                onClick = {
                    LibraryTab.selected.value = LibraryTab.CHARTS
                    LibraryTab.subject.value = chart.subject
                    navigator.freshTab(Routes.LIBRARY)
                },
                label = { Text(chart.subject) },
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.bookExtras(book: Book, navigator: Navigator) {
    if (book.files.isNotEmpty()) {
        item { SectionTitle("More to read") }
        itemsIndexed(book.files) { index, file ->
            ListItem(
                modifier = Modifier.clickable { navigator.open(Routes.reader(Kind.BOOK, book.id, index + 1)) },
                leadingContent = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                headlineContent = { Text(file.label) },
            )
        }
    }
    if (book.tracks.isNotEmpty()) {
        item {
            SectionTitle("Audiobook") {
                PlayAllButton(book)
            }
        }
        var lastSection: String? = null
        book.tracks.forEachIndexed { index, track ->
            if (track.section != null && track.section != lastSection) {
                lastSection = track.section
                val heading = track.section ?: ""
                item(key = "section-$index") {
                    Text(
                        heading,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
            }
            item(key = "track-$index") {
                BookTrackRow(book, index)
                HorizontalDivider(Modifier.padding(start = 72.dp))
            }
        }
    }
}

@Composable
private fun PlayAllButton(book: Book) {
    val app = LocalContext.current.gospelApp
    TextButton(onClick = { app.player.play(book.queue(), 0) }) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(4.dp))
        Text("Play all")
    }
}

@Composable
private fun BookTrackRow(book: Book, index: Int) {
    val app = LocalContext.current.gospelApp
    val track = book.tracks[index]
    ListItem(
        modifier = Modifier.clickable { app.player.play(book.queue(), index) },
        leadingContent = { Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = null,
    )
}

private fun Book.queue(): List<PlayQueueItem> =
    tracks.map { PlayQueueItem(title = it.title, url = it.url, album = title, ref = ItemRef(Kind.BOOK, id).key()) }
