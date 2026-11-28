package ru.aprice.android.data

import androidx.room.TypeConverter

/**
 * Конвертеры Room для типов, которые SQLite не хранит напрямую:
 * списки строк (через запятую) и [TaskStatus] (по имени).
 */
class Converters {

    /** Список строк -> строка через запятую (пустой список -> пустая строка). */
    @TypeConverter
    fun fromStringList(value: List<String>): String = value.joinToString(SEPARATOR)

    /** Строка через запятую -> список строк (пустая строка -> пустой список). */
    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(SEPARATOR)

    /** [TaskStatus] -> имя константы. */
    @TypeConverter
    fun fromStatus(value: TaskStatus): String = value.name

    /** Имя константы -> [TaskStatus]. */
    @TypeConverter
    fun toStatus(value: String): TaskStatus = TaskStatus.valueOf(value)

    private companion object {
        const val SEPARATOR = ","
    }
}
