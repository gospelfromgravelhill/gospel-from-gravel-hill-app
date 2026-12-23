package ca.fromgravelhill.gospel.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ca.fromgravelhill.gospel.audio.PlayerState
import ca.fromgravelhill.gospel.gospelApp
import ca.fromgravelhill.gospel.ui.components.AudioTile
import ca.fromgravelhill.gospel.ui.screens.AudioGroupScreen
import ca.fromgravelhill.gospel.ui.screens.AudioScreen
import ca.fromgravelhill.gospel.ui.screens.AudioSessionScreen
import ca.fromgravelhill.gospel.ui.screens.HomeScreen
import ca.fromgravelhill.gospel.ui.screens.ItemScreen
import ca.fromgravelhill.gospel.ui.screens.LibraryScreen
import ca.fromgravelhill.gospel.ui.screens.MoreScreen
import ca.fromgravelhill.gospel.ui.screens.PageScreen
import ca.fromgravelhill.gospel.ui.screens.PlayerScreen
import ca.fromgravelhill.gospel.ui.screens.ReaderScreen
import ca.fromgravelhill.gospel.ui.screens.SavedScreen
import ca.fromgravelhill.gospel.ui.screens.SearchScreen
import ca.fromgravelhill.gospel.ui.screens.SettingsScreen
import kotlinx.coroutines.flow.MutableStateFlow

/** Places in the app. Ids contain slashes, so they are encoded in the route. */
object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val AUDIO = "audio"
    const val SAVED = "saved"
    const val MORE = "more"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYER = "player"

    fun item(kind: String, id: String) = "item/$kind/${Uri.encode(id)}"
    fun reader(kind: String, id: String, file: Int = 0) = "reader/$kind/${Uri.encode(id)}?file=$file"
    fun group(id: String) = "group/${Uri.encode(id)}"
    fun session(id: String) = "session/${Uri.encode(id)}"
    fun page(id: String) = "page/$id"
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    TopLevel(Routes.LIBRARY, "Library", Icons.AutoMirrored.Outlined.LibraryBooks, Icons.AutoMirrored.Filled.LibraryBooks),
    TopLevel(Routes.AUDIO, "Audio", Icons.Outlined.Headphones, Icons.Filled.Headphones),
    TopLevel(Routes.SAVED, "Saved", Icons.Outlined.Bookmarks, Icons.Filled.Bookmarks),
    TopLevel(Routes.MORE, "More", Icons.Filled.Menu, Icons.Filled.Menu),
)

/** Lets every screen move around the app the same way. */
class Navigator(private val nav: NavHostController) {
    fun open(route: String) = nav.navigate(route) { launchSingleTop = true }
    fun back() {
        if (!nav.popBackStack()) nav.navigate(Routes.HOME)
    }
    fun tab(route: String) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    /** Opens a section at its first screen instead of where the person left it. */
    fun freshTab(route: String) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id)
        launchSingleTop = true
    }
}

@Composable
fun AppRoot(openPlayerRequest: MutableStateFlow<Boolean>) {
    val nav = rememberNavController()
    val navigator = Navigator(nav)
    val app = LocalContext.current.gospelApp
    val player by app.player.state.collectAsStateWithLifecycle()
    val openPlayer by openPlayerRequest.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Routes.HOME
    val baseRoute = route.substringBefore('?').substringBefore('/')

    LaunchedEffect(openPlayer) {
        if (openPlayer) {
            openPlayerRequest.value = false
            navigator.open(Routes.PLAYER)
        }
    }

    val showBottomBar = topLevel.any { it.route == baseRoute }
    val showMini = player.hasMedia && baseRoute != Routes.PLAYER && baseRoute != "reader"

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            Column {
                AnimatedVisibility(visible = showMini) {
                    MiniPlayer(
                        state = player,
                        onOpen = { navigator.open(Routes.PLAYER) },
                        onToggle = { app.player.toggle() },
                        onClose = { app.player.stop() },
                    )
                }
                if (showMini && !showBottomBar) {
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
                if (showBottomBar) {
                    NavigationBar {
                        topLevel.forEach { item ->
                            val selected = baseRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigator.tab(item.route) },
                                icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                                label = { Text(item.label) },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.HOME) { HomeScreen(navigator) }
            composable(Routes.LIBRARY) { LibraryScreen(navigator) }
            composable(Routes.AUDIO) { AudioScreen(navigator) }
            composable(Routes.SAVED) { SavedScreen(navigator) }
            composable(Routes.MORE) { MoreScreen(navigator) }
            composable(Routes.SEARCH) { SearchScreen(navigator) }
            composable(Routes.SETTINGS) { SettingsScreen(navigator) }
            composable(Routes.PLAYER) { PlayerScreen(navigator) }
            composable("page/{id}") { e -> PageScreen(navigator, e.arguments?.getString("id") ?: "") }
            composable("item/{kind}/{id}") { e ->
                ItemScreen(navigator, e.arguments?.getString("kind") ?: "", e.arguments?.getString("id") ?: "")
            }
            composable(
                "reader/{kind}/{id}?file={file}",
                arguments = listOf(navArgument("file") { type = NavType.IntType; defaultValue = 0 }),
            ) { e ->
                ReaderScreen(
                    navigator,
                    kind = e.arguments?.getString("kind") ?: "",
                    id = e.arguments?.getString("id") ?: "",
                    fileIndex = e.arguments?.getInt("file") ?: 0,
                )
            }
            composable("group/{id}") { e -> AudioGroupScreen(navigator, e.arguments?.getString("id") ?: "") }
            composable("session/{id}") { e -> AudioSessionScreen(navigator, e.arguments?.getString("id") ?: "") }
        }
    }
}

@Composable
private fun MiniPlayer(state: PlayerState, onOpen: () -> Unit, onToggle: () -> Unit, onClose: () -> Unit) {
    Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            val progress = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AudioTile(Modifier.size(40.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(state.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (state.album.isNotBlank()) {
                        Text(
                            state.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (state.isBuffering) {
                    CircularProgressIndicator(Modifier.size(24.dp).padding(2.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                } else {
                    IconButton(onClick = onToggle) {
                        Icon(
                            if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                        )
                    }
                }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Stop and close player") }
            }
            HorizontalDivider()
        }
    }
}
