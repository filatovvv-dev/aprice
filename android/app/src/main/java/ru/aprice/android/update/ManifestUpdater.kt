package ru.aprice.android.update

/**
 * Результат проверки манифеста обновлений справочной базы
 * (аналог `check_for_updates` desktop-версии: `date.txt` с датой и ссылкой на базу).
 *
 * @property required `true`, если доступна более новая база.
 * @property dbUrl ссылка на базу из манифеста; `null` — взять адрес по умолчанию из настроек.
 */
data class UpdateCheckResult(val required: Boolean, val dbUrl: String?)

/**
 * Проверка и загрузка обновлений справочной базы по манифесту.
 *
 * Заглушка-интерфейс: реализации пока нет (отдельная задача).
 */
interface ManifestUpdater {
    /** Читает манифест и сравнивает его дату с датой локальной базы. */
    suspend fun check(): UpdateCheckResult
}
