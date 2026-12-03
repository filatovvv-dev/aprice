package ru.aprice.android.parsers

import okhttp3.HttpUrl.Companion.toHttpUrl
import ru.aprice.android.data.Listing
import ru.aprice.android.data.SearchTask

/**
 * Парсер Auto.ru. Пока реализован только [buildUrl]; разбор HTML — отдельная задача.
 *
 * Формат: `https://auto.ru/{регион}/cars/{марка}/{модель}/all/?year_from=&year_to=`
 * `&transmission=..&transmission=..&engine_group=..&page=N`. Повторяющиеся параметры
 * (несколько КПП/топлив) добавляются через `addQueryParameter`.
 */
class AutoRuParser : SiteParser {

    override fun siteName(): String = "auto.ru"

    override fun buildUrl(criteria: SearchCriteria, page: Int): String {
        val builder = BASE_URL.toHttpUrl().newBuilder()
            .addPathSegment(slug(criteria.region))
            .addPathSegment("cars")
            .addPathSegment(slug(criteria.brand))
            .addPathSegment(slug(criteria.model))
            .addPathSegment("all")
            .addPathSegment("") // завершающий «/», как в проверенном примере: .../all/?year_from=...
        criteria.yearFrom?.let { builder.addQueryParameter("year_from", it.toString()) }
        criteria.yearTo?.let { builder.addQueryParameter("year_to", it.toString()) }
        // Порядок — по порядку объявления enum, чтобы URL был детерминирован
        for (t in Transmission.entries) {
            if (t in criteria.transmissions) builder.addQueryParameter("transmission", TRANSMISSION.getValue(t))
        }
        for (f in Fuel.entries) {
            FUEL[f]?.let { if (f in criteria.fuels) builder.addQueryParameter("engine_group", it) }
        }
        builder.addQueryParameter("page", page.toString())
        return builder.build().toString()
    }

    override suspend fun parse(html: String): List<Listing> = emptyList()

    override fun postFilter(listings: List<Listing>, task: SearchTask): List<Listing> = listings

    private companion object {
        const val BASE_URL = "https://auto.ru/"

        /** КПП -> `transmission` (правила проверены Заказчиком). */
        val TRANSMISSION = mapOf(
            Transmission.AT to "AUTOMATIC",
            Transmission.MT to "MECHANICAL",
            Transmission.CVT to "VARIATOR",
            Transmission.ROBOT to "ROBOT",
        )

        /** Топливо -> `engine_group`; [Fuel.GAS] и [Fuel.HYBRID] пока не передаются. */
        val FUEL = mapOf(
            Fuel.GASOLINE to "GASOLINE",
            Fuel.DIESEL to "DIESEL",
            Fuel.ELECTRO to "ELECTRO",
        )
    }
}
