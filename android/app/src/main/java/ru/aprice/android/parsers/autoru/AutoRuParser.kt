package ru.aprice.android.parsers.autoru

import java.util.logging.Logger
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
 * Парсер Auto.ru: [buildUrl] строит адрес, [parse] разбирает HTML выдачи по microdata
 * schema.org/Product (Jsoup), [postFilter] — общий пост-фильтр (`filterListings`).
 *
 * ## Адрес
 * `https://auto.ru/{регион}/cars/{марка}/{модель}/all/?year_from=&year_to=&transmission=..`
 * `&transmission=..&engine_group=..&page=N`. Повторяющиеся параметры добавляются через
 * `addQueryParameter`; пустые множества КПП/топлива параметров не дают. Slug — как на десктопе
 * (нижний регистр, пробел → `_`, например `land_rover`).
 *
 * ## Откуда берутся поля (реальная мобильная выдача, фикстура `auto_ru_focus_2021_2023.html`)
 * Карточка — `[data-seo="listing-item"]`; внутри неё Product-microdata (классы вида
 * `Name-AbCdE` содержат хэш, поэтому CSS-классы берутся по префиксу, а не точно):
 * ```html
 * <div data-seo="listing-item">
 *   <span itemscope itemtype="https://schema.org/Product">
 *     <meta itemprop="brand" content="FORD"><meta itemprop="color" content="белый">
 *     <meta itemprop="name" content="Ford Focus Active IV">
 *     <meta itemprop="productionDate" content="2021">
 *     <span itemprop="offers" itemscope itemtype="http://schema.org/Offer">
 *       <meta itemprop="price" content="1400000"><meta itemprop="priceCurrency" content="RUB">
 *       <meta itemprop="url" content="https://auto.ru/cars/used/sale/ford/focus/1160153705-f6300581/">
 *     </span>
 *   </span>
 *   <ul class="ListingItemVehicleInfo__techInfoList-AxXOI">
 *     <li>155&nbsp;245&nbsp;км</li><li>1.5&nbsp;AT</li><li>120&nbsp;л.с.,&nbsp;Дизель</li><li>Передний</li>
 *   </ul>
 *   <span class="MetroListPlace__regionName-…">Москва</span>
 * </div>
 * ```
 * - `url` — `meta[itemprop=url]` (абсолютный); `title` — `meta[itemprop=name]`;
 *   `year` — `meta[itemprop=productionDate]`; `price` — `meta[itemprop=price]` (если
 *   `priceCurrency` задана и не `RUB` — цена не берётся);
 * - пробег — элемент списка `ul[class*=ListingItemVehicleInfo__techInfoList]` вида `155 245 км`
 *   (regexp `^[\d\s]+км$`, nbsp → пробел);
 * - объём — элемент, начинающийся с десятичного числа (`1.5 AT` → 1.5);
 * - КПП и топливо ищутся по словам во **всех** элементах списка (порядок не важен): КПП —
 *   `AT`/`АКПП`/`автомат` → AT, `MT`/`МКПП`/`механика` → MT, `CVT`/`вариатор` → CVT,
 *   `AMT`/`робот` → ROBOT; топливо — `бензин`, `дизель`, `электро`, `гибрид`, `газ`;
 *   незнакомое слово → `null` (объявление не теряется);
 * - привод («Передний») и кузов в [ParsedListing] не хранятся;
 * - `city` — `[class*=MetroListPlace__regionName]`; `publishedAt` на выдаче Auto.ru нет → `null`;
 * - `section` — всегда [ListingSection.MAIN].
 *
 * Карточки без Product-microdata (реклама) пропускаются с записью в журнал.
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

    /** Разбирает HTML выдачи на `Dispatchers.Default`; [criteria] на разбор не влияет. */
    override suspend fun parse(html: String, criteria: SearchCriteria): List<ParsedListing> =
        withContext(Dispatchers.Default) { parseHtml(html) }

    override fun postFilter(listings: List<ParsedListing>, criteria: SearchCriteria): List<ParsedListing> =
        filterListings(listings, criteria)

    /** Синхронный разбор; одинаковый вход даёт одинаковый результат. */
    fun parseHtml(html: String): List<ParsedListing> {
        val doc = Jsoup.parse(html, BASE_URL)
        // Основной путь — карточки; если разметка карточек изменилась, берём сами Product
        val roots = doc.select("""[data-seo="listing-item"]""").ifEmpty { doc.select(PRODUCT) }
        return roots.mapNotNull { parseCard(it) }.distinctBy { it.url }
    }

    private fun parseCard(card: Element): ParsedListing? {
        val product = if (card.attr("itemtype") == PRODUCT_TYPE) card else card.selectFirst(PRODUCT)
        if (product == null) {
            LOG.info("auto.ru: карточка без microdata Product пропущена")
            return null
        }
        fun meta(name: String): String? =
            product.selectFirst("""meta[itemprop="$name"]""")?.attr("content")?.trim()?.takeIf { it.isNotEmpty() }

        val url = product.selectFirst("""meta[itemprop="url"]""")?.absUrl("content")?.takeIf { it.startsWith("http") }
            ?: card.selectFirst("a[href]")?.absUrl("href")?.takeIf { it.startsWith("http") }
        if (url == null) {
            LOG.info("auto.ru: карточка без ссылки пропущена")
            return null
        }
        val currency = meta("priceCurrency")
        val price = meta("price")?.substringBefore('.')?.toLongOrNull()
            ?.takeIf { currency == null || currency.equals("RUB", ignoreCase = true) }

        val items = card.selectFirst("""ul[class*="ListingItemVehicleInfo__techInfoList"]""")
            ?.select("li")?.map { it.text().replace('\u00a0', ' ').trim() }.orEmpty()
        val words = items.flatMap { it.lowercase().split(SEPARATORS).filter { w -> w.isNotEmpty() } }
        return ParsedListing(
            url = url,
            title = meta("name") ?: meta("brand").orEmpty(),
            price = price,
            year = meta("productionDate")?.toIntOrNull(),
            mileage = items.firstNotNullOfOrNull { MILEAGE.matchEntire(it)?.groupValues?.get(1)?.filter { c -> c.isDigit() }?.toIntOrNull() },
            transmission = words.firstNotNullOfOrNull { transmissionOf(it) },
            fuel = words.firstNotNullOfOrNull { fuelOf(it) },
            engineVolume = items.firstNotNullOfOrNull { VOLUME.find(it)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull() },
            city = card.selectFirst("""[class*="MetroListPlace__regionName"]""")?.text()?.trim()?.takeIf { it.isNotEmpty() },
            publishedAt = null,
            section = ListingSection.MAIN,
        )
    }

    private companion object {
        const val BASE_URL = "https://auto.ru/"
        const val PRODUCT_TYPE = "https://schema.org/Product"
        const val PRODUCT = """[itemtype="https://schema.org/Product"]"""
        val LOG: Logger = Logger.getLogger("AutoRuParser")
        val SEPARATORS = Regex("[\\s,]+")
        val MILEAGE = Regex("""([\d\s]+)\s*км""")
        val VOLUME = Regex("""^(\d+[.,]\d+)(?!\d)""")

        fun transmissionOf(word: String): Transmission? = when (word) {
            "at", "акпп", "автомат" -> Transmission.AT
            "mt", "мкпп", "механика" -> Transmission.MT
            "cvt", "вариатор" -> Transmission.CVT
            "amt", "робот" -> Transmission.ROBOT
            else -> null
        }

        fun fuelOf(word: String): Fuel? = when {
            word == "бензин" -> Fuel.GASOLINE
            word == "дизель" -> Fuel.DIESEL
            word == "электро" -> Fuel.ELECTRO
            word == "гибрид" -> Fuel.HYBRID
            word == "газ" -> Fuel.GAS
            else -> null
        }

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
