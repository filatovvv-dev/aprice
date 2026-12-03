package ru.aprice.android.parsers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ListingFilterTest {
    private fun l(
        id: Int,
        year: Int? = 2022,
        tr: Transmission? = Transmission.AT,
        fuel: Fuel? = Fuel.GASOLINE,
        price: Long? = 1_000_000,
    ) = ParsedListing(url = "https://x/$id.html", title = "t$id", price = price, year = year, transmission = tr, fuel = fuel)

    private val empty = SearchCriteria("", "")
    private fun ids(list: List<ParsedListing>) = list.map { it.title }

    @Test
    fun yearFilter() {
        val all = listOf(l(1, year = 2019), l(2, year = 2020), l(3, year = 2022), l(4, year = 2024), l(5, year = null))
        val c = empty.copy(yearFrom = 2020, yearTo = 2022)
        assertEquals(listOf("t2", "t3"), ids(filterListings(all, c)))
        assertEquals(listOf("t2", "t3", "t4"), ids(filterListings(all, empty.copy(yearFrom = 2020))))
        assertEquals(listOf("t1", "t2", "t3"), ids(filterListings(all, empty.copy(yearTo = 2022))))
    }

    @Test
    fun transmissionFilterDropsOthersAndNull() {
        val all = listOf(l(1, tr = Transmission.AT), l(2, tr = Transmission.MT), l(3, tr = null), l(4, tr = Transmission.ROBOT))
        assertEquals(listOf("t1"), ids(filterListings(all, empty.copy(transmissions = setOf(Transmission.AT)))))
        assertEquals(listOf("t1", "t4"), ids(filterListings(all, empty.copy(transmissions = setOf(Transmission.AT, Transmission.ROBOT)))))
    }

    @Test
    fun fuelFilterDropsOthersAndNull() {
        val all = listOf(l(1, fuel = Fuel.GASOLINE), l(2, fuel = Fuel.DIESEL), l(3, fuel = null), l(4, fuel = Fuel.HYBRID))
        assertEquals(listOf("t1"), ids(filterListings(all, empty.copy(fuels = setOf(Fuel.GASOLINE)))))
    }

    @Test
    fun priceFilterDropsCheapExpensiveAndNull() {
        val all = listOf(l(1, price = 100_000), l(2, price = 500_000), l(3, price = 3_000_000), l(4, price = 3_000_001), l(5, price = null))
        val c = empty.copy(priceMin = 500_000, priceMax = 3_000_000)
        assertEquals(listOf("t2", "t3"), ids(filterListings(all, c)))
    }

    @Test
    fun emptyCriteriaKeepsEverythingEvenPartial() {
        val all = listOf(l(1), l(2, year = null, tr = null, fuel = null, price = null))
        assertEquals(all, filterListings(all, empty))
    }

    @Test
    fun doesNotMutateInput() {
        val all = mutableListOf(l(1, year = 2010), l(2))
        val copy = all.toList()
        val out = filterListings(all, empty.copy(yearFrom = 2020))
        assertEquals(copy, all)
        assertEquals(1, out.size)
    }

    @Test
    fun combinedFilters() {
        val all = listOf(l(1), l(2, tr = Transmission.MT), l(3, fuel = Fuel.DIESEL), l(4, year = 2018), l(5, price = 9_000_000))
        val c = SearchCriteria(
            "Ford", "Focus", 2021, 2023, setOf(Transmission.AT), setOf(Fuel.GASOLINE), 500_000, 3_000_000,
        )
        assertEquals(listOf("t1"), ids(filterListings(all, c)))
    }
}
