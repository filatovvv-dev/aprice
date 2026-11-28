package ru.aprice.android.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Поколение модели, принадлежит [Model].
 *
 * @property id первичный ключ.
 * @property modelId внешний ключ на модель (каскадное удаление).
 * @property name название поколения, например «G05».
 * @property yearFrom год начала выпуска (`null` — неизвестен).
 * @property yearTo год окончания выпуска (`null` — выпускается до сих пор).
 */
@Entity(
    tableName = "generations",
    foreignKeys = [
        ForeignKey(
            entity = Model::class,
            parentColumns = ["id"],
            childColumns = ["modelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("modelId")],
)
data class Generation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelId: Long,
    val name: String,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
)
