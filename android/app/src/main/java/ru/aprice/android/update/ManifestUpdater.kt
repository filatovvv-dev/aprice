package ru.aprice.android.update

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import ru.aprice.android.data.catalog.CatalogRepository
import ru.aprice.android.network.saveToFile

/**
 * Обновление справочника `aprice.db` по манифесту `date.txt` (аналог `client/db_update.py`
 * desktop-версии).
 *
 * Формат `date.txt`: 1-я строка — дата `DD.MM.YYYY`, 2-я — ссылка на `aprice.db` (публичная
 * ссылка Яндекс.Диска разрешается в прямую через публичный API Диска). Пустые строки и BOM
 * игнорируются.
 *
 * Ошибки (нет сети, битый манифест, невалидная ссылка, файл не справочник) возвращаются значениями
 * [UpdateError] внутри [CheckResult.Failed]/[UpdateResult.Failure]; исключения наружу не выходят
 * (кроме отмены корутины). Прежний справочник заменяется только после успешной проверки нового.
 *
 * @param client OkHttp-клиент (в приложении — [ru.aprice.android.network.createOkHttpClient] с мобильным User-Agent).
 * @param repository читатель справочника: после замены файла вызывается [CatalogRepository.reopen].
 * @param dateStore хранилище локальной даты справочника.
 * @param databaseFile итоговый файл (`filesDir/catalog/aprice.db`); рядом создаётся `aprice.db.tmp`.
 * @param manifestUrl ссылка на `date.txt`.
 */
class ManifestUpdater(
    private val client: OkHttpClient,
    private val repository: CatalogRepository,
    private val dateStore: CatalogDateStore,
    private val databaseFile: File,
    private val manifestUrl: String,
    private val yandexApi: String = YANDEX_API,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val installLock = Mutex()

    /**
     * Скачивает манифест и сравнивает его дату с локальной.
     *
     * @return [CheckResult.UpToDate], если дата манифеста не новее локальной (или совпадает);
     * [CheckResult.Available] с данными манифеста, если новее либо справочник не загружен;
     * [CheckResult.Failed] — ошибка сети или манифеста.
     */
    suspend fun checkForUpdate(): CheckResult = try {
        val info = fetchManifest()
        val local = if (repository.isLoaded) dateStore.get() else null
        if (local != null && !info.date.isAfter(local)) CheckResult.UpToDate else CheckResult.Available(info)
    } catch (e: UpdateException) {
        CheckResult.Failed(e.error)
    }

    /**
     * Скачивает справочник по ссылке из манифеста и устанавливает его.
     *
     * Порядок: манифест → `aprice.db.tmp` (с прогрессом) → проверка файла → атомарное
     * переименование поверх `aprice.db` → [CatalogRepository.reopen] → сохранение даты.
     *
     * @param onProgress доля скачанного `0f..1f` (вызывается в контексте вызывающего).
     */
    suspend fun downloadAndImport(onProgress: (Float) -> Unit): UpdateResult = installLock.withLock {
        val tmp = tmpFile()
        try {
            val info = fetchManifest()
            prepareDirectory()
            val directUrl = resolveDirectUrl(info.dbUrl)
            val response = execute(Request.Builder().url(directUrl).build())
            val body = response.body
            if (!response.isSuccessful || body == null) {
                response.close()
                throw UpdateException(UpdateError.Network("HTTP ${response.code} при скачивании справочника"))
            }
            body.saveToFile(tmp)
                .catch { e ->
                    if (e is IOException) throw UpdateException(UpdateError.Network(e.message ?: "ошибка скачивания"))
                    throw e
                }
                .collect { onProgress(it) }
            installDatabase(tmp)
            dateStore.set(info.date)
            UpdateResult.Success(info.date)
        } catch (e: UpdateException) {
            UpdateResult.Failure(e.error)
        } finally {
            tmp.delete()
        }
    }

    /**
     * Устанавливает справочник из потока (файл, выбранный пользователем вручную): та же проверка и
     * атомарная замена, что и при скачивании. Локальная дата сбрасывается — у такого файла
     * её нет.
     */
    suspend fun importFromStream(input: InputStream): UpdateResult = installLock.withLock {
        val tmp = tmpFile()
        try {
            prepareDirectory()
            try {
                withContext(ioDispatcher) {
                    input.use { source -> tmp.outputStream().use { source.copyTo(it) } }
                }
            } catch (e: IOException) {
                throw UpdateException(UpdateError.Storage("Не удалось скопировать файл: ${e.message}"))
            }
            installDatabase(tmp)
            dateStore.clear()
            UpdateResult.Success(null)
        } catch (e: UpdateException) {
            UpdateResult.Failure(e.error)
        } finally {
            tmp.delete()
        }
    }

    // ------------------------------------------------------------------ манифест

    private suspend fun fetchManifest(): ManifestInfo {
        val url = manifestUrl.trim().toHttpUrlOrNull()
            ?: throw UpdateException(UpdateError.InvalidUrl(manifestUrl))
        val direct = resolveDirectUrl(url.toString())
        val response = execute(Request.Builder().url(direct).build())
        val text = response.use { r ->
            if (!r.isSuccessful) throw UpdateException(UpdateError.Network("HTTP ${r.code} при чтении date.txt"))
            val source = r.body?.source()
                ?: throw UpdateException(UpdateError.Network("Пустой ответ при чтении date.txt"))
            try {
                withContext(ioDispatcher) {
                    source.request(MANIFEST_MAX_BYTES + 1)
                    if (source.buffer.size > MANIFEST_MAX_BYTES) {
                        throw UpdateException(UpdateError.InvalidManifest("date.txt слишком большой"))
                    }
                    source.buffer.readUtf8()
                }
            } catch (e: IOException) {
                throw UpdateException(UpdateError.Network(e.message ?: "ошибка чтения date.txt"))
            }
        }
        return parseManifest(text)
    }

    /** Публичную ссылку Яндекс.Диска превращает в прямую; остальные возвращает как есть. */
    private suspend fun resolveDirectUrl(url: String): String {
        val parsed = url.toHttpUrlOrNull() ?: throw UpdateException(UpdateError.InvalidUrl(url))
        if (parsed.host.lowercase() !in YANDEX_HOSTS) return url
        val apiUrl = yandexApi + URLEncoder.encode(url, "UTF-8")
        val response = execute(Request.Builder().url(apiUrl).build())
        return response.use { r ->
            if (!r.isSuccessful) {
                throw UpdateException(
                    UpdateError.Network("Яндекс.Диск: HTTP ${r.code} (файл удалён или закрыт?)"),
                )
            }
            try {
                val json = withContext(ioDispatcher) { r.body?.string().orEmpty() }
                JSONObject(json).optString("href").takeIf { it.isNotEmpty() }
                    ?: throw UpdateException(UpdateError.Network("Яндекс.Диск не вернул ссылку на скачивание"))
            } catch (e: JSONException) {
                throw UpdateException(UpdateError.Network("Неожиданный ответ Яндекс.Диска"))
            } catch (e: IOException) {
                throw UpdateException(UpdateError.Network(e.message ?: "ошибка сети"))
            }
        }
    }

    private suspend fun execute(request: Request) = withContext(ioDispatcher) {
        try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw UpdateException(UpdateError.Network(e.message ?: "нет соединения"))
        }
    }

    // ------------------------------------------------------------------ установка файла

    private fun tmpFile() = File(databaseFile.parentFile, databaseFile.name + ".tmp")

    private fun prepareDirectory() {
        val dir = databaseFile.parentFile
        if (dir != null && !dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
            throw UpdateException(UpdateError.Storage("Не удалось создать папку ${dir.path}"))
        }
    }

    /** Проверяет [tmp], атомарно подменяет им справочник и переоткрывает [repository]. */
    private suspend fun installDatabase(tmp: File) = withContext(ioDispatcher) {
        validateDatabase(tmp)
        try {
            Files.move(tmp.toPath(), databaseFile.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            throw UpdateException(UpdateError.Storage("Атомарная замена файла не поддерживается: ${e.message}"))
        } catch (e: IOException) {
            throw UpdateException(UpdateError.Storage("Не удалось заменить файл справочника: ${e.message}"))
        }
        if (!repository.reopen()) {
            throw UpdateException(UpdateError.InvalidDatabase("Справочник не открывается после замены"))
        }
    }

    private fun validateDatabase(file: File) {
        val header = ByteArray(SQLITE_HEADER.size)
        val read = try {
            file.inputStream().use { it.read(header) }
        } catch (e: IOException) {
            throw UpdateException(UpdateError.Storage("Не удалось прочитать файл: ${e.message}"))
        }
        if (read < header.size || !header.contentEquals(SQLITE_HEADER)) {
            throw UpdateException(UpdateError.InvalidDatabase("Файл не является базой SQLite"))
        }
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tables = db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table'",
                    null,
                ).use { c -> generateSequence { if (c.moveToNext()) c.getString(0) else null }.toSet() }
                val missing = REQUIRED_TABLES - tables
                if (missing.isNotEmpty()) {
                    throw UpdateException(UpdateError.InvalidDatabase("В базе нет таблиц: ${missing.joinToString()}"))
                }
                val manufacturers = db.rawQuery("SELECT COUNT(*) FROM manufacturers", null)
                    .use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
                if (manufacturers == 0L) throw UpdateException(UpdateError.InvalidDatabase("Справочник пуст"))
            }
        } catch (e: SQLiteException) {
            throw UpdateException(UpdateError.InvalidDatabase("База повреждена: ${e.message}"))
        }
    }

    /** Внутренний способ прервать операцию: превращается в значение [UpdateError] на границе API. */
    private class UpdateException(val error: UpdateError) : Exception(error.toString())

    companion object {
        /** Хосты публичных ссылок Яндекс.Диска (как в desktop-версии). */
        val YANDEX_HOSTS: Set<String> = setOf(
            "disk.yandex.ru", "disk.yandex.com", "disk.yandex.by", "disk.yandex.kz", "yadi.sk",
        )

        /** Публичный API Яндекс.Диска: по публичной ссылке возвращает JSON с прямой ссылкой `href`. */
        const val YANDEX_API = "https://cloud-api.yandex.net/v1/disk/public/resources/download?public_key="

        private const val MANIFEST_MAX_BYTES = 4096L
        private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        private val REQUIRED_TABLES = setOf("manufacturers", "models", "generations", "configurations")

        /**
         * Разбирает текст `date.txt`: дата `DD.MM.YYYY` + ссылка http(s).
         *
         * @throws UpdateException с [UpdateError.InvalidManifest] или [UpdateError.InvalidUrl].
         */
        private fun parseManifest(text: String): ManifestInfo {
            val lines = text.removePrefix("\uFEFF").lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) throw UpdateException(UpdateError.InvalidManifest("date.txt пуст"))
            val date: LocalDate = parseCatalogDate(lines[0])
                ?: throw UpdateException(
                    UpdateError.InvalidManifest("Неверный формат даты «${lines[0]}», ожидается DD.MM.YYYY"),
                )
            val url = lines.getOrNull(1)
                ?: throw UpdateException(UpdateError.InvalidManifest("В date.txt нет второй строки со ссылкой"))
            val parsed = url.toHttpUrlOrNull()
            if (parsed == null || (parsed.scheme != "http" && parsed.scheme != "https")) {
                throw UpdateException(UpdateError.InvalidUrl(url))
            }
            return ManifestInfo(date, url)
        }
    }
}
