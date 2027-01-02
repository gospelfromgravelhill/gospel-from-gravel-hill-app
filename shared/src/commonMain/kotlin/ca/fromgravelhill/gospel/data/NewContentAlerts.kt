package ca.fromgravelhill.gospel.data

import ca.fromgravelhill.gospel.AppServices
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional notices when new tracts, articles, books, charts or messages are added to the website.
 * Off until the person turns it on. Android checks twice a day with WorkManager; iPhone checks
 * when the system gives the app background time, and every time the app opens.
 */
class NewContentAlerts(private val app: AppServices) {

    private val store by lazy { app.platform.store(PREFS) }

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _asked = MutableStateFlow(true)
    /** False until the person has answered the "get alerts?" question on Home. */
    val asked: StateFlow<Boolean> = _asked.asStateFlow()

    fun init() {
        _enabled.value = store.getBoolean(KEY_ON, false)
        _asked.value = store.getBoolean(KEY_ASKED, false)
        if (_enabled.value) app.platform.setContentChecks(true)
    }

    fun canNotify(): Boolean = app.platform.canNotify()

    /** Turns alerts on or off. Everything already in the app counts as seen, so only later additions are announced. */
    fun setEnabled(on: Boolean, catalog: Catalog?) {
        store.putBoolean(KEY_ON, on)
        store.putBoolean(KEY_ASKED, true)
        _enabled.value = on
        _asked.value = true
        if (on) catalog?.let { markSeen(it) }
        app.platform.setContentChecks(on)
    }

    fun dismissQuestion() {
        store.putBoolean(KEY_ASKED, true)
        _asked.value = true
    }

    /** Called when the app itself shows the newest content, so it isn't announced again later. */
    fun markSeen(catalog: Catalog) {
        store.putStringSet(KEY_KNOWN, ids(catalog))
    }

    /** The background check: downloads the content list and posts one notice for anything new. */
    suspend fun runCheck() {
        app.catalog.load()
        app.catalog.refresh(force = true)
        val catalog = app.catalog.catalog.value ?: return
        check(catalog)
    }

    /** Compares the content list with what was seen before and posts one notice for anything new. */
    fun check(catalog: Catalog) {
        if (!_enabled.value && !store.getBoolean(KEY_ON, false)) return
        val known = store.getStringSet(KEY_KNOWN)
        if (known == null) {
            markSeen(catalog)
            return
        }
        val notice = summarize(catalog, known)
        markSeen(catalog)
        if (notice != null && canNotify()) app.platform.postNotification(notice.first, notice.second)
    }

    companion object {
        private const val PREFS = "new_content_alerts"
        private const val KEY_ON = "on"
        private const val KEY_ASKED = "asked"
        private const val KEY_KNOWN = "known_ids"

        fun ids(catalog: Catalog): Set<String> = buildSet {
            catalog.tracts.forEach { add("t|" + it.id) }
            catalog.articles.forEach { add("a|" + it.id) }
            catalog.books.forEach { add("b|" + it.id) }
            catalog.charts.forEach { add("c|" + it.id) }
            catalog.audioSessions.forEach { add("s|" + it.id) }
        }

        /** The notice's title and text for anything not in [known], or null when nothing is new. */
        fun summarize(catalog: Catalog, known: Set<String>): Pair<String, String>? {
            val newTracts = catalog.tracts.filter { "t|${it.id}" !in known }
            val newArticles = catalog.articles.filter { "a|${it.id}" !in known }
            val newBooks = catalog.books.filter { "b|${it.id}" !in known }
            val newCharts = catalog.charts.filter { "c|${it.id}" !in known }
            val newAudio = catalog.audioSessions.filter { "s|${it.id}" !in known }
            val parts = listOfNotNull(
                count(newTracts.size, "tract", "tracts"),
                count(newArticles.size, "article", "articles"),
                count(newBooks.size, "book", "books"),
                count(newCharts.size, "chart", "charts"),
                count(newAudio.size, "audio series", "audio series"),
            )
            if (parts.isEmpty()) return null
            val titles = (newTracts.map { it.title } + newArticles.map { it.title } + newBooks.map { it.title } + newCharts.map { it.title } +
                newAudio.map { it.displayTitle }).take(3)
            return (joinWords(parts) + " added") to titles.joinToString(" · ")
        }

        private fun count(n: Int, one: String, many: String) = when (n) {
            0 -> null
            1 -> "1 new $one"
            else -> "$n new $many"
        }

        private fun joinWords(parts: List<String>) = when (parts.size) {
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
    }
}
