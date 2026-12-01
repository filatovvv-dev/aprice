package ru.aprice.android.parsers

import okhttp3.HttpUrl.Companion.toHttpUrl
import ru.aprice.android.data.Listing
import ru.aprice.android.data.SearchTask

/**
 * Парсер Drom.ru. Пока реализован только [buildUrl]; разбор HTML — отдельная задача.
 *
 * Формат: `https://auto.drom.ru/[region77/]{марка}/{модель}/{топливо}/[page2/]`
 * `?minyear=&maxyear=&transmission[]=..`. Топливо — сегмент пути (`benzin`/`dizel`/`electro`/`all`),
 * пагинация — сегмент `page{N}/` (на десктопе `?page=N` у Drom не работает).
 *
 * Регион: slug `moskva` у Drom даёт 404 (см. desktop `_region_segment`), поэтому `moskva`
 * переводится в код `region77`, числовой регион — в `region{N}`, прочее — вся Россия.
 */
class DromParser : SiteParser {

    override fun siteName(): String = "drom.ru"

    override fun buildUrl(criteria: SearchCriteria, page: Int): String {
        val builder = BASE_URL.toHttpUrl().newBuilder()
        regionSegment(criteria.region)?.let { builder.addPathSegment(it) }
        builder.addPathSegment(slug(criteria.brand)).addPathSegment(slug(criteria.model))
        builder.addPathSegment(fuelSegment(criteria.fuels))
        if (page > 1) builder.addPathSegment("page$page")
        // Имя «transmission[]» оставляем с литеральными скобками, как в проверенном примере
        criteria.yearFrom?.let { builder.addQueryParameter("minyear", it.toString()) }
        criteria.yearTo?.let { builder.addQueryParameter("maxyear", it.toString()) }
        val codes = Transmission.entries
            .filter { it in criteria.transmissions }
            .flatMap { TRANSMISSION.getValue(it) }
        for (code in codes) builder.addEncodedQueryParameter("transmission[]", code.toString())
        // Завершающий «/»: пустой последний сегмент
        return builder.addPathSegment("").build().toString()
    }

    /** Ровно одно известное топливо -> его сегмент; пусто, несколько или GAS/HYBRID -> `all`. */
    private fun fuelSegment(fuels: Set<Fuel>): String {
        val segments = fuels.mapNotNull { FUEL[it] }.distinct()
        return if (fuels.size == 1 && segments.size == 1) segments.single() else "all"
    }

    private fun regionSegment(region: String): String? {
        val r = slug(region)
        return when {
            r == "moskva" -> "region77"
            r.isNotEmpty() && r.all { it.isDigit() } -> "region$r"
            else -> null
        }
    }

    override suspend fun parse(html: String): List<Listing> = emptyList()

    override fun postFilter(listings: List<Listing>, task: SearchTask): List<Listing> = listings

    private companion object {
        const val BASE_URL = "https://auto.drom.ru/"

        /** КПП -> коды `transmission[]` (АКПП у Drom — два кода: 2 и 5). */
        val TRANSMISSION = mapOf(
            Transmission.MT to listOf(1),
            Transmission.AT to listOf(2, 5),
            Transmission.CVT to listOf(3),
            Transmission.ROBOT to listOf(4),
        )

        val FUEL = mapOf(
            Fuel.GASOLINE to "benzin",
            Fuel.DIESEL to "dizel",
            Fuel.ELECTRO to "electro",
        )
    }
}
