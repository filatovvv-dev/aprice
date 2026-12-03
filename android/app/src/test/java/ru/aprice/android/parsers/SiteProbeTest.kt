package ru.aprice.android.parsers

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.aprice.android.parsers.autoru.AutoRuFixture
import ru.aprice.android.parsers.autoru.AutoRuParser
import ru.aprice.android.parsers.drom.DromFixture
import ru.aprice.android.parsers.drom.DromParser

class SiteProbeTest {
    private lateinit var server: MockWebServer
    private lateinit var probe: SiteProbe

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        probe = probeFor(DromParser(DromFixture.clock))
    }

    private fun probeFor(parser: SiteParser) = SiteProbe(OkHttpClient(), parser) { server.url("/search").toString() }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun parsesAndFiltersFixtureResponse() = runBlocking {
        server.enqueue(MockResponse().setBody(DromFixture.html))
        val r = probe.run(SearchCriteria("Ford", "Focus", yearFrom = 2022, yearTo = 2022))
        assertEquals(200, r.status)
        assertTrue(r.bodyBytes > 300_000)
        assertEquals(10, r.parsed)
        assertTrue(r.filtered in 1 until 10)
        assertEquals(3, r.preview.size)
        assertTrue(r.preview.all { it.year == 2022 })
        assertEquals(1, r.main) // из 10 карточек в основной выдаче только одна
        assertTrue(r.toText().contains("Распарсено 10, main 1, после фильтра ${r.filtered}"))
        assertTrue(r.toText().contains("Ford Focus, 2022 — 2 700 000 ₽"))
    }

    @Test
    fun autoRuFixtureThroughProbe() = runBlocking {
        probe = probeFor(AutoRuParser())
        server.enqueue(MockResponse().setBody(AutoRuFixture.html))
        val r = probe.run(SearchCriteria("Ford", "Focus", yearFrom = 2021, yearTo = 2023))
        assertEquals("auto.ru", r.site)
        assertEquals(3, r.parsed)
        assertEquals(3, r.main)
        assertEquals(3, r.filtered)
        assertTrue(r.toText().contains("Ford Focus Active IV — 1 400 000 ₽"))
    }

    @Test
    fun non200IsReportedWithoutParsing() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("captcha"))
        val r = probe.run(SearchCriteria("Ford", "Focus"))
        assertEquals(429, r.status)
        assertEquals(0, r.parsed)
        assertNull(r.error)
    }

    @Test
    fun networkErrorIsReturnedNotThrown() = runBlocking {
        server.shutdown()
        val r = probe.run(SearchCriteria("Ford", "Focus"))
        assertNull(r.status)
        assertNotNull(r.error)
        assertTrue(r.toText().startsWith("Сайт:"))
    }
}
