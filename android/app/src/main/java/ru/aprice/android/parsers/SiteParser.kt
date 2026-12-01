package ru.aprice.android.parsers

import ru.aprice.android.data.Listing
import ru.aprice.android.data.SearchTask

/**
 * Парсер одной площадки объявлений (аналог парсеров desktop-версии).
 *
 * Конвейер: [buildUrl] -> загрузка HTML (OkHttp) -> [parse] -> [postFilter].
 * На этом этапе реализован только [buildUrl] и [siteName].
 */
interface SiteParser {
    /** Короткое имя площадки (`auto.ru`, `drom.ru`, `avito.ru`). */
    fun siteName(): String

    /** Строит адрес страницы поиска [page] (с 1) по параметрам [criteria]. */
    fun buildUrl(criteria: SearchCriteria, page: Int = 1): String

    /** Разбирает HTML страницы выдачи в список объявлений. */
    suspend fun parse(html: String): List<Listing>

    /**
     * Отсеивает объявления, не подходящие под параметры [task]
     * (фильтры, которые площадка не умеет применять на своей стороне).
     */
    fun postFilter(listings: List<Listing>, task: SearchTask): List<Listing>
}
