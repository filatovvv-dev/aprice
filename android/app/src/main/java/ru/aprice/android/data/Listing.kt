package ru.aprice.android.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Объявление, собранное на площадке в рамках [SearchTask].
 *
 * @property id первичный ключ.
 * @property taskId внешний ключ на задание (каскадное удаление).
 * @property site код площадки (auto.ru, drom, avito...).
 * @property url ссылка на объявление.
 * @property title заголовок объявления.
 * @property price цена, ₽.
 * @property year год выпуска.
 * @property mileage пробег, км.
 * @property transmission коробка передач.
 * @property fuel вид топлива.
 * @property engineVolume объём двигателя, л.
 * @property city город.
 * @property publishedAt время публикации, Unix-время в мс (`null` — неизвестно).
 * @property parsedAt время сбора объявления, Unix-время в мс.
 */
@Entity(
    tableName = "listings",
    foreignKeys = [
        ForeignKey(
            entity = SearchTask::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class Listing(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val site: String,
    val url: String,
    val title: String,
    val price: Long,
    val year: Int? = null,
    val mileage: Int? = null,
    val transmission: String? = null,
    val fuel: String? = null,
    val engineVolume: Double? = null,
    val city: String? = null,
    val publishedAt: Long? = null,
    val parsedAt: Long,
)
