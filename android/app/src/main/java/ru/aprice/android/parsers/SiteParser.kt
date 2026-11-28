package ru.aprice.android.parsers

import ru.aprice.android.data.Listing
import ru.aprice.android.data.SearchTask

/**
 * Парсер одной площадки объявлений (аналог парсеров desktop-версии).
 *
 * Конвейер: [buildUrl] -> загрузка HTML (через `HttpClient`) -> [parse] -> [postFilter].
 */
interface SiteParser {
    /** Строит адрес страницы поиска для [task]. */
    fun buildUrl(task: SearchTask): String

    /** Разбирает HTML страницы выдачи в список объявлений. */
    suspend fun parse(html: String): List<Listing>

    /**
     * Отсеивает объявления, не подходящие под параметры [task]
     * (фильтры, которые площадка не умеет применять на своей стороне).
     */
    fun postFilter(listings: List<Listing>, task: SearchTask): List<Listing>
}
