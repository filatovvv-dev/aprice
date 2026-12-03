package ru.aprice.android.parsers.drom

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DromDatesTest {
    // 2026-12-01 12:00 по Москве
    private val now = Instant.parse("2026-12-01T09:00:00Z")

    @Test
    fun dayAndMonth() {
        assertEquals(Instant.parse("2026-11-11T21:00:00Z"), parseDromDate("12 ноября", now))
        assertEquals(Instant.parse("2026-11-30T21:00:00Z"), parseDromDate("1 декабря", now))
    }

    @Test
    fun futureDayAndMonthMeansPreviousYear() {
        assertEquals(Instant.parse("2025-12-24T21:00:00Z"), parseDromDate("25 декабря", now))
    }

    @Test
    fun explicitYear() {
        assertEquals(Instant.parse("2024-01-14T21:00:00Z"), parseDromDate("15 января 2024", now))
    }

    @Test
    fun relative() {
        assertEquals(Instant.parse("2026-11-30T10:00:00Z"), parseDromDate("23 часа назад", now))
        assertEquals(Instant.parse("2026-12-01T08:00:00Z"), parseDromDate("час назад", now))
        assertEquals(Instant.parse("2026-12-01T08:55:00Z"), parseDromDate("5 минут назад", now))
        assertEquals(Instant.parse("2026-11-30T21:00:00Z"), parseDromDate("сегодня", now))
        assertEquals(Instant.parse("2026-11-29T21:00:00Z"), parseDromDate("вчера", now))
        assertEquals(Instant.parse("2026-11-27T21:00:00Z"), parseDromDate("3 дня назад", now))
    }

    @Test
    fun garbageIsNull() {
        assertNull(parseDromDate("", now))
        assertNull(parseDromDate("когда-то", now))
        assertNull(parseDromDate("31 февраля", now))
        assertNull(parseDromDate("12 foo", now))
    }
}
