package ca.fromgravelhill.gospel.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val welcomeDismissed: Boolean = false,
)

/** Settings, favourites, saved items and where the reader/listener left off. */
class Prefs(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val welcome = booleanPreferencesKey("welcome_dismissed")
        val favourites = stringSetPreferencesKey("favourites")
        val offline = stringSetPreferencesKey("offline_items")
        val positions = stringPreferencesKey("audio_positions")
        val pages = stringPreferencesKey("reading_pages")
        val lastRead = stringPreferencesKey("last_read")
        val lastListened = stringPreferencesKey("last_listened")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            theme = runCatching { ThemeMode.valueOf(p[Keys.theme] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = p[Keys.dynamic] ?: false,
            welcomeDismissed = p[Keys.welcome] ?: false,
        )
    }

    val favourites: Flow<Set<String>> = context.dataStore.data.map { it[Keys.favourites] ?: emptySet() }
    val offlineItems: Flow<Set<String>> = context.dataStore.data.map { it[Keys.offline] ?: emptySet() }
    val lastRead: Flow<String?> = context.dataStore.data.map { it[Keys.lastRead] }
    val lastListened: Flow<String?> = context.dataStore.data.map { it[Keys.lastListened] }
    val audioPositions: Flow<Map<String, Long>> = context.dataStore.data.map { decodeMap(it[Keys.positions]) }

    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }
    suspend fun setDynamicColor(on: Boolean) = context.dataStore.edit { it[Keys.dynamic] = on }
    suspend fun dismissWelcome() = context.dataStore.edit { it[Keys.welcome] = true }

    suspend fun toggleFavourite(ref: ItemRef) = context.dataStore.edit {
        val set: MutableSet<String> = (it[Keys.favourites] ?: emptySet<String>()).toMutableSet()
        if (!set.add(ref.key())) set.remove(ref.key())
        it[Keys.favourites] = set
    }

    suspend fun setOffline(ref: ItemRef, saved: Boolean) = context.dataStore.edit {
        val set: MutableSet<String> = (it[Keys.offline] ?: emptySet<String>()).toMutableSet()
        if (saved) set.add(ref.key()) else set.remove(ref.key())
        it[Keys.offline] = set
    }

    suspend fun clearOffline() = context.dataStore.edit { it.remove(Keys.offline) }

    suspend fun setLastRead(ref: ItemRef) = context.dataStore.edit { it[Keys.lastRead] = ref.key() }
    suspend fun setLastListened(ref: ItemRef) = context.dataStore.edit { it[Keys.lastListened] = ref.key() }

    suspend fun saveAudioPosition(url: String, positionMs: Long, durationMs: Long) = context.dataStore.edit {
        val map = decodeMap(it[Keys.positions]).toMutableMap()
        // Forget the spot when the recording was nearly finished.
        if (durationMs > 0 && positionMs > durationMs - 15_000) map.remove(url) else map[url] = positionMs
        it[Keys.positions] = encodeMap(map)
    }

    suspend fun audioPosition(url: String): Long =
        decodeMap(context.dataStore.data.first()[Keys.positions])[url] ?: 0L

    suspend fun savePage(pdfUrl: String, page: Int) = context.dataStore.edit {
        val map = decodeMap(it[Keys.pages]).toMutableMap()
        map[pdfUrl] = page.toLong()
        it[Keys.pages] = encodeMap(map)
    }

    suspend fun page(pdfUrl: String): Int =
        (decodeMap(context.dataStore.data.first()[Keys.pages])[pdfUrl] ?: 0L).toInt()

    private fun decodeMap(text: String?): Map<String, Long> =
        if (text.isNullOrBlank()) emptyMap()
        else runCatching { json.decodeFromString<Map<String, Long>>(text) }.getOrDefault(emptyMap())

    private fun encodeMap(map: Map<String, Long>): String {
        // Keep the newest 400 entries so the setting never grows without limit.
        val trimmed = if (map.size > 400) map.entries.toList().takeLast(400).associate { it.key to it.value } else map
        return json.encodeToString(trimmed)
    }
}
