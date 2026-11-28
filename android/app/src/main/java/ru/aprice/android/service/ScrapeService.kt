package ru.aprice.android.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Foreground-сервис сбора объявлений.
 *
 * Скелет: логики нет. В отдельной задаче сервис получит уведомление (foreground),
 * возьмёт задание из [TaskQueue] и запустит парсеры площадок.
 */
class ScrapeService : Service() {

    /** Сервис не поддерживает привязку. */
    override fun onBind(intent: Intent?): IBinder? = null

    /** TODO: запустить обработку очереди; пока ничего не делает и не перезапускается системой. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
}
