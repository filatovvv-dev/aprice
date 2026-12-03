package ru.aprice.android.parsers

/**
 * Парсер одной площадки объявлений (аналог парсеров desktop-версии).
 *
 * Конвейер: [buildUrl] -> загрузка HTML (OkHttp) -> [parse] -> [postFilter].
 * Реализован полностью только для Drom; у остальных площадок [parse] пока заглушка.
 */
interface SiteParser {
    /** Короткое имя площадки (`auto.ru`, `drom.ru`, `avito.ru`). */
    fun siteName(): String

    /** Строит адрес страницы поиска [page] (с 1) по параметрам [criteria]. */
    fun buildUrl(criteria: SearchCriteria, page: Int = 1): String

    /**
     * Разбирает HTML страницы выдачи в список объявлений. Карточки с недостающими полями не
     * теряются, а помечаются как «частичные» ([ParsedListing.isPartial]).
     */
    suspend fun parse(html: String, criteria: SearchCriteria): List<ParsedListing>

    /**
     * Отсеивает объявления, не подходящие под [criteria] (фильтры, которые площадка не умеет
     * применять на своей стороне). Возвращает новый список.
     */
    fun postFilter(listings: List<ParsedListing>, criteria: SearchCriteria): List<ParsedListing>
}
