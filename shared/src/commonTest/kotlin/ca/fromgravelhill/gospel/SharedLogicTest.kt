package ca.fromgravelhill.gospel

import ca.fromgravelhill.gospel.data.Catalog
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.NewContentAlerts
import ca.fromgravelhill.gospel.data.Offline
import ca.fromgravelhill.gospel.data.SendFile
import ca.fromgravelhill.gospel.ui.Routes
import ca.fromgravelhill.gospel.ui.components.formatBytes
import ca.fromgravelhill.gospel.ui.components.formatDate
import ca.fromgravelhill.gospel.ui.components.formatTime
import ca.fromgravelhill.gospel.ui.components.relativeTime
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Checks of the shared code that run on both Android (JVM) and an iPhone simulator.
 * Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/
 */
class SharedLogicTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    private val sample = """
        {
          "format": 1,
          "generated": "2026-12-20T02:51:00Z",
          "tracts": [
            {"id": "tracts/the-way", "title": "The Way", "pdf": "https://example.org/the-way.pdf", "language": "English", "topics": ["Assurance"], "scripture": "John 14:6", "description": "The one way to God."},
            {"id": "tracts/el-camino", "title": "El Camino", "pdf": "https://example.org/el-camino.pdf", "language": "Spanish"}
          ],
          "articles": [
            {"id": "a/1", "title": "Part two", "pdf": "https://example.org/2.pdf", "series": "Grace", "part": 2},
            {"id": "a/2", "title": "Part one", "pdf": "https://example.org/1.pdf", "series": "Grace", "part": 1}
          ],
          "audioSessions": [
            {"id": "s/1", "title": "2024-08-31 - St. John's Conference", "tracks": [{"title": "Message 1", "url": "https://example.org/1.mp3"}]}
          ],
          "somethingNew": {"ignored": true}
        }
    """.trimIndent()

    @Test
    fun readsTheContentList() {
        val catalog = json.decodeFromString(Catalog.serializer(), sample)
        assertEquals(2, catalog.tracts.size)
        assertEquals("El Camino", catalog.tract("tracts/el-camino")?.title)
        assertEquals(listOf("Part one", "Part two"), catalog.seriesParts("Grace").map { it.title })
        assertEquals("St. John's Conference", catalog.session("s/1")?.displayTitle)
        assertEquals("English", catalog.tracts.first().language)
    }

    @Test
    fun readsTractTopicsAndSearchesThem() {
        val catalog = json.decodeFromString(Catalog.serializer(), sample)
        val way = catalog.tract("tracts/the-way")
        assertEquals(listOf("Assurance"), way?.topics)
        assertTrue(way?.searchText?.contains("john 14:6") == true)
        assertTrue(way?.searchText?.contains("assurance") == true)
        assertEquals(emptyList<String>(), catalog.tract("tracts/el-camino")?.topics)
    }

    @Test
    fun itemReferencesRoundTrip() {
        val ref = ItemRef("tract", "tracts/the-way")
        assertEquals(ref, ItemRef.parse(ref.key()))
        assertNull(ItemRef.parse("no-separator"))
    }

    @Test
    fun routesEncodeIdsLikeAndroid() {
        assertEquals("item/tract/tracts%2Fthe-way", Routes.item("tract", "tracts/the-way"))
        assertEquals("group/Sandy%20Higgins", Routes.group("Sandy Higgins"))
        assertEquals("caf%C3%A9", Routes.encodeArg("café"))
        assertEquals("a-b.c_d~e", Routes.encodeArg("a-b.c_d~e"))
    }

    @Test
    fun formatsTimesSizesAndDates() {
        assertEquals("0:00", formatTime(0))
        assertEquals("1:05", formatTime(65_000))
        assertEquals("1:01:01", formatTime(3_661_000))
        assertEquals("512 bytes", formatBytes(512))
        assertEquals("2 KB", formatBytes(2048))
        assertEquals("1.5 MB", formatBytes(1_572_864))
        assertEquals("Aug 9, 2025", formatDate("2025-08-09"))
        assertEquals("just now", relativeTime(1_000_000, now = 1_000_000))
        assertEquals("3 hours ago", relativeTime(0, now = 3 * 60 * 60 * 1000L))
    }

    @Test
    fun announcesOnlyNewContent() {
        val catalog = json.decodeFromString(Catalog.serializer(), sample)
        val known = NewContentAlerts.ids(catalog)
        assertNull(NewContentAlerts.summarize(catalog, known))
        val notice = NewContentAlerts.summarize(catalog, known - "t|tracts/the-way" - "s|s/1")
        assertEquals("1 new tract and 1 new audio series added", notice?.first)
        assertTrue(notice?.second?.contains("The Way") == true)
    }

    @Test
    fun savedFileNamesAreStable() {
        assertEquals("pdf", Offline.extension("https://example.org/files/a.PDF?x=1"))
        assertEquals("bin", Offline.extension("https://example.org/download"))
        assertEquals(40, Offline.hash("https://example.org/a.pdf").length)
        assertEquals(Offline.hash("x"), Offline.hash("x"))
        assertEquals("A tract name", SendFile.safeName("A tract: name"))
        assertEquals("Gospel tract", SendFile.safeName("   "))
    }
}
