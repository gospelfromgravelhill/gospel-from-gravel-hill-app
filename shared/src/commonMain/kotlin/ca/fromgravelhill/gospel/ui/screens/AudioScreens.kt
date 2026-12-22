@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import ca.fromgravelhill.gospel.LocalApp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.data.AudioGroup
import ca.fromgravelhill.gospel.data.AudioSession
import ca.fromgravelhill.gospel.data.Catalog
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.Kind
import ca.fromgravelhill.gospel.data.PlayQueueItem
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.AudioTile
import ca.fromgravelhill.gospel.ui.components.FavouriteButton
import ca.fromgravelhill.gospel.ui.components.SaveButton
import ca.fromgravelhill.gospel.ui.components.formatDate
import ca.fromgravelhill.gospel.ui.components.formatTime
import ca.fromgravelhill.gospel.ui.components.openWeb
import ca.fromgravelhill.gospel.ui.components.shareLink
import coil3.compose.AsyncImage

// ---------------------------------------------------------------------------
// Audio: speakers and conferences
// ---------------------------------------------------------------------------

@Composable
fun AudioScreen(navigator: Navigator) {
    val catalog = rememberCatalog()
    var conferences by rememberSaveable { mutableStateOf(false) }
    val speakers = remember(catalog) { catalog.audioGroups.filter { !it.isConference }.sortedBy { it.shortTitle.lowercase() } }
    val years = remember(catalog) { catalog.audioGroups.filter { it.isConference }.sortedByDescending { it.shortTitle } }
    val shown = if (conferences) years else speakers

    ScreenScaffold(
        title = "Audio",
        actions = {
            IconButton(onClick = { navigator.open(Routes.SEARCH) }) { Icon(Icons.Filled.Search, contentDescription = "Search") }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        "Gospel and ministry messages, listed by speaker and by conference year.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !conferences,
                            onClick = { conferences = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) { Text("Speakers") }
                        SegmentedButton(
                            selected = conferences,
                            onClick = { conferences = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) { Text("Conferences") }
                    }
                }
            }
            items(shown, key = { it.id }) { group ->
                GroupRow(catalog, group) { navigator.open(Routes.group(group.id)) }
            }
        }
    }
}

@Composable
private fun GroupRow(catalog: Catalog, group: AudioGroup, onClick: () -> Unit) {
    val sessions = group.sessions.mapNotNull { catalog.session(it) }
    val recordings = sessions.sumOf { it.tracks.size }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            AudioTile(
                Modifier.size(48.dp),
                label = if (group.isConference) group.shortTitle.takeLast(2).let { "’$it" } else initials(group.shortTitle),
            )
        },
        headlineContent = { Text(if (group.isConference) "${group.shortTitle} conferences" else group.shortTitle) },
        supportingContent = {
            Text(
                buildString {
                    append(if (sessions.size == 1) "1 series" else "${sessions.size} series")
                    if (recordings > 0) append(" · $recordings recordings")
                },
            )
        },
    )
}

private fun initials(name: String): String =
    name.split(" ", "-").filter { it.isNotBlank() && it[0].isLetter() }.let { parts ->
        when {
            parts.isEmpty() -> "♪"
            parts.size == 1 -> parts[0].take(2)
            else -> "${parts.first()[0]}${parts.last()[0]}"
        }
    }.uppercase()

@Composable
fun AudioGroupScreen(navigator: Navigator, id: String) {
    val catalog = rememberCatalog()
    val app = LocalApp.current
    val group = catalog.group(id) ?: return NotFound(navigator)
    val sessions = group.sessions.mapNotNull { catalog.session(it) }
    ScreenScaffold(
        title = if (group.isConference) "${group.shortTitle} conferences" else group.shortTitle,
        onBack = navigator::back,
        actions = {
            IconButton(onClick = { shareLink(app, group.title, group.url) }) {
                Icon(Icons.Filled.Share, contentDescription = "Share")
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(sessions, key = { it.id }) { session ->
                SessionRow(session) {
                    if (session.external != null && session.tracks.isEmpty()) openWeb(app, session.external)
                    else navigator.open(Routes.session(session.id))
                }
                HorizontalDivider(Modifier.padding(start = 16.dp))
            }
        }
    }
}

@Composable
fun SessionRow(session: AudioSession, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(session.displayTitle, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                listOfNotNull(
                    formatDate(session.date).ifBlank { null },
                    if (session.tracks.isNotEmpty()) "${session.tracks.size} recordings" else "On another website",
                ).joinToString(" · "),
            )
        },
        trailingContent = {
            if (session.external != null && session.tracks.isEmpty()) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
            }
        },
    )
}

private fun AudioSession.queue(): List<PlayQueueItem> =
    tracks.map { PlayQueueItem(title = it.title, url = it.url, album = displayTitle, ref = ItemRef(Kind.AUDIO, id).key()) }

@Composable
fun AudioSessionScreen(navigator: Navigator, id: String) {
    val catalog = rememberCatalog()
    val app = LocalApp.current
    val session = catalog.session(id) ?: return NotFound(navigator)
    val player by app.player.state.collectAsStateWithLifecycle()
    val positions by app.prefs.audioPositions.collectAsStateWithLifecycle(initialValue = emptyMap())
    val ref = ItemRef(Kind.AUDIO, id)
    var introOpen by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold(
        title = session.displayTitle,
        onBack = navigator::back,
        actions = {
            FavouriteButton(ref)
            IconButton(onClick = { shareLink(app, session.displayTitle, session.url) }) {
                Icon(Icons.Filled.Share, contentDescription = "Share")
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text(session.displayTitle, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    val groups = catalog.groupsBySession[session.id].orEmpty()
                    Text(
                        listOfNotNull(formatDate(session.date).ifBlank { null }, "${session.tracks.size} recordings").joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (groups.isNotEmpty()) {
                        Row(
                            Modifier
                                .padding(top = 8.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            groups.take(4).forEach { g ->
                                AssistChip(
                                    onClick = { navigator.open(Routes.group(g.id)) },
                                    label = { Text(if (g.isConference) "${g.shortTitle} conferences" else g.shortTitle, maxLines = 1) },
                                )
                            }
                        }
                    }
                    if (!session.intro.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            session.intro,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (introOpen) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { introOpen = !introOpen },
                        )
                    }
                    if (session.external != null && session.tracks.isEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text("These recordings are on another website.", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { openWeb(app, session.external) }) { Text("Open the recordings") }
                    }
                    if (session.tracks.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { app.player.play(session.queue(), 0) }) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play all")
                            }
                            SaveButton(ref, session.tracks.map { it.url })
                        }
                    }
                }
            }
            if (session.images.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        session.images.forEach { img ->
                            AsyncImage(
                                model = img,
                                contentDescription = "Conference schedule",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { openWeb(app, img) },
                            )
                        }
                    }
                }
            }
            var lastSection: String? = null
            session.tracks.forEachIndexed { index, track ->
                if (track.section != null && track.section != lastSection) {
                    lastSection = track.section
                    val heading = track.section ?: ""
                    item(key = "s$index") {
                        Text(
                            heading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                }
                item(key = "t$index") {
                    val playing = player.url == track.url
                    val saved = positions[track.url] ?: 0L
                    ListItem(
                        modifier = Modifier.clickable {
                            if (playing) navigator.open(Routes.PLAYER) else app.player.play(session.queue(), index)
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = if (playing) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        ),
                        leadingContent = {
                            Icon(
                                if (playing && player.isPlaying) Icons.Filled.Equalizer else Icons.Filled.PlayCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                        },
                        headlineContent = { Text(track.title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            if (saved > 5_000) Text("Resume at ${formatTime(saved)}")
                        },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Now playing
// ---------------------------------------------------------------------------

@Composable
fun PlayerScreen(navigator: Navigator) {
    val app = LocalApp.current
    val state by app.player.state.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }

    ScreenScaffold(title = "Now playing", onBack = navigator::back) { padding ->
        if (!state.hasMedia) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nothing is playing. Choose a message from Audio.", textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp))
            }
            return@ScreenScaffold
        }
        val queue = app.player.queueItems()
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    AudioTile(
                        Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth(0.6f)
                            .aspectRatio(1f),
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(state.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    if (state.album.isNotBlank()) {
                        Text(
                            state.album,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clickable {
                                ItemRef.parse(state.ref)?.let { r ->
                                    if (r.kind == Kind.AUDIO) navigator.open(Routes.session(r.id)) else navigator.open(Routes.item(r.kind, r.id))
                                }
                            },
                        )
                    }
                    state.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(16.dp))
                    val duration = state.durationMs.coerceAtLeast(1)
                    Slider(
                        value = if (dragging) dragValue else (state.positionMs.toFloat() / duration).coerceIn(0f, 1f),
                        onValueChange = { dragging = true; dragValue = it },
                        onValueChangeFinished = {
                            app.player.seekTo((dragValue * duration).toLong())
                            dragging = false
                        },
                        enabled = state.durationMs > 0,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(if (dragging) (dragValue * duration).toLong() else state.positionMs), style = MaterialTheme.typography.labelMedium)
                        Text(formatTime(state.durationMs), style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { app.player.previous() }) { Icon(Icons.Filled.SkipPrevious, "Previous") }
                        IconButton(onClick = { app.player.back10() }) { Icon(Icons.Filled.Replay10, "Back 10 seconds") }
                        FilledIconButton(
                            onClick = { app.player.toggle() },
                            modifier = Modifier.size(72.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(),
                        ) {
                            Icon(
                                if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        IconButton(onClick = { app.player.forward30() }) { Icon(Icons.Filled.Forward30, "Forward 30 seconds") }
                        IconButton(onClick = { app.player.next() }, enabled = state.index < state.count - 1) {
                            Icon(Icons.Filled.SkipNext, "Next")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box {
                            OutlinedButton(onClick = { speedMenu = true }) {
                                Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(speedLabel(state.speed))
                            }
                            DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                                listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { s ->
                                    DropdownMenuItem(text = { Text(speedLabel(s)) }, onClick = { app.player.setSpeed(s); speedMenu = false })
                                }
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { sleepMenu = true }) {
                                Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.sleepAtMs > 0) "Sleep on" else "Sleep timer")
                            }
                            DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                                listOf(15, 30, 45, 60).forEach { m ->
                                    DropdownMenuItem(text = { Text("Stop in $m minutes") }, onClick = { app.player.sleepIn(m); sleepMenu = false })
                                }
                                if (state.sleepAtMs > 0) {
                                    DropdownMenuItem(text = { Text("Turn off the timer") }, onClick = { app.player.cancelSleep(); sleepMenu = false })
                                }
                            }
                        }
                    }
                }
            }
            if (queue.size > 1) {
                item {
                    Text(
                        "In this list",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 20.dp, top = 28.dp, bottom = 4.dp),
                    )
                }
                items(queue.size) { i ->
                    val current = i == state.index
                    ListItem(
                        modifier = Modifier.clickable { app.player.jumpTo(i) },
                        colors = ListItemDefaults.colors(
                            containerColor = if (current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        ),
                        leadingContent = {
                            Text("${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(28.dp))
                        },
                        headlineContent = { Text(queue[i].title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            item {
                TextButton(
                    onClick = { app.player.stop(); navigator.back() },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                ) { Text("Stop and close the player") }
            }
        }
    }
}

private fun speedLabel(speed: Float): String = when (speed) {
    1f -> "Normal speed"
    else -> "${twoDecimals(speed).trimEnd('0').trimEnd('.')}×"
}

private fun twoDecimals(value: Float): String {
    val hundredths = kotlin.math.round(value * 100).toInt()
    return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
}
