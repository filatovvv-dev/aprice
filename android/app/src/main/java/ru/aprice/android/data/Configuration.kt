package ru.aprice.android.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Комплектация (конфигурация) поколения, принадлежит [Generation].
 *
 * @property id первичный ключ.
 * @property generationId внешний ключ на поколение (каскадное удаление).
 * @property name название комплектации.
 * @property bodyType тип кузова.
 * @property engine описание двигателя.
 * @property transmission коробка передач.
 * @property drive привод.
 */
@Entity(
    tableName = "configurations",
    foreignKeys = [
        ForeignKey(
            entity = Generation::class,
            parentColumns = ["id"],
            childColumns = ["generationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("generationId")],
)
data class Configuration(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val generationId: Long,
    val name: String,
    val bodyType: String? = null,
    val engine: String? = null,
    val transmission: String? = null,
    val drive: String? = null,
)
