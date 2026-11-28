package ru.aprice.android.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Модель автомобиля, принадлежит [Manufacturer].
 *
 * @property id первичный ключ.
 * @property manufacturerId внешний ключ на марку (каскадное удаление).
 * @property name название модели, например «X5».
 */
@Entity(
    tableName = "models",
    foreignKeys = [
        ForeignKey(
            entity = Manufacturer::class,
            parentColumns = ["id"],
            childColumns = ["manufacturerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("manufacturerId")],
)
data class Model(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val manufacturerId: Long,
    val name: String,
)
