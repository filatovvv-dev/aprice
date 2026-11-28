package ru.aprice.android.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Доступ к маркам справочника. */
@Dao
interface ManufacturerDao {
    /** Все марки по алфавиту (обновляется при изменении таблицы). */
    @Query("SELECT * FROM manufacturers ORDER BY name")
    fun observeAll(): Flow<List<Manufacturer>>

    /** Добавляет или заменяет марки. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Manufacturer>)
}

/** Доступ к моделям справочника. */
@Dao
interface ModelDao {
    /** Модели марки [manufacturerId] по алфавиту. */
    @Query("SELECT * FROM models WHERE manufacturerId = :manufacturerId ORDER BY name")
    fun observeByManufacturer(manufacturerId: Long): Flow<List<Model>>

    /** Добавляет или заменяет модели. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Model>)
}

/** Доступ к поколениям справочника. */
@Dao
interface GenerationDao {
    /** Поколения модели [modelId] по году начала выпуска. */
    @Query("SELECT * FROM generations WHERE modelId = :modelId ORDER BY yearFrom")
    fun observeByModel(modelId: Long): Flow<List<Generation>>

    /** Добавляет или заменяет поколения. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Generation>)
}

/** Доступ к комплектациям справочника. */
@Dao
interface ConfigurationDao {
    /** Комплектации поколения [generationId] по названию. */
    @Query("SELECT * FROM configurations WHERE generationId = :generationId ORDER BY name")
    fun observeByGeneration(generationId: Long): Flow<List<Configuration>>

    /** Добавляет или заменяет комплектации. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Configuration>)
}

/** Доступ к заданиям на оценку. */
@Dao
interface SearchTaskDao {
    /** Все задания, новые сверху. */
    @Query("SELECT * FROM search_tasks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SearchTask>>

    /** Сохраняет задание и возвращает его id. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: SearchTask): Long
}

/** Доступ к собранным объявлениям. */
@Dao
interface ListingDao {
    /** Объявления задания [taskId] по возрастанию цены. */
    @Query("SELECT * FROM listings WHERE taskId = :taskId ORDER BY price")
    fun observeByTask(taskId: Long): Flow<List<Listing>>

    /** Сохраняет объявления. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Listing>)
}
