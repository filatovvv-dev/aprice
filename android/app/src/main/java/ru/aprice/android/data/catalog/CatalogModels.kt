package ru.aprice.android.data.catalog

/*
 * Модели справочника. Это обычные data-классы, а НЕ Room-сущности: справочник читается из
 * отдельного read-only файла `aprice.db`, который собирает desktop-Builder.
 * Поля повторяют колонки таблиц Builder (схема v2).
 */

/** Марка (таблица `manufacturers`). */
data class CatalogManufacturer(val id: Long, val name: String)

/** Модель (таблица `models`). */
data class CatalogModel(val id: Long, val manufacturerId: Long, val name: String)

/**
 * Поколение (таблица `generations`).
 *
 * @property yearFrom год начала выпуска (`null` — неизвестен).
 * @property yearTo год окончания выпуска (`null` — выпускается до сих пор).
 */
data class CatalogGeneration(
    val id: Long,
    val modelId: Long,
    val name: String,
    val yearFrom: Int?,
    val yearTo: Int?,
)

/**
 * Конфигурация поколения (таблица `configurations`): пара «КПП + топливо» с диапазонами
 * объёма двигателя и мощности. Любое поле, кроме ключей, может быть `null`.
 *
 * @property transmission КПП: МКПП, АКПП, Вариатор, Робот, DSG.
 * @property fuelType топливо: Бензин, Дизель, Гибрид, Электро.
 * @property engineVolumeFrom объём двигателя от, л.
 * @property engineVolumeTo объём двигателя до, л.
 * @property powerFrom мощность от, л.с.
 * @property powerTo мощность до, л.с.
 */
data class CatalogConfiguration(
    val id: Long,
    val generationId: Long,
    val transmission: String?,
    val fuelType: String?,
    val engineVolumeFrom: Double?,
    val engineVolumeTo: Double?,
    val powerFrom: Int?,
    val powerTo: Int?,
)
