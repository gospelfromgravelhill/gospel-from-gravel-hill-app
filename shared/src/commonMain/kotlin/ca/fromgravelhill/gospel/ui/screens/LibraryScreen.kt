@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.data.Article
import ca.fromgravelhill.gospel.data.Catalog
import ca.fromgravelhill.gospel.data.Kind
import ca.fromgravelhill.gospel.data.Readable
import ca.fromgravelhill.gospel.data.Tract
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.CoverImage
import ca.fromgravelhill.gospel.ui.components.EmptyMessage
import kotlinx.coroutines.flow.MutableStateFlow

/** Which Library tab, tract topic and chart subject are showing, so other screens can open a chosen one. */
object LibraryTab {
    val selected = MutableStateFlow(0)
    val topic = MutableStateFlow<String?>(null)
    val subject = MutableStateFlow<String?>(null)

    /** The Charts tab. It shows once the website has charts. */
    const val CHARTS = 3
}

@Composable
fun LibraryScreen(navigator: Navigator) {
    val catalog = rememberCatalog()
    val selected by LibraryTab.selected.collectAsStateWithLifecycle()
    val titles = listOfNotNull("Tracts", "Articles", "Books", "Charts".takeIf { catalog.charts.isNotEmpty() })
    val tab = selected.coerceIn(0, titles.lastIndex)

    ScreenScaffold(
        title = "Library",
        actions = {
            IconButton(onClick = { navigator.open(Routes.SEARCH) }) { Icon(Icons.Filled.Search, contentDescription = "Search") }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                titles.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { LibraryTab.selected.value = i }, text = { Text(t) })
                }
            }
            when (tab) {
                0 -> TractsTab(catalog, navigator)
                1 -> ArticlesTab(catalog, navigator)
                LibraryTab.CHARTS -> ChartsTab(catalog, navigator)
                else -> BooksTab(catalog, navigator)
            }
        }
    }
}

@Composable
private fun TractsTab(catalog: Catalog, navigator: Navigator) {
    var query by rememberSaveable { mutableStateOf("") }
    val topic by LibraryTab.topic.collectAsStateWithLifecycle()
    var language by rememberSaveable { mutableStateOf<String?>(null) }
    var format by rememberSaveable { mutableStateOf<String?>(null) }
    var newest by rememberSaveable { mutableStateOf(false) }

    val topics = remember(catalog) { catalog.tracts.flatMap { it.topics }.distinct().sorted() }
    val languages = remember(catalog) {
        catalog.tracts.groupingBy { it.language }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.key == "English" }.thenBy { it.key })
            .map { it.key }
    }
    val formats = remember(catalog) { catalog.tracts.map { it.format }.distinct().sorted() }
    val shown = remember(catalog, query, topic, language, format, newest) {
        val words = query.trim().lowercase().split(" ").filter { it.isNotBlank() }
        catalog.tracts
            .filter { t -> topic.let { it == null || t.topics.contains(it) } }
            .filter { language == null || it.language == language }
            .filter { format == null || it.format == format }
            .filter { t -> words.isEmpty() || t.searchText.let { text -> words.all { text.contains(it) } } }
            .let { list -> if (newest) list.sortedByDescending { it.sort } else list }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 108.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                SearchField(query, "Title, topic or Bible verse") { query = it }
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (topics.isNotEmpty()) {
                        ChoiceChip("Topic", topic, topics, "All topics") { LibraryTab.topic.value = it }
                    }
                    ChoiceChip("Language", language, languages, "All languages") { language = it }
                    ChoiceChip("Format", format, formats, "All formats") { format = it }
                    FilterChip(selected = newest, onClick = { newest = !newest }, label = { Text("Newest first") })
                }
                Text(
                    if (shown.size == 1) "1 tract" else "${shown.size} tracts",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyMessage("No tracts match", "Try fewer words, or clear the filters.")
            }
        }
        items(shown, key = { it.id }) { tract ->
            CoverTile(tract, subtitle = tractTag(tract)) { navigator.open(Routes.item(Kind.TRACT, tract.id)) }
        }
    }
}

private fun tractTag(t: Tract): String = listOfNotNull(
    t.language.takeIf { it != "English" },
    t.format.takeIf { it != "Tract" },
).joinToString(" · ")

@Composable
private fun ArticlesTab(catalog: Catalog, navigator: Navigator) {
    var query by rememberSaveable { mutableStateOf("") }
    var author by rememberSaveable { mutableStateOf<String?>(null) }
    var series by rememberSaveable { mutableStateOf<String?>(null) }

    val authors = remember(catalog) { catalog.articles.map { it.author }.filter { it.isNotBlank() }.distinct().sorted() }
    val seriesList = remember(catalog) { catalog.articles.mapNotNull { it.series }.distinct().sorted() }
    val shown = remember(catalog, query, author, series) {
        val q = query.trim().lowercase()
        val list = catalog.articles
            .filter { author == null || it.author == author }
            .filter { series == null || it.series == series }
            .filter { q.isEmpty() || "${it.title} ${it.author} ${it.series ?: ""}".lowercase().contains(q) }
        if (series != null) list.sortedBy { it.part ?: Int.MAX_VALUE } else list
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SearchField(query, "Search articles") { query = it }
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChoiceChip("Author", author, authors, "All authors") { author = it }
                    ChoiceChip("Series", series, seriesList, "All series") { series = it }
                }
                Text(
                    "${shown.size} articles",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
            }
        }
        if (shown.isEmpty()) {
            item { EmptyMessage("No articles match", "Try fewer words, or clear the filters.") }
        }
        items(shown, key = { it.id }) { article ->
            ArticleRow(article) { navigator.open(Routes.item(Kind.ARTICLE, article.id)) }
        }
    }
}

@Composable
fun ArticleRow(article: Article, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        leadingContent = { CoverImage(article.cover, article.title, Modifier.width(48.dp), corner = 6.dp) },
        headlineContent = { Text(article.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val series = article.series?.let { s -> if (article.part != null) "$s, part ${article.part}" else s }
            Text(
                listOfNotNull(article.author.ifBlank { null }, series).joinToString(" · "),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun BooksTab(catalog: Catalog, navigator: Navigator) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(catalog.books, key = { it.id }) { book ->
            CoverTile(book, subtitle = listOfNotNull(book.author, if (book.tracks.isNotEmpty()) "Audiobook" else null).joinToString(" · ")) {
                navigator.open(Routes.item(Kind.BOOK, book.id))
            }
        }
    }
}

@Composable
private fun ChartsTab(catalog: Catalog, navigator: Navigator) {
    var query by rememberSaveable { mutableStateOf("") }
    val subject by LibraryTab.subject.collectAsStateWithLifecycle()
    var newest by rememberSaveable { mutableStateOf(false) }

    val subjects = remember(catalog) { catalog.charts.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted() }
    val shown = remember(catalog, query, subject, newest) {
        val words = query.trim().lowercase().split(" ").filter { it.isNotBlank() }
        catalog.charts
            .filter { c -> subject.let { it == null || c.subject == it } }
            .filter { c -> words.isEmpty() || c.searchText.let { text -> words.all { text.contains(it) } } }
            .let { list -> if (newest) list.sortedByDescending { it.sort } else list.sortedBy { inOrder(it.title) } }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                SearchField(query, "Title, subject or Bible book") { query = it }
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (subjects.isNotEmpty()) {
                        ChoiceChip("Subject", subject, subjects, "All subjects") { LibraryTab.subject.value = it }
                    }
                    FilterChip(selected = newest, onClick = { newest = !newest }, label = { Text("Newest first") })
                }
                Text(
                    if (shown.size == 1) "1 chart" else "${shown.size} charts",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyMessage("No charts match", "Try fewer words, or clear the filters.")
            }
        }
        items(shown, key = { it.id }) { chart ->
            CoverTile(chart, subtitle = chart.subject) { navigator.open(Routes.item(Kind.CHART, chart.id)) }
        }
    }
}

/** Puts "Kings 2" before "Kings 10". */
private fun inOrder(title: String): String =
    title.lowercase().replace(Regex("\\d+")) { it.value.padStart(6, '0') }

@Composable
fun CoverTile(item: Readable, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        CoverImage(item.cover, item.title, Modifier.fillMaxWidth(), wide = item.kind == Kind.CHART)
        Spacer(Modifier.height(6.dp))
        Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotBlank()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SearchField(value: String, placeholder: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Clear, contentDescription = "Clear search") }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
    )
}

@Composable
fun ChoiceChip(label: String, value: String?, options: List<String>, allLabel: String, onSelect: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = value != null,
            onClick = { open = true },
            label = { Text(value ?: label, maxLines = 1) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(allLabel) }, onClick = { onSelect(null); open = false })
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); open = false })
            }
        }
    }
}
