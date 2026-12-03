package ru.aprice.android.parsers

import okhttp3.HttpUrl.Companion.toHttpUrl
import ru.aprice.android.parsers.autoru.AutoRuParser
import ru.aprice.android.parsers.drom.DromParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlBuilderTest {
    private val base = SearchCriteria(brand = "Ford", model = "Focus", yearFrom = 2021, yearTo = 2023)

    // ---------- Auto.ru ----------
    private val autoRu = AutoRuParser()

    @Test
    fun autoRuGasolineAndAutomatic() {
        val url = autoRu.buildUrl(base.copy(fuels = setOf(Fuel.GASOLINE), transmissions = setOf(Transmission.AT))).toHttpUrl()
        assertEquals(listOf("moskva", "cars", "ford", "focus", "all"), url.pathSegments.filter { it.isNotEmpty() })
        assertEquals(listOf("GASOLINE"), url.queryParameterValues("engine_group"))
        assertEquals(listOf("AUTOMATIC"), url.queryParameterValues("transmission"))
        assertEquals("2021", url.queryParameter("year_from"))
        assertEquals("2023", url.queryParameter("year_to"))
    }

    @Test
    fun autoRuRepeatedParameters() {
        val url = autoRu.buildUrl(
            base.copy(
                fuels = setOf(Fuel.GASOLINE, Fuel.DIESEL),
                transmissions = setOf(Transmission.AT, Transmission.MT),
            ),
        ).toHttpUrl()
        assertEquals(setOf("GASOLINE", "DIESEL"), url.queryParameterValues("engine_group").toSet())
        assertEquals(2, url.queryParameterValues("engine_group").size)
        assertEquals(setOf("AUTOMATIC", "MECHANICAL"), url.queryParameterValues("transmission").toSet())
        assertEquals(2, url.queryParameterValues("transmission").size)
    }

    @Test
    fun autoRuAllTransmissionValues() {
        val url = autoRu.buildUrl(base.copy(transmissions = Transmission.entries.toSet())).toHttpUrl()
        assertEquals(setOf("AUTOMATIC", "MECHANICAL", "VARIATOR", "ROBOT"), url.queryParameterValues("transmission").toSet())
    }

    @Test
    fun autoRuEmptySetsAddNothing() {
        val url = autoRu.buildUrl(base).toHttpUrl()
        assertTrue(url.queryParameterValues("transmission").isEmpty())
        assertTrue(url.queryParameterValues("engine_group").isEmpty())
    }

    @Test
    fun autoRuUnusedFuelsAreSkipped() {
        val url = autoRu.buildUrl(base.copy(fuels = setOf(Fuel.GAS, Fuel.HYBRID))).toHttpUrl()
        assertTrue(url.queryParameterValues("engine_group").isEmpty())
    }

    @Test
    fun autoRuPageParameter() {
        assertEquals("1", autoRu.buildUrl(base).toHttpUrl().queryParameter("page"))
        assertEquals("2", autoRu.buildUrl(base, page = 2).toHttpUrl().queryParameter("page"))
    }

    @Test
    fun autoRuRegionAndSlug() {
        val url = autoRu.buildUrl(SearchCriteria("Land Rover", "Range Rover", region = "sankt-peterburg")).toHttpUrl()
        assertEquals(listOf("sankt-peterburg", "cars", "land_rover", "range_rover", "all"), url.pathSegments.filter { it.isNotEmpty() })
    }

    @Test
    fun autoRuExampleFromSpec() {
        val url = autoRu.buildUrl(
            base.copy(transmissions = setOf(Transmission.ROBOT, Transmission.AT), fuels = setOf(Fuel.GASOLINE)),
        )
        assertEquals(
            "https://auto.ru/moskva/cars/ford/focus/all/?year_from=2021&year_to=2023" +
                "&transmission=AUTOMATIC&transmission=ROBOT&engine_group=GASOLINE&page=1",
            url,
        )
    }

    // ---------- Drom ----------
    private val drom = DromParser()

    @Test
    fun dromGasolineAutomaticAndVariator() {
        val raw = drom.buildUrl(
            SearchCriteria("Nissan", "Qashqai", 2020, 2024, setOf(Transmission.AT, Transmission.CVT), setOf(Fuel.GASOLINE)),
        )
        val url = raw.toHttpUrl()
        assertTrue(url.encodedPath.contains("/benzin/"))
        assertEquals(setOf("2", "3", "5"), url.queryParameterValues("transmission[]").filterNotNull().toSet())
        assertEquals(3, url.queryParameterValues("transmission[]").size)
        assertTrue(raw.contains("transmission[]=2"))
        assertTrue(raw.contains("transmission[]=3"))
        assertTrue(raw.contains("transmission[]=5"))
    }

    @Test
    fun dromEmptyFuelsIsAllSegment() {
        val url = drom.buildUrl(base).toHttpUrl()
        assertTrue(url.encodedPath.endsWith("/focus/all/"))
    }

    @Test
    fun dromFuelSegments() {
        assertTrue(drom.buildUrl(base.copy(fuels = setOf(Fuel.DIESEL))).contains("/focus/dizel/"))
        assertTrue(drom.buildUrl(base.copy(fuels = setOf(Fuel.ELECTRO))).contains("/focus/electro/"))
        // несколько видов топлива или GAS/HYBRID — отдельного сегмента нет
        assertTrue(drom.buildUrl(base.copy(fuels = setOf(Fuel.GASOLINE, Fuel.DIESEL))).contains("/focus/all/"))
        assertTrue(drom.buildUrl(base.copy(fuels = setOf(Fuel.HYBRID))).contains("/focus/all/"))
    }

    @Test
    fun dromEmptyTransmissionsHaveNoParameter() {
        val url = drom.buildUrl(base.copy(fuels = setOf(Fuel.GASOLINE))).toHttpUrl()
        assertTrue(url.queryParameterValues("transmission[]").isEmpty())
        assertFalse(url.toString().contains("transmission"))
    }

    @Test
    fun dromAllTransmissionCodes() {
        val url = drom.buildUrl(base.copy(transmissions = Transmission.entries.toSet())).toHttpUrl()
        assertEquals(listOf("1", "2", "5", "3", "4"), url.queryParameterValues("transmission[]").filterNotNull())
    }

    @Test
    fun dromYears() {
        val url = drom.buildUrl(SearchCriteria("Nissan", "Qashqai", 2020, 2024)).toHttpUrl()
        assertEquals("2020", url.queryParameter("minyear"))
        assertEquals("2024", url.queryParameter("maxyear"))
        val none = drom.buildUrl(SearchCriteria("Nissan", "Qashqai")).toHttpUrl()
        assertNull(none.queryParameter("minyear"))
        assertNull(none.queryParameter("maxyear"))
    }

    @Test
    fun dromPageIsPathSegment() {
        assertFalse(drom.buildUrl(base).contains("page"))
        val url = drom.buildUrl(base, page = 2).toHttpUrl()
        assertTrue(url.encodedPath.endsWith("/all/page2/"))
        assertNull(url.queryParameter("page"))
    }

    @Test
    fun dromRegion() {
        assertTrue(drom.buildUrl(base).startsWith("https://auto.drom.ru/region77/ford/focus/"))
        assertTrue(drom.buildUrl(base.copy(region = "54")).startsWith("https://auto.drom.ru/region54/ford/focus/"))
        assertTrue(drom.buildUrl(base.copy(region = "rossiya")).startsWith("https://auto.drom.ru/ford/focus/"))
    }

    // ---------- Avito ----------
    private val avito = AvitoParser()

    @Test
    fun avitoOnlyBrandModelYearRegionPrice() {
        val url = avito.buildUrl(
            base.copy(
                transmissions = setOf(Transmission.AT, Transmission.MT),
                fuels = setOf(Fuel.GASOLINE),
                priceMin = 500_000,
                priceMax = 1_500_000,
            ),
        ).toHttpUrl()
        assertEquals(listOf("moskva", "avtomobili", "ford", "focus"), url.pathSegments)
        assertEquals("2021", url.queryParameter("minyear"))
        assertEquals("2023", url.queryParameter("maxyear"))
        assertEquals("500000", url.queryParameter("pmin"))
        assertEquals("1500000", url.queryParameter("pmax"))
        val text = url.toString().lowercase()
        for (word in listOf("transmission", "fuel", "engine", "gasoline", "automatic")) assertFalse(word, text.contains(word))
        assertEquals(setOf("minyear", "maxyear", "pmin", "pmax", "p"), url.queryParameterNames)
    }

    @Test
    fun avitoNoPriceWhenNotSet() {
        val url = avito.buildUrl(base).toHttpUrl()
        assertNull(url.queryParameter("pmin"))
        assertNull(url.queryParameter("pmax"))
    }

    @Test
    fun avitoPageParameter() {
        assertEquals("1", avito.buildUrl(base).toHttpUrl().queryParameter("p"))
        assertEquals("2", avito.buildUrl(base, page = 2).toHttpUrl().queryParameter("p"))
    }

    @Test
    fun siteNames() {
        assertEquals("auto.ru", autoRu.siteName())
        assertEquals("drom.ru", drom.siteName())
        assertEquals("avito.ru", avito.siteName())
    }
}
