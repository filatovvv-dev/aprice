package ru.aprice.android.parsers.drom

import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.aprice.android.parsers.Fuel
import ru.aprice.android.parsers.ListingSection
import ru.aprice.android.parsers.SearchCriteria
import ru.aprice.android.parsers.Transmission

class DromParserTest {
    private val parser = DromParser(DromFixture.clock)
    private val criteria = SearchCriteria("Ford", "Focus", 2021, 2023)

    @Test
    fun parsesAllCardsOfFixture() {
        val list = parser.parseHtml(DromFixture.html)
        assertEquals(10, list.size)
        assertTrue(list.all { it.url.startsWith("https://auto.drom.ru/") && it.url.endsWith(".html") })
        assertEquals(10, list.map { it.url }.toSet().size)
    }

    @Test
    fun firstListingHasRequiredFields() {
        val first = parser.parseHtml(DromFixture.html).first()
        assertEquals("https://auto.drom.ru/moscow/ford/focus/178334269.html", first.url)
        assertEquals("Ford Focus, 2022", first.title)
        assertEquals(2_700_000L, first.price)
        assertEquals(2022, first.year)
        assertEquals(53_000, first.mileage)
        assertEquals(Transmission.AT, first.transmission)
        assertEquals(Fuel.GASOLINE, first.fuel)
        assertEquals(1.5, first.engineVolume!!, 0.0)
        assertEquals("Москва", first.city)
        assertEquals(Instant.parse("2026-11-11T21:00:00Z"), first.publishedAt) // 12 ноября, 00:00 МСК
        assertEquals(ListingSection.MAIN, first.section)
        assertTrue(first.missingFields.isEmpty())
    }

    @Test
    fun hybridRobotCardFromNearbySection() {
        val l = parser.parseHtml(DromFixture.html)[1]
        assertEquals("https://auto.drom.ru/grodno/ford/focus/564391476.html", l.url)
        assertEquals(1_398_200L, l.price)
        assertEquals(199_900, l.mileage)
        assertEquals(Transmission.ROBOT, l.transmission)
        assertEquals(Fuel.HYBRID, l.fuel)
        assertEquals(1.0, l.engineVolume!!, 0.0)
        assertEquals("Гродно", l.city) // «(≈ 1 050 км)» отброшено
        assertEquals(ListingSection.NEARBY, l.section)
    }

    @Test
    fun preorderCardCityIsDestination() {
        val l = parser.parseHtml(DromFixture.html)[3]
        assertEquals("Красноярск", l.city) // «Китай → Красноярск»
        assertEquals(ListingSection.PREORDER, l.section)
        assertNotNull(l.publishedAt) // «23 часа назад»
        assertEquals(Instant.parse("2026-11-30T10:00:00Z"), l.publishedAt)
    }

    @Test
    fun sectionsAreDetected() {
        val counts = parser.parseHtml(DromFixture.html).groupingBy { it.section }.eachCount()
        assertEquals(1, counts[ListingSection.MAIN])
        assertEquals(2, counts[ListingSection.NEARBY])
        assertEquals(7, counts[ListingSection.PREORDER])
    }

    @Test
    fun noFieldIsMissingOnRealPage() {
        // фиксируем факт: на реальной странице все 10 карточек полные
        assertTrue(parser.parseHtml(DromFixture.html).none { it.isPartial })
    }

    @Test
    fun repeatedParseIsIdempotent() {
        assertEquals(parser.parseHtml(DromFixture.html), parser.parseHtml(DromFixture.html))
        val viaApi = runBlocking { parser.parse(DromFixture.html, criteria) }
        assertEquals(parser.parseHtml(DromFixture.html), viaApi)
    }

    @Test
    fun missingFieldsMakeListingPartialButKeepIt() {
        val html = """
            <div data-ftid="bulls-list_bull">
              <a href="/moscow/ford/focus/1.html" data-ftid="bull_title"><h3>Ford Focus</h3></a>
            </div>
            <div data-ftid="bulls-list_bull"><span data-ftid="bull_price">1 000</span></div>
        """.trimIndent()
        val list = parser.parseHtml(html)
        assertEquals(1, list.size) // карточка без ссылки пропускается
        val l = list.single()
        assertEquals("https://auto.drom.ru/moscow/ford/focus/1.html", l.url)
        assertTrue(l.isPartial)
        assertEquals(setOf("price", "year", "mileage", "transmission", "fuel", "engineVolume"), l.missingFields)
    }

    @Test
    fun emptyOrForeignHtmlGivesEmptyList() {
        assertTrue(parser.parseHtml("").isEmpty())
        assertTrue(parser.parseHtml("<html><body>captcha</body></html>").isEmpty())
    }

    @Test
    fun toListingNeedsPrice() {
        val l = parser.parseHtml(DromFixture.html).first()
        val room = l.toListing(taskId = 7, site = "drom.ru", parsedAt = DromFixture.NOW)!!
        assertEquals("AT", room.transmission)
        assertEquals("GASOLINE", room.fuel)
        assertEquals(2_700_000L, room.price)
        assertEquals(null, l.copy(price = null).toListing(7, "drom.ru", DromFixture.NOW))
    }
}
