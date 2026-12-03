package ru.aprice.android.parsers

import okhttp3.HttpUrl.Companion.toHttpUrl
import ru.aprice.android.data.Listing
import ru.aprice.android.data.SearchTask

/**
 * Парсер Avito. Пока реализован только [buildUrl]; разбор HTML — отдельная задача.
 *
 * Формат: `https://www.avito.ru/{регион}/avtomobili/{марка}/{модель}?minyear=&maxyear=`
 * `&pmin=&pmax=&p=N`. КПП и топливо в URL **не передаются** (сайт применяет их некорректно) —
 * их отсеивает пост-фильтрация после парсинга.
 */
class AvitoParser : SiteParser {

    override fun siteName(): String = "avito.ru"

    override fun buildUrl(criteria: SearchCriteria, page: Int): String {
        val builder = BASE_URL.toHttpUrl().newBuilder()
            .addPathSegment(slug(criteria.region))
            .addPathSegment("avtomobili")
            .addPathSegment(slug(criteria.brand))
            .addPathSegment(slug(criteria.model))
        criteria.yearFrom?.let { builder.addQueryParameter("minyear", it.toString()) }
        criteria.yearTo?.let { builder.addQueryParameter("maxyear", it.toString()) }
        criteria.priceMin?.let { builder.addQueryParameter("pmin", it.toString()) }
        criteria.priceMax?.let { builder.addQueryParameter("pmax", it.toString()) }
        builder.addQueryParameter("p", page.toString())
        return builder.build().toString()
    }

    override suspend fun parse(html: String): List<Listing> = emptyList()

    override fun postFilter(listings: List<Listing>, task: SearchTask): List<Listing> = listings

    private companion object {
        const val BASE_URL = "https://www.avito.ru/"
    }
}
