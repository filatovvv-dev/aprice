package ru.aprice.android.stats

/**
 * Пять статистик цен: минимум, максимум, среднее, медиана и усечённое среднее.
 *
 * Логика совпадает с desktop-версией (`client/stats.py`). Все функции возвращают `null`
 * для пустого списка и не изменяют переданный список. Фильтрация некорректных цен
 * (например, ≤ 0) — задача вызывающего кода: сюда приходят уже проверенные значения.
 */
object StatsCalculator {

    /** Доля элементов, отбрасываемая с каждого конца при усечённом среднем (10 %). */
    const val TRIM_ALPHA: Double = 0.10

    /** Если значений меньше, оценку считают неточной (усечение при этом не выполняется). */
    const val MIN_RELIABLE_COUNT: Int = 10

    /** Минимум; `null` для пустого списка. */
    fun min(values: List<Long>): Double? =
        if (values.isEmpty()) null else values.min().toDouble()

    /** Максимум; `null` для пустого списка. */
    fun max(values: List<Long>): Double? =
        if (values.isEmpty()) null else values.max().toDouble()

    /** Среднее арифметическое; `null` для пустого списка. */
    fun mean(values: List<Long>): Double? =
        if (values.isEmpty()) null else averageOf(values)

    /**
     * Медиана: средний элемент отсортированного списка, а при чётном числе элементов —
     * среднее двух средних; `null` для пустого списка.
     */
    fun median(values: List<Long>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[middle].toDouble()
        } else {
            (sorted[middle - 1].toDouble() + sorted[middle].toDouble()) / 2.0
        }
    }

    /**
     * Усечённое среднее: из отсортированного списка отбрасывается `k = floor(N * 0.10)`
     * элементов с каждого конца, затем считается среднее оставшихся.
     *
     * При `N < 10` получается `k = 0`, то есть результат равен обычному среднему.
     * `null` для пустого списка.
     */
    fun trimmedMean(values: List<Long>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val trim = (sorted.size * TRIM_ALPHA).toInt()
        // Защита: при TRIM_ALPHA = 0.10 условие невозможно для N > 0
        if (trim * 2 >= sorted.size) return null
        return averageOf(sorted.subList(trim, sorted.size - trim))
    }

    /** Среднее без переполнения [Long]: сумма накапливается в [Double]. */
    private fun averageOf(values: List<Long>): Double {
        var sum = 0.0
        for (value in values) sum += value.toDouble()
        return sum / values.size
    }
}
