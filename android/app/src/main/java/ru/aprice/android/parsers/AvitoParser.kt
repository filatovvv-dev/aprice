package ru.aprice.android.parsers

import ru.aprice.android.data.Listing
import ru.aprice.android.data.SearchTask

/**
 * Заглушка парсера площадки Avito.
 *
 * TODO: реализовать [buildUrl], [parse] и [postFilter] (отдельная задача).
 */
class AvitoParser : SiteParser {

    /** TODO: построить адрес поиска; пока возвращает пустую строку. */
    override fun buildUrl(task: SearchTask): String = ""

    /** TODO: разобрать HTML; пока возвращает пустой список. */
    override suspend fun parse(html: String): List<Listing> = emptyList()

    /** TODO: применить постфильтр; пока возвращает список без изменений. */
    override fun postFilter(listings: List<Listing>, task: SearchTask): List<Listing> = listings
}
