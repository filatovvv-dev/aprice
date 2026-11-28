package ru.aprice.android.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Задание на оценку: параметры запроса пользователя и состояние выполнения.
 *
 * @property id первичный ключ.
 * @property brand марка.
 * @property model модель.
 * @property yearFrom нижняя граница года выпуска (`null` — без ограничения).
 * @property yearTo верхняя граница года выпуска (`null` — без ограничения).
 * @property transmissions допустимые коробки передач (пусто — любые).
 * @property fuels допустимые виды топлива (пусто — любые).
 * @property priceMin нижняя граница цены, ₽ (`null` — без ограничения).
 * @property priceMax верхняя граница цены, ₽ (`null` — без ограничения).
 * @property status текущий статус задания.
 * @property createdAt время создания, Unix-время в миллисекундах.
 * @property updatedAt время последнего изменения, Unix-время в миллисекундах.
 */
@Entity(tableName = "search_tasks")
data class SearchTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val brand: String,
    val model: String,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val transmissions: List<String> = emptyList(),
    val fuels: List<String> = emptyList(),
    val priceMin: Long? = null,
    val priceMax: Long? = null,
    val status: TaskStatus = TaskStatus.PENDING,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Статус [SearchTask]. В базе хранится как имя константы. */
enum class TaskStatus {
    /** Создано, ещё не запущено. */
    PENDING,

    /** Идёт сбор объявлений. */
    RUNNING,

    /** Приостановлено: на площадке требуется CAPTCHA. */
    PAUSED_CAPTCHA,

    /** Завершено успешно. */
    DONE,

    /** Завершено с ошибкой. */
    FAILED,

    /** Отменено пользователем. */
    CANCELLED,
}
