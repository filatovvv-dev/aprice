package ru.aprice.android.update

import java.time.LocalDate

/**
 * Данные манифеста обновления справочника (`date.txt`).
 *
 * @property date дата публикации справочника (1-я строка, `DD.MM.YYYY`).
 * @property dbUrl ссылка на `aprice.db` (2-я строка); может быть публичной ссылкой Яндекс.Диска.
 */
data class ManifestInfo(val date: LocalDate, val dbUrl: String)

/** Ошибка обновления справочника. Наружу из [ManifestUpdater] ошибки приходят значениями, а не исключениями. */
sealed class UpdateError {
    /** Нет сети или сервер ответил ошибкой. [message] — подробности для лога. */
    data class Network(val message: String) : UpdateError()

    /** `date.txt` повреждён: пустой, неверный формат даты или нет 2-й строки. */
    data class InvalidManifest(val reason: String) : UpdateError()

    /** Во 2-й строке `date.txt` не http(s)-ссылка. */
    data class InvalidUrl(val url: String) : UpdateError()

    /** Скачанный/выбранный файл — не справочник (не SQLite, нет нужных таблиц, пуст). */
    data class InvalidDatabase(val reason: String) : UpdateError()

    /** Не удалось записать или заменить файл каталога. */
    data class Storage(val message: String) : UpdateError()
}

/** Результат проверки наличия обновления ([ManifestUpdater.checkForUpdate]). */
sealed class CheckResult {
    /** Локальный справочник актуален: дата манифеста не новее локальной. */
    data object UpToDate : CheckResult()

    /** Доступна более новая версия. */
    data class Available(val info: ManifestInfo) : CheckResult()

    /** Проверить не удалось. */
    data class Failed(val error: UpdateError) : CheckResult()
}

/** Результат установки справочника ([ManifestUpdater.downloadAndImport], [ManifestUpdater.importFromStream]). */
sealed class UpdateResult {
    /** Справочник установлен; [date] — дата из манифеста (`null` — файл выбран вручную). */
    data class Success(val date: LocalDate?) : UpdateResult()

    /** Установить не удалось; прежний справочник (если был) остаётся нетронутым. */
    data class Failure(val error: UpdateError) : UpdateResult()
}
