package ru.aprice.android.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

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
