package ru.aprice.android.parsers.autoru

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.aprice.android.parsers.Fuel
import ru.aprice.android.parsers.ListingSection
import ru.aprice.android.parsers.SearchCriteria
import ru.aprice.android.parsers.Transmission

class AutoRuParserTest {
    private val parser = AutoRuParser()
    private val criteria = SearchCriteria("Ford", "Focus", 2021, 2023)

    @Test
    fun parsesAllCardsOfFixture() {
        val list = parser.parseHtml(AutoRuFixture.html)
        assertEquals(3, list.size)
        assertTrue(list.all { it.url.startsWith("https://") })
        assertTrue(list.all { (it.price ?: 0L) > 0L })
        assertTrue(list.all { it.section == ListingSection.MAIN })
    }

    @Test
    fun firstListingIsFullyFilled() {
        val first = parser.parseHtml(AutoRuFixture.html).first()
        assertEquals("https://auto.ru/cars/used/sale/ford/focus/1160153705-f6300581/", first.url)
        assertEquals("Ford Focus Active IV", first.title)
        assertEquals(1_400_000L, first.price)
        assertEquals(2021, first.year)
        assertEquals(155_245, first.mileage)
        assertEquals(Transmission.AT, first.transmission)
        assertEquals(Fuel.DIESEL, first.fuel)
        assertEquals(1.5, first.engineVolume!!, 0.0)
        assertEquals("Москва", first.city)
        assertNull(first.publishedAt)
        assertTrue(first.missingFields.isEmpty())
    }

    @Test
    fun otherCards() {
        val list = parser.parseHtml(AutoRuFixture.html)
        val second = list[1]
        assertEquals("Ford Focus IV", second.title)
        assertEquals(1_670_000L, second.price)
        assertEquals(2021, second.year)
        assertEquals(147_325, second.mileage)
        assertEquals(Fuel.DIESEL, second.fuel)
        val third = list[2]
        assertEquals("Ford Focus IV Рестайлинг", third.title)
        assertEquals(2_700_000L, third.price)
        assertEquals(2022, third.year)
        assertEquals(53_000, third.mileage)
        assertEquals(Transmission.AT, third.transmission)
        assertEquals(Fuel.GASOLINE, third.fuel)
        assertEquals("Лопатино", third.city)
    }

    @Test
    fun repeatedParseIsIdempotent() {
        assertEquals(parser.parseHtml(AutoRuFixture.html), parser.parseHtml(AutoRuFixture.html))
        assertEquals(parser.parseHtml(AutoRuFixture.html), runBlocking { parser.parse(AutoRuFixture.html, criteria) })
    }

    @Test
    fun htmlWithoutMicrodataGivesEmptyList() {
        val html = """<div data-seo="listing-item"><div class="ad">Реклама</div></div>
            <div data-seo="listing-item"><span>нет разметки</span></div>"""
        assertTrue(parser.parseHtml(html).isEmpty())
        assertTrue(parser.parseHtml("").isEmpty())
        assertTrue(parser.parseHtml("<html><body>captcha</body></html>").isEmpty())
    }

    @Test
    fun cardWithoutTechInfoIsKeptAsPartial() {
        val html = """<div data-seo="listing-item"><span itemscope itemtype="https://schema.org/Product">
            <meta itemprop="name" content="Ford Focus"><meta itemprop="productionDate" content="2020">
            <span itemprop="offers"><meta itemprop="price" content="900000"><meta itemprop="priceCurrency" content="RUB">
            <meta itemprop="url" content="https://auto.ru/cars/used/sale/ford/focus/1-a/"></span></span></div>"""
        val l = parser.parseHtml(html).single()
        assertEquals(900_000L, l.price)
        assertTrue(l.isPartial)
        assertEquals(setOf("mileage", "transmission", "fuel", "engineVolume"), l.missingFields)
    }

    @Test
    fun foreignCurrencyIsNotTakenAsRubles() {
        val html = """<div data-seo="listing-item"><span itemscope itemtype="https://schema.org/Product">
            <meta itemprop="name" content="X"><span itemprop="offers"><meta itemprop="price" content="900000">
            <meta itemprop="priceCurrency" content="USD"><meta itemprop="url" content="https://auto.ru/x/"></span></span></div>"""
        assertNull(parser.parseHtml(html).single().price)
    }

    @Test
    fun transmissionAndFuelWordsAreMapped() {
        fun card(vararg li: String) = """<div data-seo="listing-item"><span itemscope itemtype="https://schema.org/Product">
            <meta itemprop="url" content="https://auto.ru/c/"></span>
            <ul class="ListingItemVehicleInfo__techInfoList-Zz">${li.joinToString("") { "<li>$it</li>" }}</ul></div>"""
        val cases = listOf(
            arrayOf("2.0 MT", "150 л.с., Бензин") to (Transmission.MT to Fuel.GASOLINE),
            arrayOf("1.6 CVT", "110 л.с., Газ") to (Transmission.CVT to Fuel.GAS),
            arrayOf("1.4 AMT", "Гибрид") to (Transmission.ROBOT to Fuel.HYBRID),
            arrayOf("150 л.с., Электро", "Автомат") to (Transmission.AT to Fuel.ELECTRO),
        )
        for ((items, expected) in cases) {
            val l = parser.parseHtml(card(*items)).single()
            assertEquals(items.toList().toString(), expected.first, l.transmission)
            assertEquals(items.toList().toString(), expected.second, l.fuel)
        }
        val unknown = parser.parseHtml(card("1.5 XYZ", "100 л.с., Вода")).single()
        assertNull(unknown.transmission)
        assertNull(unknown.fuel)
    }

    @Test
    fun fixtureListingsPassGasolineAutomaticFilter() {
        val c = criteria.copy(transmissions = setOf(Transmission.AT), fuels = setOf(Fuel.GASOLINE))
        val kept = parser.postFilter(parser.parseHtml(AutoRuFixture.html), c)
        assertEquals(listOf("Ford Focus IV Рестайлинг"), kept.map { it.title })
        // дизельные АКПП отсеиваются, а без фильтра по топливу остаются все три
        assertEquals(3, parser.postFilter(parser.parseHtml(AutoRuFixture.html), criteria).size)
    }
}
