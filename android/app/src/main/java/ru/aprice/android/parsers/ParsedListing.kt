package ru.aprice.android.parsers

import java.time.Instant
import ru.aprice.android.data.Listing

/** Раздел страницы выдачи, в котором найдена карточка. */
enum class ListingSection {
    /** Основная выдача по запрошенному региону. */
    MAIN,

    /** «Объявления в ближайших городах». */
    NEARBY,

    /** «Под заказ» (авто из-за рубежа, например из Китая). */
    PREORDER,
}

/**
 * Объявление, разобранное с HTML выдачи. В отличие от Room-сущности [Listing] допускает
 * отсутствие любого поля — такое объявление не теряется, а считается «частичным»
 * ([isPartial]); решать, годится ли оно, должен пост-фильтр.
 *
 * @property url абсолютная ссылка на объявление (единственное обязательное поле).
 * @property title заголовок карточки.
 * @property price цена, ₽.
 * @property year год выпуска.
 * @property mileage пробег, км.
 * @property transmission коробка передач.
 * @property fuel вид топлива.
 * @property engineVolume объём двигателя, л.
 * @property city город (для «Китай → Красноярск» — пункт назначения, без расстояния).
 * @property publishedAt время публикации (точность — до дня, если сайт показывает только дату).
 * @property section раздел страницы, из которого взята карточка.
 */
data class ParsedListing(
    val url: String,
    val title: String,
    val price: Long? = null,
    val year: Int? = null,
    val mileage: Int? = null,
    val transmission: Transmission? = null,
    val fuel: Fuel? = null,
    val engineVolume: Double? = null,
    val city: String? = null,
    val publishedAt: Instant? = null,
    val section: ListingSection = ListingSection.MAIN,
) {
    /** Имена ключевых полей, которых в карточке не нашлось. */
    val missingFields: Set<String>
        get() = buildSet {
            if (price == null) add("price")
            if (year == null) add("year")
            if (mileage == null) add("mileage")
            if (transmission == null) add("transmission")
            if (fuel == null) add("fuel")
            if (engineVolume == null) add("engineVolume")
        }

    /** «Частичное» объявление: хотя бы одно ключевое поле не найдено. */
    val isPartial: Boolean get() = missingFields.isNotEmpty()

    /**
     * Преобразует в Room-сущность; `null`, если нет цены (в [Listing] она обязательна).
     * КПП и топливо сохраняются именем enum (`AT`, `GASOLINE`).
     */
    fun toListing(taskId: Long, site: String, parsedAt: Instant): Listing? {
        val p = price ?: return null
        return Listing(
            taskId = taskId,
            site = site,
            url = url,
            title = title,
            price = p,
            year = year,
            mileage = mileage,
            transmission = transmission?.name,
            fuel = fuel?.name,
            engineVolume = engineVolume,
            city = city,
            publishedAt = publishedAt?.toEpochMilli(),
            parsedAt = parsedAt.toEpochMilli(),
        )
    }
}
