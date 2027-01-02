package ca.fromgravelhill.gospel.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The content list made from the website by tools/build_catalog.py.
 * Every field has a default so an older or newer catalog still loads.
 */
@Serializable
data class Catalog(
    val format: Int = 1,
    val generated: String = "",
    val source: String = "",
    val site: SiteInfo = SiteInfo(),
    val tracts: List<Tract> = emptyList(),
    val articles: List<Article> = emptyList(),
    val books: List<Book> = emptyList(),
    val charts: List<Chart> = emptyList(),
    val audioGroups: List<AudioGroup> = emptyList(),
    val audioSessions: List<AudioSession> = emptyList(),
    val recent: List<RecentRef> = emptyList(),
    val pages: List<Page> = emptyList(),
) {
    private val tractById by lazy { tracts.associateBy { it.id } }

    private val articleById by lazy { articles.associateBy { it.id } }

    private val bookById by lazy { books.associateBy { it.id } }

    private val chartById by lazy { charts.associateBy { it.id } }

    private val sessionById by lazy { audioSessions.associateBy { it.id } }

    private val groupById by lazy { audioGroups.associateBy { it.id } }

    val groupsBySession: Map<String, List<AudioGroup>> by lazy {
        val map = HashMap<String, MutableList<AudioGroup>>()
        audioGroups.forEach { g -> g.sessions.forEach { s -> map.getOrPut(s) { mutableListOf() }.add(g) } }
        map
    }

    fun tract(id: String) = tractById[id]
    fun article(id: String) = articleById[id]
    fun book(id: String) = bookById[id]
    fun chart(id: String) = chartById[id]
    fun session(id: String) = sessionById[id]
    fun group(id: String) = groupById[id]

    fun readable(kind: String, id: String): Readable? = when (kind) {
        Kind.TRACT -> tract(id)
        Kind.ARTICLE -> article(id)
        Kind.BOOK -> book(id)
        Kind.CHART -> chart(id)
        else -> null
    }

    fun seriesParts(series: String): List<Article> =
        articles.filter { it.series == series }.sortedWith(compareBy({ it.part ?: Int.MAX_VALUE }, { it.sort }))

    fun page(id: String) = pages.firstOrNull { it.id == id }
}

object Kind {
    const val TRACT = "tract"
    const val ARTICLE = "article"
    const val BOOK = "book"
    const val CHART = "chart"
    const val AUDIO = "audio"

    /** The name shown for something to read. */
    fun label(kind: String): String = when (kind) {
        TRACT -> "Tract"
        ARTICLE -> "Article"
        CHART -> "Chart"
        else -> "Book"
    }
}

@Serializable
data class SiteInfo(
    val title: String = "The Gospel from Gravel Hill",
    val subtitle: String = "",
    val url: String = "https://gospel.fromgravelhill.ca",
    val email: String = "gospel@fromgravelhill.ca",
    val contact: String = "https://gospel.fromgravelhill.ca/contact/",
)

/** Anything the reader can open: tracts, articles, books and charts. [pdf] is a PDF, or for some charts a picture. */
interface Readable {
    val id: String
    val title: String
    val author: String
    val pdf: String
    val cover: String?
    val url: String
    val date: String
    val sort: String
    val kind: String
}

@Serializable
data class Tract(
    override val id: String,
    override val title: String,
    val language: String = "English",
    val format: String = "Tract",
    override val date: String = "",
    override val sort: String = "",
    override val url: String = "",
    override val pdf: String,
    override val cover: String? = null,
    override val author: String = "",
    val topics: List<String> = emptyList(),
    val scripture: String = "",
    val description: String = "",
) : Readable {
    override val kind: String get() = Kind.TRACT

    /** Everything a search looks through, in small letters. */
    val searchText: String
        get() = "$title $author $language $format ${topics.joinToString(" ")} $scripture $description".lowercase()
}

@Serializable
data class Article(
    override val id: String,
    override val title: String,
    override val author: String = "",
    override val date: String = "",
    override val sort: String = "",
    override val url: String = "",
    override val pdf: String,
    override val cover: String? = null,
    val series: String? = null,
    val part: Int? = null,
) : Readable {
    override val kind: String get() = Kind.ARTICLE
}

@Serializable
data class Book(
    override val id: String,
    override val title: String,
    override val author: String = "",
    override val date: String = "",
    override val sort: String = "",
    override val url: String = "",
    override val pdf: String,
    val pdfLabel: String = "",
    override val cover: String? = null,
    val files: List<BookFile> = emptyList(),
    val pages: Int? = null,
    val tracks: List<Track> = emptyList(),
) : Readable {
    override val kind: String get() = Kind.BOOK
}

@Serializable
data class Chart(
    override val id: String,
    override val title: String,
    override val author: String = "",
    override val date: String = "",
    override val sort: String = "",
    override val url: String = "",
    @SerialName("file") override val pdf: String,
    override val cover: String? = null,
    val subject: String = "",
    val scripture: String = "",
    val description: String = "",
) : Readable {
    override val kind: String get() = Kind.CHART

    /** Everything a search looks through, in small letters. */
    val searchText: String
        get() = "$title $author $subject $scripture $description".lowercase()
}

/** What kind of file an address leads to, for sending it or opening it in another app. */
object FileType {
    private val pictures = mapOf("jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "webp" to "image/webp", "gif" to "image/gif")

    /** The ending of the file name in small letters. A PDF unless it is one of the picture types. */
    fun ending(url: String): String =
        url.substringBefore('?').substringAfterLast('.', "").lowercase().takeIf { it in pictures } ?: "pdf"

    fun mime(url: String): String = pictures[ending(url)] ?: "application/pdf"
}

@Serializable
data class BookFile(val label: String, val url: String)

@Serializable
data class Track(
    val title: String,
    val url: String,
    val section: String? = null,
)

@Serializable
data class AudioGroup(
    val id: String,
    val title: String,
    val kind: String = "speaker",
    val date: String = "",
    val sort: String = "",
    val url: String = "",
    val sessions: List<String> = emptyList(),
) {
    val isConference: Boolean get() = kind == "conference"

    /** "Sandy Higgins Messages" -> "Sandy Higgins", "2025 Conference Audio" -> "2025". */
    val shortTitle: String
        get() = title.removeSuffix(" Messages").removeSuffix(" Conference Audio").trim()
}

@Serializable
data class AudioSession(
    val id: String,
    val title: String,
    val date: String = "",
    val sort: String = "",
    val url: String = "",
    val tracks: List<Track> = emptyList(),
    val intro: String? = null,
    val images: List<String> = emptyList(),
    val external: String? = null,
) {
    /** Titles start with the date ("2024-08-31 - St. John's Conference"); drop it for display. */
    val displayTitle: String
        get() = title.replace(Regex("^\\d{4}-\\d{2}-\\d{2}\\s*[-–]\\s*"), "").ifBlank { title }
}

@Serializable
data class RecentRef(val kind: String, val id: String)

@Serializable
data class Page(
    val id: String,
    val title: String,
    val url: String = "",
    val blocks: List<PageBlock> = emptyList(),
)

@Serializable
data class PageBlock(
    val type: String,
    val text: String = "",
)

/** A short reference used for favourites, offline items and "continue". */
data class ItemRef(val kind: String, val id: String) {
    fun key() = "$kind|$id"

    companion object {
        fun parse(key: String): ItemRef? {
            val i = key.indexOf('|')
            if (i <= 0) return null
            return ItemRef(key.substring(0, i), key.substring(i + 1))
        }
    }
}

@Serializable
data class PlayQueueItem(
    @SerialName("t") val title: String,
    @SerialName("u") val url: String,
    @SerialName("a") val album: String = "",
    @SerialName("r") val ref: String = "",
)
