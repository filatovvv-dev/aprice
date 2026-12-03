package ru.aprice.android.parsers.drom

import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import ru.aprice.android.parsers.Fuel
import ru.aprice.android.parsers.ListingSection
import ru.aprice.android.parsers.ParsedListing
import ru.aprice.android.parsers.SearchCriteria
import ru.aprice.android.parsers.SiteParser
import ru.aprice.android.parsers.Transmission
import ru.aprice.android.parsers.filterListings
import ru.aprice.android.parsers.slug

/**
 * Парсер Drom.ru: [buildUrl] строит адрес, [parse] разбирает HTML выдачи (Jsoup), [postFilter]
 * отсеивает лишнее по КПП/топливу/году/цене.
 *
 * ## Откуда берётся каждое поле карточки
 * Карточка — `div[data-ftid="bulls-list_bull"]` (мобильная выдача, `auto.drom.ru`). Пример
 * (вырезаны стили и картинки; реальный фрагмент из `drom_search_focus_2021_2023.html`):
 * ```html
 * <div data-ftid="bulls-list_bull">
 *   <a href="https://auto.drom.ru/moscow/ford/focus/178334269.html" data-ftid="bull_title">
 *     <h3>Ford Focus, 2022</h3></a>
 *   <div data-ftid="bull_subtitle">1.5 EcoBoost AT ST Line</div>
 *   <span data-ftid="bull_price">2 700 000 </span>&#x20bd;
 *   <div data-ftid="component_inline-bull-description">
 *     <span data-ftid="bull_description-item">1.5 л (177 л.с.),</span>
 *     <span data-ftid="bull_description-item">бензин,</span>
 *     <span data-ftid="bull_description-item">АКПП,</span>
 *     <span data-ftid="bull_description-item">передний,</span>
 *     <span data-ftid="bull_description-item">53 000 км</span></div>
 *   <span data-ftid="bull_location">Москва</span>
 *   <span data-ftid="bull_date">12 ноября</span>
 * </div>
 * ```
 * - `url` — `href` у `a[data-ftid=bull_title]` (абсолютный; запасной вариант — первая ссылка на `*.html`);
 *   карточка без ссылки пропускается;
 * - `title` — текст `h3` внутри заголовка (`Ford Focus, 2022`);
 * - `year` — четыре цифры в конце заголовка после запятой;
 * - `price` — цифры из `[data-ftid=bull_price]` (`2 700 000` → 2700000);
 * - `mileage` — элемент описания вида `53 000 км`;
 * - `engineVolume` — элемент описания, начинающийся с `1.5 л`;
 * - `fuel` — элемент `бензин`/`дизель`/`гибрид`/`электро`/`газ…`;
 * - `transmission` — `МКПП`/`механика`, `АКПП`/`автомат`, `вариатор`, `робот`;
 * - `city` — `[data-ftid=bull_location]` без «(≈ 1 050 км)»; для «Китай → Красноярск» — после стрелки;
 * - `publishedAt` — `[data-ftid=bull_date]`: `12 ноября`, `23 часа назад`, `сегодня`, `вчера`
 *   (см. [parseDromDate]);
 * - `section` — по предку `bulletin-list_nearby` / `bulletin-list_preorder` (иначе основная выдача).
 *
 * ## Адрес
 * Формат: `https://auto.drom.ru/[region77/]{марка}/{модель}/{топливо}/[page2/]`
 * `?minyear=&maxyear=&transmission[]=..`. Топливо — сегмент пути (`benzin`/`dizel`/`electro`/`all`),
 * пагинация — сегмент `page{N}/` (на десктопе `?page=N` у Drom не работает).
 *
 * Регион: slug `moskva` у Drom даёт 404 (см. desktop `_region_segment`), поэтому `moskva`
 * переводится в код `region77`, числовой регион — в `region{N}`, прочее — вся Россия.
 *
 * @param clock источник «сейчас» для относительных дат (в тестах — фиксированный).
 */
class DromParser(private val clock: Clock = Clock.systemUTC()) : SiteParser {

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

    /**
     * Разбирает HTML выдачи. [criteria] сейчас не влияет на разбор (фильтрация — в [postFilter]).
     * Выполняется на `Dispatchers.Default`.
     */
    override suspend fun parse(html: String, criteria: SearchCriteria): List<ParsedListing> =
        withContext(Dispatchers.Default) { parseHtml(html) }

    override fun postFilter(listings: List<ParsedListing>, criteria: SearchCriteria): List<ParsedListing> =
        filterListings(listings, criteria)

    /** Синхронный разбор HTML выдачи; одинаковый вход и [clock] дают одинаковый результат. */
    fun parseHtml(html: String): List<ParsedListing> {
        val now = clock.instant()
        return Jsoup.parse(html, BASE_URL)
            .select("""[data-ftid="bulls-list_bull"]""")
            .mapNotNull { parseCard(it, now) }
            .distinctBy { it.url }
    }

    private fun parseCard(card: Element, now: java.time.Instant): ParsedListing? {
        val anchor = card.selectFirst("""a[data-ftid="bull_title"]""") ?: card.selectFirst("a[href\$=.html]")
        val url = anchor?.absUrl("href")?.takeIf { it.isNotBlank() } ?: return null
        val title = (card.selectFirst("""[data-ftid="bull_title"] h3""") ?: anchor).text().trim()
        val items = card.select("""[data-ftid="bull_description-item"]""")
            .map { it.text().trim().trimEnd(',').trim().lowercase() }
        val section = when {
            card.parents().any { it.attr("data-ftid") == "bulletin-list_nearby" } -> ListingSection.NEARBY
            card.parents().any { it.attr("data-ftid") == "bulletin-list_preorder" } -> ListingSection.PREORDER
            else -> ListingSection.MAIN
        }
        return ParsedListing(
            url = url,
            title = title,
            price = card.selectFirst("""[data-ftid="bull_price"]""")?.text()?.let { parsePrice(it) },
            year = YEAR_IN_TITLE.find(title)?.groupValues?.get(1)?.toInt(),
            mileage = items.firstNotNullOfOrNull { MILEAGE.matchEntire(it)?.groupValues?.get(1)?.let { digitsToInt(it) } },
            transmission = items.firstNotNullOfOrNull { transmissionOf(it) },
            fuel = items.firstNotNullOfOrNull { fuelOf(it) },
            engineVolume = items.firstNotNullOfOrNull { VOLUME.find(it)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull() },
            city = card.selectFirst("""[data-ftid="bull_location"]""")?.text()?.let { cleanCity(it) },
            publishedAt = card.selectFirst("""[data-ftid="bull_date"]""")?.text()?.let { parseDromDate(it, now) },
            section = section,
        )
    }

    private companion object {
        const val BASE_URL = "https://auto.drom.ru/"
        val YEAR_IN_TITLE = Regex(""",\s*(\d{4})\s*$""")
        val MILEAGE = Regex("""([\d\s\u00a0\u202f]+)\s*км""")
        val VOLUME = Regex("""^(\d+(?:[.,]\d+)?)\s*л(?![\p{L}])""")
        val DISTANCE = Regex("""\s*\(≈[^)]*\)""")

        fun digitsToInt(text: String): Int? = text.filter { it.isDigit() }.toIntOrNull()

        fun parsePrice(text: String): Long? = text.filter { it.isDigit() }.toLongOrNull()

        fun cleanCity(text: String): String? =
            text.replace(DISTANCE, "").substringAfterLast('→').trim().takeIf { it.isNotEmpty() }

        fun fuelOf(item: String): Fuel? = when {
            item == "бензин" -> Fuel.GASOLINE
            item == "дизель" -> Fuel.DIESEL
            item == "электро" -> Fuel.ELECTRO
            item == "гибрид" -> Fuel.HYBRID
            item.startsWith("газ") -> Fuel.GAS
            else -> null
        }

        fun transmissionOf(item: String): Transmission? = when (item) {
            "мкпп", "механика" -> Transmission.MT
            "акпп", "автомат" -> Transmission.AT
            "вариатор" -> Transmission.CVT
            "робот" -> Transmission.ROBOT
            else -> null
        }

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
