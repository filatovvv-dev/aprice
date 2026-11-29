package ru.aprice.android.data.catalog

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Доступ к справочнику автомобилей — отдельному **read-only** SQLite-файлу `aprice.db`
 * (его собирает desktop-Builder; в основную Room-БД он не импортируется).
 *
 * Файл открывается через [SQLiteDatabase.openDatabase] в режиме `OPEN_READONLY`. `Room.createFromFile`
 * не используется: он не переоткрывает базу после замены файла, а [reopen] — умеет.
 *
 * Если файла нет, он повреждён или не открывается, [isLoaded] равен `false`, а все методы
 * возвращают пустые списки; исключения наружу не выходят.
 *
 * Потокобезопасность: открытие, закрытие и запросы выполняются под одной блокировкой, поэтому
 * [reopen] дожидается идущего запроса и никто не читает уже закрытую базу.
 *
 * @param databaseFile путь к `aprice.db` (в приложении — `filesDir/catalog/aprice.db`, см. [catalogFile]).
 * @param ioDispatcher диспетчер для запросов (по умолчанию [Dispatchers.IO]).
 */
class CatalogRepository(
    private val databaseFile: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Any()
    private var database: SQLiteDatabase? = null

    /**
     * `true`, если файл каталога существует и открывается. Вызов может открыть файл
     * (небольшая операция ввода-вывода), поэтому в цикле отрисовки его лучше не использовать.
     */
    val isLoaded: Boolean
        get() = synchronized(lock) { openLocked() != null }

    /** Все марки по алфавиту; пустой список, если каталог не загружен. */
    suspend fun getManufacturers(): List<CatalogManufacturer> = query(
        sql = "SELECT id, name FROM manufacturers ORDER BY name COLLATE NOCASE, id",
        args = emptyArray(),
    ) { CatalogManufacturer(id = it.getLong(0), name = it.getString(1)) }

    /** Модели марки [manufacturerId] по алфавиту. */
    suspend fun getModels(manufacturerId: Long): List<CatalogModel> = query(
        sql = "SELECT id, manufacturer_id, name FROM models " +
            "WHERE manufacturer_id = ? ORDER BY name COLLATE NOCASE, id",
        args = arrayOf(manufacturerId.toString()),
    ) { CatalogModel(id = it.getLong(0), manufacturerId = it.getLong(1), name = it.getString(2)) }

    /** Поколения модели [modelId]: от старых к новым (поколения без года — в конце). */
    suspend fun getGenerations(modelId: Long): List<CatalogGeneration> = query(
        sql = "SELECT id, model_id, name, year_from, year_to FROM generations " +
            "WHERE model_id = ? ORDER BY year_from IS NULL, year_from, name COLLATE NOCASE, id",
        args = arrayOf(modelId.toString()),
    ) {
        CatalogGeneration(
            id = it.getLong(0),
            modelId = it.getLong(1),
            name = it.getString(2),
            yearFrom = it.getIntOrNull(3),
            yearTo = it.getIntOrNull(4),
        )
    }

    /** Конфигурации поколения [generationId] (КПП, топливо, объём, мощность). */
    suspend fun getConfigurations(generationId: Long): List<CatalogConfiguration> = query(
        sql = "SELECT id, generation_id, transmission, fuel_type, engine_volume_from, " +
            "engine_volume_to, power_from, power_to FROM configurations " +
            "WHERE generation_id = ? ORDER BY transmission, fuel_type, id",
        args = arrayOf(generationId.toString()),
    ) {
        CatalogConfiguration(
            id = it.getLong(0),
            generationId = it.getLong(1),
            transmission = it.getStringOrNull(2),
            fuelType = it.getStringOrNull(3),
            engineVolumeFrom = it.getDoubleOrNull(4),
            engineVolumeTo = it.getDoubleOrNull(5),
            powerFrom = it.getIntOrNull(6),
            powerTo = it.getIntOrNull(7),
        )
    }

    /** Закрывает соединение (например, перед заменой файла). Повторный вызов безопасен. */
    fun close() {
        synchronized(lock) { closeLocked() }
    }

    /**
     * Закрывает старое соединение и открывает файл заново — вызывается после замены файла
     * каталога.
     *
     * @return `true`, если новый файл успешно открыт.
     */
    fun reopen(): Boolean = synchronized(lock) {
        closeLocked()
        openLocked() != null
    }

    // ------------------------------------------------------------------ внутреннее

    private suspend fun <T> query(
        sql: String,
        args: Array<String>,
        map: (Cursor) -> T,
    ): List<T> = withContext(ioDispatcher) {
        synchronized(lock) {
            val db = openLocked() ?: return@synchronized emptyList()
            try {
                db.rawQuery(sql, args).use { cursor ->
                    val rows = ArrayList<T>(cursor.count)
                    while (cursor.moveToNext()) rows.add(map(cursor))
                    rows
                }
            } catch (e: SQLiteException) {
                // Файл открылся, но это не справочник (нет таблиц/колонок) — как «каталога нет».
                closeLocked()
                emptyList()
            }
        }
    }

    /** Возвращает открытое соединение, при необходимости открывая файл. Вызывать под [lock]. */
    private fun openLocked(): SQLiteDatabase? {
        database?.let { if (it.isOpen) return it }
        database = null
        if (!databaseFile.isFile) return null
        return try {
            SQLiteDatabase.openDatabase(databaseFile.path, null, SQLiteDatabase.OPEN_READONLY)
        } catch (e: SQLiteException) {
            null
        }.also { database = it }
    }

    private fun closeLocked() {
        try {
            database?.close()
        } catch (e: SQLiteException) {
            // закрываем «молча»: нам важно только, чтобы ссылка была сброшена
        }
        database = null
    }

    companion object {
        /** Каталог внутри `filesDir`, где лежит справочник. */
        const val CATALOG_DIR = "catalog"

        /** Имя файла справочника. */
        const val FILE_NAME = "aprice.db"

        /** Файл справочника приложения: `filesDir/catalog/aprice.db`. */
        fun catalogFile(context: Context): File =
            File(File(context.filesDir, CATALOG_DIR), FILE_NAME)
    }
}

private fun Cursor.getIntOrNull(index: Int): Int? = if (isNull(index)) null else getInt(index)

private fun Cursor.getDoubleOrNull(index: Int): Double? = if (isNull(index)) null else getDouble(index)

private fun Cursor.getStringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)
