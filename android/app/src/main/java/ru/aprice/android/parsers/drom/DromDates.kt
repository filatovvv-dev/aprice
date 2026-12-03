package ru.aprice.android.parsers.drom

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val MOSCOW: ZoneId = ZoneId.of("Europe/Moscow")

private val MONTHS = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)

private val MINUTES_AGO = Regex("""^(?:(\d+)\s+)?минут\p{L}*\s+назад$""")
private val HOURS_AGO = Regex("""^(?:(\d+)\s+)?час\p{L}*\s+назад$""")
private val DAYS_AGO = Regex("""^(?:(\d+)\s+)?(?:день|дня|дней)\s+назад$""")
private val DAY_MONTH = Regex("""^(\d{1,2})\s+(\p{L}+)(?:\s+(\d{4}))?""")

/**
 * Разбирает дату публикации Drom относительно момента [now].
 *
 * Понимает: `12 ноября` / `12 ноября 2025` (начало суток по Москве; без года — ближайшая
 * прошедшая такая дата), `сегодня`, `вчера`, `5 минут назад`, `час назад`, `23 часа назад`,
 * `2 дня назад`. Иное → `null`.
 */
internal fun parseDromDate(text: String, now: Instant): Instant? {
    val t = text.replace(' ', ' ').trim().lowercase()
    val today = now.atZone(MOSCOW).toLocalDate()
    fun startOf(date: LocalDate): Instant = date.atStartOfDay(MOSCOW).toInstant()
    fun count(m: MatchResult) = m.groupValues[1].toLongOrNull() ?: 1L

    MINUTES_AGO.matchEntire(t)?.let { return now.minus(count(it), ChronoUnit.MINUTES) }
    HOURS_AGO.matchEntire(t)?.let { return now.minus(count(it), ChronoUnit.HOURS) }
    DAYS_AGO.matchEntire(t)?.let { return startOf(today.minusDays(count(it))) }
    if (t == "сегодня") return startOf(today)
    if (t == "вчера") return startOf(today.minusDays(1))

    val m = DAY_MONTH.find(t) ?: return null
    val month = MONTHS.indexOf(m.groupValues[2]) + 1
    if (month == 0) return null
    val explicitYear = m.groupValues[3].toIntOrNull()
    return try {
        var date = LocalDate.of(explicitYear ?: today.year, month, m.groupValues[1].toInt())
        if (explicitYear == null && date.isAfter(today)) date = date.minusYears(1)
        startOf(date)
    } catch (e: DateTimeException) {
        null
    }
}
