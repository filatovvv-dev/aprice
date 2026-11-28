package ru.aprice.android.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Тесты пяти метрик [StatsCalculator], включая крайние случаи (пустой список, N < 10). */
class StatsCalculatorTest {

    private val delta = 1e-9

    private fun assertValue(expected: Double, actual: Double?) {
        assertNotNull(actual)
        assertEquals(expected, actual!!, delta)
    }

    // ---- пустой список --------------------------------------------------

    @Test
    fun emptyList_allMetricsAreNull() {
        val empty = emptyList<Long>()
        assertNull(StatsCalculator.min(empty))
        assertNull(StatsCalculator.max(empty))
        assertNull(StatsCalculator.mean(empty))
        assertNull(StatsCalculator.median(empty))
        assertNull(StatsCalculator.trimmedMean(empty))
    }

    // ---- один элемент ---------------------------------------------------

    @Test
    fun singleValue_allMetricsEqualTheValue() {
        val one = listOf(1_500_000L)
        assertValue(1_500_000.0, StatsCalculator.min(one))
        assertValue(1_500_000.0, StatsCalculator.max(one))
        assertValue(1_500_000.0, StatsCalculator.mean(one))
        assertValue(1_500_000.0, StatsCalculator.median(one))
        assertValue(1_500_000.0, StatsCalculator.trimmedMean(one))
    }

    // ---- min / max / mean -----------------------------------------------

    @Test
    fun minAndMax_workOnUnsortedInput() {
        val values = listOf(500L, 100L, 900L, 300L)
        assertValue(100.0, StatsCalculator.min(values))
        assertValue(900.0, StatsCalculator.max(values))
    }

    @Test
    fun mean_isArithmeticAverage() {
        assertValue(250.0, StatsCalculator.mean(listOf(100L, 200L, 300L, 400L)))
    }

    @Test
    fun mean_doesNotOverflowOnHugeValues() {
        val huge = listOf(Long.MAX_VALUE, Long.MAX_VALUE)
        assertValue(Long.MAX_VALUE.toDouble(), StatsCalculator.mean(huge))
    }

    // ---- медиана --------------------------------------------------------

    @Test
    fun median_oddCount_isMiddleElement() {
        assertValue(300.0, StatsCalculator.median(listOf(500L, 100L, 300L)))
    }

    @Test
    fun median_evenCount_isMeanOfTwoMiddle() {
        assertValue(250.0, StatsCalculator.median(listOf(400L, 100L, 300L, 200L)))
    }

    // ---- усечённое среднее ----------------------------------------------

    @Test
    fun trimmedMean_lessThanTenValues_equalsPlainMean() {
        // N = 9 -> k = floor(0.9) = 0: отбрасывать нечего, даже выброс остаётся
        val values = listOf(100L, 100L, 100L, 100L, 100L, 100L, 100L, 100L, 1_000L)
        assertValue(StatsCalculator.mean(values)!!, StatsCalculator.trimmedMean(values))
        assertValue(200.0, StatsCalculator.trimmedMean(values))
    }

    @Test
    fun trimmedMean_tenValues_dropsOneFromEachEnd() {
        // N = 10 -> k = 1: отбрасываются 1 и 1000, остаются 2..9 (среднее 5.5)
        val values = (1L..9L).toList() + 1_000L
        assertValue(5.5, StatsCalculator.trimmedMean(values.shuffled()))
    }

    @Test
    fun trimmedMean_twentyValues_dropsTwoFromEachEnd() {
        // N = 20 -> k = 2: остаются 3..18, среднее (3 + 18) / 2 = 10.5
        val values = (1L..20L).toList()
        assertValue(10.5, StatsCalculator.trimmedMean(values))
    }

    @Test
    fun trimmedMean_isRobustToOutliers() {
        val values = listOf(100L, 100L, 100L, 100L, 100L, 100L, 100L, 100L, 1L, 1_000_000L)
        assertValue(100.0, StatsCalculator.trimmedMean(values))
    }

    // ---- общие свойства -------------------------------------------------

    @Test
    fun inputListIsNotMutated() {
        val values = listOf(3L, 1L, 2L)
        StatsCalculator.median(values)
        StatsCalculator.trimmedMean(values)
        assertEquals(listOf(3L, 1L, 2L), values)
    }

    @Test
    fun allEqualValues_giveSameResultForEveryMetric() {
        val values = List(12) { 777L }
        assertValue(777.0, StatsCalculator.min(values))
        assertValue(777.0, StatsCalculator.max(values))
        assertValue(777.0, StatsCalculator.mean(values))
        assertValue(777.0, StatsCalculator.median(values))
        assertValue(777.0, StatsCalculator.trimmedMean(values))
    }
}
