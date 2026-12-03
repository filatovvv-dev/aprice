package ru.aprice.android.parsers

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.aprice.android.parsers.autoru.AutoRuParser

/** Дополнительные проверки buildUrl Auto.ru (основные — в [UrlBuilderTest]). */
class AutoRuUrlTest {
    private val parser = AutoRuParser()
    private val base = SearchCriteria("Ford", "Focus", 2021, 2023)

    @Test
    fun brandAndModelAreLowercase() {
        val url = parser.buildUrl(SearchCriteria("FORD", "FoCuS")).toHttpUrl()
        assertEquals(listOf("moskva", "cars", "ford", "focus", "all"), url.pathSegments.filter { it.isNotEmpty() })
    }

    @Test
    fun repeatedCallIsIdempotent() {
        val c = base.copy(transmissions = setOf(Transmission.AT, Transmission.MT), fuels = setOf(Fuel.GASOLINE, Fuel.DIESEL))
        assertEquals(parser.buildUrl(c), parser.buildUrl(c))
        assertEquals(parser.buildUrl(c, 3), parser.buildUrl(c, 3))
    }

    @Test
    fun fourRepeatedParametersForTwoByTwo() {
        val url = parser.buildUrl(
            base.copy(transmissions = setOf(Transmission.AT, Transmission.MT), fuels = setOf(Fuel.GASOLINE, Fuel.DIESEL)),
        ).toHttpUrl()
        assertEquals(2, url.queryParameterValues("transmission").size)
        assertEquals(2, url.queryParameterValues("engine_group").size)
        assertTrue(url.queryParameterValues("year_from") == listOf("2021") && url.queryParameterValues("year_to") == listOf("2023"))
    }
}
