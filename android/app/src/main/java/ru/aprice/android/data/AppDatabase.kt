package ru.aprice.android.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * База данных приложения (Room), версия 1: только объявления ([Listing]) и задания ([SearchTask]).
 *
 * Справочник автомобилей (марки/модели/поколения/комплектации) здесь **не хранится**: он лежит
 * отдельным read-only файлом и читается через [ru.aprice.android.data.catalog.CatalogRepository].
 * Связь объявлений с каталогом выполняется в Kotlin (`associateBy`), а не в SQL.
 *
 * Схема экспортируется в `android/schemas` (параметр KSP `room.schemaLocation`);
 * файлы схем коммитятся в репозиторий и нужны для будущих миграций.
 */
@Database(
    entities = [
        Listing::class,
        SearchTask::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun searchTaskDao(): SearchTaskDao
    abstract fun listingDao(): ListingDao

    companion object {
        /** Имя файла базы данных. */
        const val NAME = "aprice.db"

        /** Создаёт экземпляр базы для [context] (вызывать один раз, например из Application). */
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME).build()
    }
}
