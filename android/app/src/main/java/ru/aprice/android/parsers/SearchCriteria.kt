package ru.aprice.android.parsers

/** Коробка передач (универсальное значение; каждая площадка переводит его в свой параметр). */
enum class Transmission { MT, AT, CVT, ROBOT }

/** Тип топлива. [GAS] и [HYBRID] заведены на будущее: URL-билдеры их пока не используют. */
enum class Fuel { GASOLINE, DIESEL, ELECTRO, GAS, HYBRID }

/**
 * Параметры поиска, общие для всех площадок.
 *
 * @property brand марка (как в справочнике, например «Ford»); в URL превращается в slug.
 * @property model модель (например «Focus»).
 * @property yearFrom год выпуска от (включительно) или `null`.
 * @property yearTo год выпуска до (включительно) или `null`.
 * @property transmissions допустимые КПП; пустое множество — любая. Если заданы несколько,
 * в URL попадают все (условие «или» на стороне площадки).
 * @property fuels допустимое топливо; пустое множество — любое.
 * @property priceMin цена от, ₽, или `null`.
 * @property priceMax цена до, ₽, или `null`.
 * @property region slug региона; по умолчанию `moskva`, как на десктопе.
 */
data class SearchCriteria(
    val brand: String,
    val model: String,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val transmissions: Set<Transmission> = emptySet(),
    val fuels: Set<Fuel> = emptySet(),
    val priceMin: Long? = null,
    val priceMax: Long? = null,
    val region: String = DEFAULT_REGION,
) {
    companion object {
        /** Регион по умолчанию (desktop: `server/parsers/autoru.py`, `DEFAULT_REGION`). */
        const val DEFAULT_REGION = "moskva"
    }
}

/**
 * Slug для пути URL — то же правило, что `_slug` в desktop-парсерах: обрезка пробелов, нижний
 * регистр, пробелы → `_`. Недопустимые символы экранирует сам `HttpUrl.Builder`.
 */
internal fun slug(value: String): String = value.trim().lowercase().replace(' ', '_')
