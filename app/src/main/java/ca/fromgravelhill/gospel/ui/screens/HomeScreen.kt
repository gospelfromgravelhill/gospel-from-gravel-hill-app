@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.R
import ca.fromgravelhill.gospel.SystemBars
import ca.fromgravelhill.gospel.data.Catalog
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.Kind
import ca.fromgravelhill.gospel.data.NewContentAlerts
import ca.fromgravelhill.gospel.data.Settings
import ca.fromgravelhill.gospel.gospelApp
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.AudioTile
import ca.fromgravelhill.gospel.ui.components.CoverImage
import ca.fromgravelhill.gospel.ui.components.SectionTitle
import ca.fromgravelhill.gospel.ui.components.rememberAlertSwitch
import ca.fromgravelhill.gospel.ui.components.formatDate
import ca.fromgravelhill.gospel.ui.theme.VerseStyle
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(navigator: Navigator) {
    val app = LocalContext.current.gospelApp
    val catalog = rememberCatalog()
    val refreshing by app.catalog.refreshing.collectAsStateWithLifecycle()
    val settings by app.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings(welcomeDismissed = true))
    val lastRead by app.prefs.lastRead.collectAsStateWithLifecycle(initialValue = null)
    val lastListened by app.prefs.lastListened.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val alertsAsked by NewContentAlerts.asked.collectAsStateWithLifecycle()
    val switchAlerts = rememberAlertSwitch()
    val listState = rememberLazyListState()
    val heroShowing by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 400 } }
    DisposableEffect(heroShowing) {
        SystemBars.lightIcons.value = heroShowing
        onDispose { SystemBars.lightIcons.value = false }
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { scope.launch { app.catalog.refresh(force = true) } },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Hero(catalog, onSearch = { navigator.open(Routes.SEARCH) }) }

            if (!settings.welcomeDismissed) {
                item {
                    WelcomeCard(onClose = { scope.launch { app.prefs.dismissWelcome() } })
                }
            }
            if (settings.welcomeDismissed && !alertsAsked) {
                item {
                    AlertsCard(
                        onYes = { switchAlerts(true) },
                        onNo = { NewContentAlerts.dismissQuestion(context) },
                    )
                }
            }

            val continueItems = listOfNotNull(
                lastRead?.let { ItemRef.parse(it) },
                lastListened?.let { ItemRef.parse(it) },
            )
            if (continueItems.isNotEmpty()) {
                item { SectionTitle("Pick up where you left off") }
                item {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        continueItems.forEach { ref -> ContinueCard(catalog, ref, navigator) }
                    }
                }
            }

            item { SectionTitle("Browse") }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BrowseTile("Tracts", "${catalog.tracts.size} in ${catalog.tracts.map { it.language }.distinct().size} languages",
                            Icons.Filled.Description, Modifier.weight(1f)) { LibraryTab.selected.value = 0; navigator.tab(Routes.LIBRARY) }
                        BrowseTile("Articles", "${catalog.articles.size} articles", Icons.AutoMirrored.Filled.Article, Modifier.weight(1f)) {
                            LibraryTab.selected.value = 1; navigator.tab(Routes.LIBRARY)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BrowseTile("Books", "${catalog.books.size} books", Icons.AutoMirrored.Filled.MenuBook, Modifier.weight(1f)) {
                            LibraryTab.selected.value = 2; navigator.tab(Routes.LIBRARY)
                        }
                        BrowseTile("Audio", "${catalog.audioSessions.sumOf { it.tracks.size }} messages", Icons.Filled.Headphones, Modifier.weight(1f)) {
                            navigator.tab(Routes.AUDIO)
                        }
                    }
                }
            }

            if (catalog.recent.isNotEmpty()) {
                item { SectionTitle("Recently added") }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(catalog.recent.take(20), key = { it.kind + it.id }) { ref ->
                            RecentCard(catalog, ItemRef(ref.kind, ref.id), navigator)
                        }
                    }
                }
            }

            item {
                Text(
                    "The Gospel from Gravel Hill\nBuilt and maintained by From Gravel Hill Enterprises",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 32.dp, start = 24.dp, end = 24.dp)
                        .clickable { navigator.open(Routes.MORE) },
                )
            }
        }
        if (!heroShowing) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
            )
        }
    }
}

@Composable
private fun Hero(catalog: Catalog, onSearch: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(280.dp),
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
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.65f),
                    ),
                ),
        )
        Row(
            Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onSearch) {
                Icon(Icons.Filled.Search, contentDescription = "Search", tint = Color.White)
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp),
        ) {
            Text(
                catalog.site.title,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "“…the glorious gospel of the blessed God…”\n1 Timothy 1:11",
                style = VerseStyle,
                color = Color.White.copy(alpha = 0.92f),
            )
        }
    }
}

@Composable
private fun WelcomeCard(onClose: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 16.dp, end = 4.dp)) {
            Column(Modifier.weight(1f).padding(top = 4.dp)) {
                Text("Welcome", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Read gospel tracts, articles and books, and listen to gospel and ministry messages. " +
                        "Tap Save on anything to keep it on your phone for times without internet.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
    }
}

@Composable
private fun AlertsCard(onYes: () -> Unit, onNo: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Hear about new content?", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Get a notice when new tracts, articles, books or messages are added. You can change this in Settings.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onNo) { Text("No thanks") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onYes) { Text("Turn on") }
            }
        }
    }
}

@Composable
private fun BrowseTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ContinueCard(catalog: Catalog, ref: ItemRef, navigator: Navigator) {
    val readable = catalog.readable(ref.kind, ref.id)
    val session = if (ref.kind == Kind.AUDIO) catalog.session(ref.id) else null
    if (readable == null && session == null) return
    Card(
        onClick = {
            if (readable != null) navigator.open(Routes.reader(ref.kind, ref.id))
            else navigator.open(Routes.session(ref.id))
        },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (readable != null) {
                CoverImage(readable.cover, readable.title, Modifier.width(44.dp), corner = 6.dp)
            } else {
                AudioTile(Modifier.size(52.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    if (readable != null) "Keep reading" else "Keep listening",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    readable?.title ?: session?.displayTitle ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun RecentCard(catalog: Catalog, ref: ItemRef, navigator: Navigator) {
    val readable = catalog.readable(ref.kind, ref.id)
    val session = if (ref.kind == Kind.AUDIO) catalog.session(ref.id) else null
    if (readable == null && session == null) return
    val label = when (ref.kind) {
        Kind.TRACT -> "Tract"
        Kind.ARTICLE -> "Article"
        Kind.BOOK -> "Book"
        else -> "Audio"
    }
    Column(
        Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                if (readable != null) navigator.open(Routes.item(ref.kind, ref.id))
                else navigator.open(Routes.session(ref.id))
            },
    ) {
        if (readable != null) {
            CoverImage(readable.cover, readable.title, Modifier.fillMaxWidth())
        } else {
            AudioTile(Modifier.fillMaxWidth().aspectRatio(300f / 465f))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "$label · ${formatDate(readable?.date ?: session?.date ?: "")}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        Text(
            readable?.title ?: session?.displayTitle ?: "",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
