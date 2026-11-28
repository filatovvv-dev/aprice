package ru.aprice.android.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Марка автомобиля из справочника (аналог таблицы `manufacturers` desktop-версии).
 *
 * @property id первичный ключ.
 * @property name название марки, например «BMW».
 */
@Entity(tableName = "manufacturers")
data class Manufacturer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)
