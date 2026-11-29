package ru.aprice.android.ui

import java.time.LocalDate
import ru.aprice.android.update.UpdateError
import ru.aprice.android.update.CATALOG_DATE_FORMAT

/** Статус проверки обновлений справочника. */
sealed interface CheckStatus {
    /** Проверка ещё не запускалась. */
    data object Idle : CheckStatus

    /** Идёт проверка. */
    data object Checking : CheckStatus

    /** Справочник актуален. */
    data object UpToDate : CheckStatus

    /** Доступна версия от [date]. */
    data class Available(val date: LocalDate) : CheckStatus

    /** Нет сети / сервер недоступен. */
    data object NetworkError : CheckStatus

    /** Другая ошибка ([text] уже понятен пользователю). */
    data class Failed(val text: String) : CheckStatus
}

/**
 * Состояние секции «Справочник» на экране настроек.
 *
 * @property catalogDate дата установленного справочника (`null` — нет или выбран вручную).
 * @property isLoaded файл справочника существует и открывается.
 * @property checkStatus результат последней проверки.
 * @property isDownloading идёт скачивание/установка.
 * @property progress доля скачанного `0f..1f` (пока `0f` — показывается неопределённый индикатор).
 * @property message итог последней операции установки (успех или ошибка).
 */
data class CatalogUiState(
    val catalogDate: LocalDate? = null,
    val isLoaded: Boolean = false,
    val checkStatus: CheckStatus = CheckStatus.Idle,
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val message: String? = null,
)

/** Дата в формате `DD.MM.YYYY`. */
fun LocalDate.toUiString(): String = format(CATALOG_DATE_FORMAT)

/** Текст строки «Текущий справочник». */
fun CatalogUiState.currentCatalogText(): String = when {
    catalogDate != null -> catalogDate.toUiString()
    isLoaded -> "Загружен вручную (дата неизвестна)"
    else -> "Не загружен"
}

/** Текст статуса проверки (`null` — ничего не показывать). */
fun CheckStatus.toText(): String? = when (this) {
    CheckStatus.Idle -> null
    CheckStatus.Checking -> "Проверка…"
    CheckStatus.UpToDate -> "Актуально"
    is CheckStatus.Available -> "Доступно от ${date.toUiString()}"
    CheckStatus.NetworkError -> "Ошибка сети"
    is CheckStatus.Failed -> text
}

/** Понятное пользователю описание ошибки обновления. */
fun UpdateError.toUserText(): String = when (this) {
    is UpdateError.Network -> "Ошибка сети"
    is UpdateError.InvalidManifest -> "Некорректный файл обновления: $reason"
    is UpdateError.InvalidUrl -> "Некорректная ссылка на справочник"
    is UpdateError.InvalidDatabase -> "Файл не является справочником: $reason"
    is UpdateError.Storage -> "Не удалось сохранить справочник: $message"
}
