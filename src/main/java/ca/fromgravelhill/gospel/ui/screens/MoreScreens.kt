@file:OptIn(ExperimentalMaterial3Api::class)

package ca.fromgravelhill.gospel.ui.screens

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ca.fromgravelhill.gospel.BuildConfig
import ca.fromgravelhill.gospel.R
import ca.fromgravelhill.gospel.data.NewContentAlerts
import ca.fromgravelhill.gospel.data.Offline
import ca.fromgravelhill.gospel.data.Settings
import ca.fromgravelhill.gospel.data.ThemeMode
import ca.fromgravelhill.gospel.gospelApp
import ca.fromgravelhill.gospel.ui.Navigator
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.formatBytes
import ca.fromgravelhill.gospel.ui.components.formatDate
import ca.fromgravelhill.gospel.ui.components.openWeb
import ca.fromgravelhill.gospel.ui.components.rememberAlertSwitch
import ca.fromgravelhill.gospel.ui.components.richText
import ca.fromgravelhill.gospel.ui.components.sendEmail
import ca.fromgravelhill.gospel.ui.components.shareLink
import ca.fromgravelhill.gospel.ui.theme.VerseStyle
import coil3.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val COMPANY_NAME = "From Gravel Hill Enterprises"
const val COMPANY_URL = "https://fromgravelhill.ca/"

@Composable
fun MoreScreen(navigator: Navigator) {
    val context = LocalContext.current
    val catalog = rememberCatalog()
    val site = catalog.site

    ScreenScaffold(title = "More") { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                MoreRow(Icons.Filled.Info, "About this site", "How The Gospel from Gravel Hill began") {
                    navigator.open(Routes.page("about"))
                }
                MoreRow(Icons.Filled.Email, "Contact", "Questions, tract requests or a word of encouragement") {
                    sendEmail(context, site.email, "Message from The Gospel from Gravel Hill app")
                }
                MoreRow(Icons.Filled.Language, "Visit the website", site.url.removePrefix("https://")) {
                    openWeb(context, site.url)
                }
                MoreRow(Icons.Filled.Share, "Share this app", "Send the app to a friend") {
                    val link = when {
                        BuildConfig.FOR_PLAY -> "https://play.google.com/store/apps/details?id=" + BuildConfig.APPLICATION_ID
                        BuildConfig.REPO_URL.isNotBlank() -> BuildConfig.REPO_URL + "/releases/latest"
                        else -> site.url
                    }
                    shareLink(context, "The Gospel from Gravel Hill app", link)
                }
                // Not in the Google Play version, which is only updated by Google Play.
                if (!BuildConfig.FOR_PLAY && BuildConfig.REPO_URL.isNotBlank()) {
                    MoreRow(Icons.Filled.SystemUpdate, "Get the latest version", "Download page for the app") {
                        openWeb(context, BuildConfig.REPO_URL + "/releases/latest")
                    }
                }
                MoreRow(Icons.Filled.Policy, "Privacy", "What this app does and does not collect") {
                    navigator.open(Routes.page("app-privacy"))
                }
                MoreRow(Icons.Filled.Settings, "Settings", "Theme, storage and new content") {
                    navigator.open(Routes.SETTINGS)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }
            item { CreditCard() }
        }
    }
}

@Composable
private fun MoreRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
    )
}

/** The From Gravel Hill Enterprises credit, shown in More and Settings. */
@Composable
fun CreditCard() {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(Modifier.size(64.dp))
            Spacer(Modifier.height(12.dp))
            Text("The Gospel from Gravel Hill", style = MaterialTheme.typography.titleMedium)
            Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Text(
                "Built and maintained by",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(COMPANY_NAME, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { openWeb(context, COMPANY_URL) }) {
                Text("fromgravelhill.ca")
                Spacer(Modifier.size(6.dp))
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "“To God only wise, be glory through Jesus Christ for ever. Amen.”\nRomans 16:27",
                style = VerseStyle,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The launcher icon drawn from its two layers (adaptive icons can't be drawn directly). */
@Composable
fun AppIcon(modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = Modifier.requiredSize(96.dp),
        )
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(96.dp),
        )
    }
}

@Composable
fun SettingsScreen(navigator: Navigator) {
    val context = LocalContext.current
    val app = context.gospelApp
    val scope = rememberCoroutineScope()
    val settings by app.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val catalog = rememberCatalog()
    val refreshing by app.catalog.refreshing.collectAsStateWithLifecycle()
    val changes by Offline.changes.collectAsStateWithLifecycle()
    var offlineBytes by remember { mutableLongStateOf(0L) }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var confirmClear by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val alertsOn by NewContentAlerts.enabled.collectAsStateWithLifecycle()
    val switchAlerts = rememberAlertSwitch()

    LaunchedEffect(changes, message) {
        withContext(Dispatchers.IO) {
            offlineBytes = Offline.offlineBytes(context)
            cacheBytes = Offline.cacheBytes(context)
        }
    }

    ScreenScaffold(title = "Settings", onBack = navigator::back) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { SettingsHeading("Appearance") }
            items(listOf(ThemeMode.SYSTEM to "Match my phone", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")) { (mode, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = settings.theme == mode,
                            onClick = { scope.launch { app.prefs.setTheme(mode) } },
                            role = Role.RadioButton,
                        )
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.theme == mode, onClick = null)
                    Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    ListItem(
                        headlineContent = { Text("Use my wallpaper colours") },
                        supportingContent = { Text("Off keeps the colours of the website") },
                        trailingContent = {
                            Switch(
                                checked = settings.dynamicColor,
                                onCheckedChange = { on -> scope.launch { app.prefs.setDynamicColor(on) } },
                            )
                        },
                    )
                }
            }

            item { SettingsHeading("Content") }
            item {
                ListItem(
                    headlineContent = { Text("New content alerts") },
                    supportingContent = { Text("A notice when new tracts, articles, books, charts or messages are added. Checks twice a day.") },
                    trailingContent = {
                        Switch(checked = alertsOn, onCheckedChange = { on -> switchAlerts(on) })
                    },
                )
            }
            item {
                val last = app.catalog.lastChecked()
                ListItem(
                    headlineContent = { Text("Check for new content") },
                    supportingContent = {
                        Text(
                            buildString {
                                append("Content list from ${formatDate(catalog.generated.take(10))}")
                                if (last > 0) append(". Last checked ${android.text.format.DateUtils.getRelativeTimeSpanString(last)}.")
                                append(" The app also checks by itself every few hours.")
                            },
                        )
                    },
                    trailingContent = {
                        OutlinedButton(
                            enabled = !refreshing,
                            onClick = {
                                scope.launch {
                                    val updated = app.catalog.refresh(force = true)
                                    message = if (updated) "New content was added." else "You have the latest content."
                                }
                            },
                        ) { Text(if (refreshing) "Checking…" else "Check") }
                    },
                )
            }

            item { SettingsHeading("Storage") }
            item {
                ListItem(
                    headlineContent = { Text("Saved for offline") },
                    supportingContent = { Text(formatBytes(offlineBytes)) },
                    trailingContent = {
                        TextButton(enabled = offlineBytes > 0, onClick = { confirmClear = true }) { Text("Remove all") }
                    },
                )
                ListItem(
                    headlineContent = { Text("Recently opened files and pictures") },
                    supportingContent = { Text("${formatBytes(cacheBytes)} of PDFs, plus cover pictures") },
                    trailingContent = {
                        TextButton(onClick = {
                            Offline.clearReadingCache(context)
                            context.imageLoader.memoryCache?.clear()
                            context.imageLoader.diskCache?.clear()
                            message = "Cleared."
                        }) { Text("Clear") }
                    },
                )
            }

            message?.let { msg ->
                item {
                    Text(
                        msg,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            item { CreditCard() }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Remove everything saved for offline?") },
            text = { Text("Saved PDFs and recordings will be removed from this phone. You can save them again later.") },
            confirmButton = {
                TextButton(onClick = {
                    Offline.removeAll(context)
                    scope.launch { app.prefs.clearOffline() }
                    confirmClear = false
                    message = "Saved files removed."
                }) { Text("Remove all") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

/** About (from the website) and the app's own privacy note. */
@Composable
fun PageScreen(navigator: Navigator, id: String) {
    val catalog = rememberCatalog()
    val context = LocalContext.current
    if (id == "app-privacy") {
        AppPrivacy(navigator, catalog.page("privacy")?.url ?: (catalog.site.url + "/privacy/"))
        return
    }
    val page = catalog.page(id) ?: return NotFound(navigator)
    ScreenScaffold(title = page.title, onBack = navigator::back) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        ) {
            items(page.blocks.size) { i ->
                val block = page.blocks[i]
                when (block.type) {
                    "heading" -> Text(
                        richText(block.text),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                    "rule" -> HorizontalDivider(Modifier.padding(vertical = 16.dp))
                    "quote" -> Text(
                        richText(block.text),
                        style = VerseStyle,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                    )
                    "item" -> Row(Modifier.padding(vertical = 4.dp)) {
                        Text("•  ", style = MaterialTheme.typography.bodyLarge)
                        Text(richText(block.text), style = MaterialTheme.typography.bodyLarge)
                    }
                    else -> Text(
                        richText(block.text),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }
            item {
                TextButton(onClick = { openWeb(context, page.url) }, modifier = Modifier.padding(top = 16.dp)) {
                    Text("Read this page on the website")
                }
            }
        }
    }
}

@Composable
private fun AppPrivacy(navigator: Navigator, sitePrivacyUrl: String) {
    val context = LocalContext.current
    val paragraphs = listOf(
        "This app does not ask you to sign in and does not collect your name, contacts or location.",
        "It has no advertising and no analytics. Your favourites, saved files, reading place and settings stay on your phone.",
        "To show content, the app downloads the content list from GitHub, pictures from gospel.fromgravelhill.ca, and PDFs and recordings from the Internet Archive (archive.org). Like any website, those services receive your device's internet address when a file is downloaded.",
        "If you turn on new content alerts, the app downloads the content list about twice a day to see what is new. The notice is made on your phone.",
        "Links to the website, email and other sites open in your browser or email app, where their own privacy policies apply.",
    )
    ScreenScaffold(title = "Privacy", onBack = navigator::back) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        ) {
            items(paragraphs) { p ->
                Text(p, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 8.dp))
            }
            item {
                TextButton(onClick = { openWeb(context, sitePrivacyUrl.replace("/privacy/", "/app-privacy/")) }) { Text("The full app privacy policy") }
                TextButton(onClick = { openWeb(context, sitePrivacyUrl) }) { Text("The website's privacy page") }
            }
        }
    }
}
