package ru.aprice.android.parsers.drom

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Реальный HTML выдачи Drom (Ford Focus, 2021–2023, бензин, АКПП/робот), снятый смоук-пробой #47. */
object DromFixture {
    /** Текст фикстуры. */
    val html: String by lazy {
        checkNotNull(DromFixture::class.java.getResourceAsStream("/drom_search_focus_2021_2023.html")) { "нет фикстуры" }
            .use { String(it.readBytes(), Charsets.UTF_8) }
    }

    /** Момент «сейчас» для относительных дат (смоук-проба шла 2026-12-01). */
    val NOW: Instant = Instant.parse("2026-12-01T09:00:00Z")

    /** Часы, зафиксированные на [NOW]. */
    val clock: Clock = Clock.fixed(NOW, ZoneOffset.UTC)
}
