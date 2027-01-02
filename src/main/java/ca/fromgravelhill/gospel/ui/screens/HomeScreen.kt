@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.R
import ca.fromgravelhill.gospel.SystemBars
import ca.fromgravelhill.gospel.data.AudioSession
import ca.fromgravelhill.gospel.data.Catalog
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.Kind
import ca.fromgravelhill.gospel.data.NewContentAlerts
import ca.fromgravelhill.gospel.data.PlayQueueItem
import ca.fromgravelhill.gospel.data.Readable
import ca.fromgravelhill.gospel.data.Settings
import ca.fromgravelhill.gospel.data.Tract
import ca.fromgravelhill.gospel.gospelApp
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.AudioTile
import ca.fromgravelhill.gospel.ui.components.CoverImage
import ca.fromgravelhill.gospel.ui.components.SendPdfButton
import ca.fromgravelhill.gospel.ui.components.formatDate
import ca.fromgravelhill.gospel.ui.components.rememberAlertSwitch
import ca.fromgravelhill.gospel.ui.theme.CapsLabel
import ca.fromgravelhill.gospel.ui.theme.FlameGold
import ca.fromgravelhill.gospel.ui.theme.Fog
import ca.fromgravelhill.gospel.ui.theme.LampGlass
import ca.fromgravelhill.gospel.ui.theme.LanternNavy
import ca.fromgravelhill.gospel.ui.theme.Literata
import ca.fromgravelhill.gospel.ui.theme.Mist
import ca.fromgravelhill.gospel.ui.theme.NavyDusk
import ca.fromgravelhill.gospel.ui.theme.Night
import ca.fromgravelhill.gospel.ui.theme.VerseStyle
import kotlinx.coroutines.launch

/**
 * Home: a lantern-lit navy header with search and the four sections, the tract of the day,
 * then shelves of the newest tracts, messages, articles and books.
 */
@Composable
fun HomeScreen(navigator: Navigator) {
    val app = LocalContext.current.gospelApp
    val context = LocalContext.current
    val catalog = rememberCatalog()
    val refreshing by app.catalog.refreshing.collectAsStateWithLifecycle()
    val settings by app.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings(welcomeDismissed = true))
    val lastRead by app.prefs.lastRead.collectAsStateWithLifecycle(initialValue = null)
    val lastListened by app.prefs.lastListened.collectAsStateWithLifecycle(initialValue = null)
    val alertsAsked by NewContentAlerts.asked.collectAsStateWithLifecycle()
    val switchAlerts = rememberAlertSwitch()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val headerShowing by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    DisposableEffect(headerShowing) {
        SystemBars.lightIcons.value = headerShowing
        onDispose { SystemBars.lightIcons.value = false }
    }

    val today = remember { java.time.LocalDate.now().toEpochDay() }
    val tractOfTheDay = remember(catalog, today) { tractForDay(catalog, today) }
    val newTracts = remember(catalog) { catalog.tracts.sortedByDescending { it.sort }.take(12) }
    val newMessages = remember(catalog) {
        catalog.audioSessions.filter { it.tracks.isNotEmpty() }.sortedByDescending { it.sort }.take(4)
    }
    val newArticles = remember(catalog) { catalog.articles.sortedByDescending { it.sort }.take(8) }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { scope.launch { app.catalog.refresh(force = true) } },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Header(
                    catalog = catalog,
                    onSearch = { navigator.open(Routes.SEARCH) },
                    onLibrary = { tab -> LibraryTab.selected.value = tab; navigator.tab(Routes.LIBRARY) },
                    onAudio = { navigator.tab(Routes.AUDIO) },
                )
            }

            if (!settings.welcomeDismissed) {
                item {
                    NoticeStrip(
                        icon = Icons.Outlined.Lightbulb,
                        text = "Tap Save on any tract, article, book or message to keep it on your phone for times without internet.",
                        onClose = { scope.launch { app.prefs.dismissWelcome() } },
                    )
                }
            } else if (!alertsAsked) {
                item {
                    NoticeStrip(
                        icon = Icons.Filled.NotificationsActive,
                        text = "Get a notice when new tracts, articles, books, charts or messages are added?",
                        onClose = { NewContentAlerts.dismissQuestion(context) },
                        action = "Turn on",
                        onAction = { switchAlerts(true) },
                    )
                }
            }

            val continueItems = listOfNotNull(
                lastRead?.let { ItemRef.parse(it) },
                lastListened?.let { ItemRef.parse(it) },
            ).filter { ref -> catalog.readable(ref.kind, ref.id) != null || (ref.kind == Kind.AUDIO && catalog.session(ref.id) != null) }
            if (continueItems.isNotEmpty()) {
                item {
                    Row(
                        Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        continueItems.forEach { ref -> ContinueChip(catalog, ref, navigator) }
                    }
                }
            }

            tractOfTheDay?.let { tract ->
                item { TractOfTheDay(tract, onOpen = { navigator.open(Routes.item(Kind.TRACT, tract.id)) }, onRead = { navigator.open(Routes.reader(Kind.TRACT, tract.id)) }) }
            }

            if (newTracts.isNotEmpty()) {
                item {
                    ShelfTitle("New tracts", "All tracts") { LibraryTab.selected.value = 0; navigator.tab(Routes.LIBRARY) }
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(newTracts, key = { it.id }) { tract ->
                            Column(Modifier.width(112.dp)) {
                                CoverTile(tract, subtitle = tract.language.takeIf { it != "English" } ?: "") {
                                    navigator.open(Routes.item(Kind.TRACT, tract.id))
                                }
                            }
                        }
                    }
                }
            }

            if (newMessages.isNotEmpty()) {
                item { ShelfTitle("Latest messages", "All audio") { navigator.tab(Routes.AUDIO) } }
                items(newMessages, key = { "m" + it.id }) { session ->
                    MessageRow(
                        session = session,
                        onOpen = { navigator.open(Routes.session(session.id)) },
                        onPlay = {
                            val ref = ItemRef(Kind.AUDIO, session.id).key()
                            app.player.play(session.tracks.map { PlayQueueItem(it.title, it.url, session.displayTitle, ref) }, 0)
                        },
                    )
                }
            }

            if (newArticles.isNotEmpty()) {
                item { ShelfTitle("New articles", "All articles") { LibraryTab.selected.value = 1; navigator.tab(Routes.LIBRARY) } }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(newArticles, key = { it.id }) { article ->
                            WideCard(article) { navigator.open(Routes.item(Kind.ARTICLE, article.id)) }
                        }
                    }
                }
            }

            if (catalog.books.isNotEmpty()) {
                item { ShelfTitle("Books", "All books") { LibraryTab.selected.value = 2; navigator.tab(Routes.LIBRARY) } }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(catalog.books, key = { it.id }) { book ->
                            Column(Modifier.width(124.dp)) {
                                CoverTile(book, subtitle = book.author) { navigator.open(Routes.item(Kind.BOOK, book.id)) }
                            }
                        }
                    }
                }
            }

            item { LampVerse() }
            item { Credit(onClick = { navigator.open(Routes.MORE) }) }
        }

        if (!headerShowing) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
            )
        }
    }
}

/** The same tract all day, a different one each day, from the English tracts. */
private fun tractForDay(catalog: Catalog, day: Long): Tract? {
    val pool = catalog.tracts.filter { it.language == "English" }.ifEmpty { catalog.tracts }
    if (pool.isEmpty()) return null
    val sorted = pool.sortedBy { it.id }
    return sorted[((day * 7919L) % sorted.size).toInt().let { if (it < 0) it + sorted.size else it }]
}

@Composable
private fun Header(catalog: Catalog, onSearch: () -> Unit, onLibrary: (Int) -> Unit, onAudio: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.verticalGradient(listOf(LanternNavy, NavyDusk))),
    ) {
        // The lantern's glow, top right.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 90.dp, y = (-40).dp)
                .size(300.dp)
                .background(Brush.radialGradient(listOf(FlameGold.copy(alpha = 0.30f), Color.Transparent))),
        )
        Image(
            painter = painterResource(R.drawable.fgh_lantern),
            contentDescription = null,
            alpha = 0.10f,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 56.dp, end = 18.dp)
                .height(150.dp),
        )
        Column(
            Modifier
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 22.dp),
        ) {
            Text("FREE GOSPEL RESOURCES", style = CapsLabel, color = LampGlass)
            Spacer(Modifier.height(10.dp))
            Text(
                "The Gospel\nfrom Gravel Hill",
                fontFamily = Literata,
                fontWeight = FontWeight.SemiBold,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                color = Color.White,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "“…the glorious gospel of the blessed God…”  1 Timothy 1:11",
                style = VerseStyle.copy(fontSize = 16.sp, lineHeight = 23.sp),
                color = Mist,
            )
            Spacer(Modifier.height(20.dp))
            Surface(
                onClick = onSearch,
                shape = CircleShape,
                color = Night,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = Fog)
                    Spacer(Modifier.width(12.dp))
                    Text("Search tracts, articles and messages", color = Fog, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionPill(Icons.Filled.Description, "Tracts", catalog.tracts.size.toString()) { onLibrary(0) }
                SectionPill(Icons.AutoMirrored.Filled.Article, "Articles", catalog.articles.size.toString()) { onLibrary(1) }
                SectionPill(Icons.AutoMirrored.Filled.MenuBook, "Books", catalog.books.size.toString()) { onLibrary(2) }
                if (catalog.charts.isNotEmpty()) {
                    SectionPill(Icons.Filled.Map, "Charts", catalog.charts.size.toString()) { onLibrary(LibraryTab.CHARTS) }
                }
                SectionPill(Icons.Filled.Headphones, "Audio", catalog.audioSessions.sumOf { it.tracks.size }.toString()) { onAudio() }
            }
        }
    }
}

@Composable
private fun SectionPill(icon: ImageVector, label: String, count: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(6.dp))
        Text(count, color = LampGlass, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun NoticeStrip(icon: ImageVector, text: String, onClose: () -> Unit, action: String? = null, onAction: () -> Unit = {}) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            )
            if (action != null) TextButton(onClick = onAction) { Text(action) }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
    }
}

@Composable
private fun ContinueChip(catalog: Catalog, ref: ItemRef, navigator: Navigator) {
    val readable = catalog.readable(ref.kind, ref.id)
    val session = if (ref.kind == Kind.AUDIO) catalog.session(ref.id) else null
    Surface(
        onClick = {
            if (readable != null) navigator.open(Routes.reader(ref.kind, ref.id)) else navigator.open(Routes.session(ref.id))
        },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(260.dp),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (readable != null) {
                CoverImage(readable.cover, readable.title, Modifier.width(34.dp), corner = 4.dp, wide = ref.kind == Kind.CHART)
            } else {
                AudioTile(Modifier.size(40.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    if (readable != null) "KEEP READING" else "KEEP LISTENING",
                    style = CapsLabel.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    readable?.title ?: session?.displayTitle ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TractOfTheDay(tract: Tract, onOpen: () -> Unit, onRead: () -> Unit) {
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp),
    ) {
        Column {
            // One thin accent rule, as in the brand guide.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
            Row(Modifier.padding(16.dp)) {
                CoverImage(tract.cover, tract.title, Modifier.width(104.dp), corner = 8.dp)
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    Text("TRACT OF THE DAY", style = CapsLabel, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(tract.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (tract.author.isNotBlank()) {
                        Text(
                            tract.author,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (tract.description.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(tract.description, style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRead, modifier = Modifier.fillMaxWidth()) { Text("Read") }
                    SendPdfButton(
                        title = tract.title,
                        pdfUrl = tract.pdf,
                        pageUrl = tract.url,
                        label = "Send",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfTitle(title: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 26.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) {
            Text(action)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun MessageRow(session: AudioSession, onOpen: () -> Unit, onPlay: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${session.displayTitle}", tint = MaterialTheme.colorScheme.onPrimary)
        }
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(session.displayTitle, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(formatDate(session.date).ifBlank { null }, "${session.tracks.size} recordings").joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WideCard(item: Readable, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(280.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverImage(item.cover, item.title, Modifier.width(56.dp), corner = 6.dp)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (item.author.isNotBlank()) {
                    Text(item.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/** Psalm 119:105 over the evening photo from the website's header. */
@Composable
private fun LampVerse() {
    Box(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 30.dp)
            .fillMaxWidth()
            .aspectRatio(2.1f)
            .clip(RoundedCornerShape(24.dp)),
    ) {
        Image(
            painter = painterResource(R.drawable.hero_sunset),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(LanternNavy.copy(alpha = 0.35f), LanternNavy.copy(alpha = 0.80f)))),
        )
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "“Thy word is a lamp unto my feet, and a light unto my path.”",
                style = VerseStyle.copy(fontSize = 19.sp, lineHeight = 27.sp),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text("PSALM 119:105", style = CapsLabel, color = LampGlass)
        }
    }
}

@Composable
private fun Credit(onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(top = 28.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LanternNavy),
            contentAlignment = Alignment.Center,
        ) {
            Image(painter = painterResource(R.drawable.fgh_lantern), contentDescription = null, modifier = Modifier.height(24.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Built and maintained by From Gravel Hill Enterprises",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
