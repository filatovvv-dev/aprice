package ru.aprice.android.parsers

/**
 * Пост-фильтр объявлений по [criteria]. Возвращает новый список, вход не меняет.
 *
 * Условие проверяется, только если оно задано в [criteria]. Если условие задано, а нужного поля
 * у объявления нет (`null`), объявление отбрасывается — проверить его нельзя:
 * - год: `yearFrom <= year <= yearTo`;
 * - КПП / топливо: значение должно входить в непустое множество;
 * - цена: `priceMin <= price <= priceMax`.
 */
fun filterListings(listings: List<ParsedListing>, criteria: SearchCriteria): List<ParsedListing> =
    listings.filter { matches(it, criteria) }

private fun matches(l: ParsedListing, c: SearchCriteria): Boolean {
    if (c.yearFrom != null || c.yearTo != null) {
        val year = l.year ?: return false
        if (c.yearFrom != null && year < c.yearFrom) return false
        if (c.yearTo != null && year > c.yearTo) return false
    }
    if (c.transmissions.isNotEmpty() && l.transmission !in c.transmissions) return false
    if (c.fuels.isNotEmpty() && l.fuel !in c.fuels) return false
    if (c.priceMin != null || c.priceMax != null) {
        val price = l.price ?: return false
        if (c.priceMin != null && price < c.priceMin) return false
        if (c.priceMax != null && price > c.priceMax) return false
    }
    return true
}
