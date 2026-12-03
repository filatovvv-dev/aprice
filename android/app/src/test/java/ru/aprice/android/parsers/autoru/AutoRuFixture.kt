package ru.aprice.android.parsers.autoru

/**
 * Реальный фрагмент мобильной выдачи Auto.ru (блок `ListingCars`, 3 карточки).
 *
 * Как получена: Заказчик открыл на телефоне
 * `https://auto.ru/moskva/cars/ford/focus/all/?year_from=2021&year_to=2023` (мобильная вёрстка,
 * 2026-12-04) и сохранил HTML блока `<div class="ListingCars-SX2KE …">`; файл передан в чат как
 * `a.mhtml` (по факту это обычный HTML-фрагмент, 46 КБ, не mhtml). Исходная страница целиком
 * (~4,5 МБ) в чат не передавалась. Для воспроизведения: открыть тот же URL в мобильном браузере и
 * вырезать этот блок из DOM.
 */
object AutoRuFixture {
    /** Текст фикстуры. */
    val html: String by lazy {
        checkNotNull(AutoRuFixture::class.java.getResourceAsStream("/auto_ru_focus_2021_2023.html")) { "нет фикстуры" }
            .use { String(it.readBytes(), Charsets.UTF_8) }
    }
}
