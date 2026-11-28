package ru.aprice.android.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * База данных приложения (Room), версия 1.
 *
 * Схема экспортируется в `android/schemas` (параметр KSP `room.schemaLocation`);
 * файлы схем коммитятся в репозиторий и нужны для будущих миграций.
 */
@Database(
    entities = [
        Manufacturer::class,
        Model::class,
        Generation::class,
        Configuration::class,
        Listing::class,
        SearchTask::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun manufacturerDao(): ManufacturerDao
    abstract fun modelDao(): ModelDao
    abstract fun generationDao(): GenerationDao
    abstract fun configurationDao(): ConfigurationDao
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
