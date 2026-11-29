package ru.aprice.android.network

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.ResponseBody

/**
 * Сохраняет тело ответа в [target] и сообщает прогресс.
 *
 * Поток выполняется на `Dispatchers.IO`, при сборе выдаёт доли `0f..1f` (по мере записи байт),
 * в конце — `1f`. Если сервер не сообщил размер, промежуточных значений нет: приходят только
 * `0f` в начале и `1f` в конце. Сетевые и файловые ошибки (`IOException`) пробрасываются из
 * потока — их перехватывает вызывающий код оператором `catch`. [ResponseBody] закрывается всегда.
 */
fun ResponseBody.saveToFile(target: File): Flow<Float> = flow {
    val total = contentLength()
    emit(0f)
    use { body ->
        body.byteStream().use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                var written = 0L
                var lastEmitted = 0f
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    written += read
                    if (total > 0) {
                        val fraction = (written.toFloat() / total).coerceAtMost(1f)
                        if (fraction - lastEmitted >= MIN_STEP) {
                            lastEmitted = fraction
                            emit(fraction)
                        }
                    }
                }
            }
        }
    }
    emit(1f)
}.flowOn(Dispatchers.IO)

private const val BUFFER_SIZE = 16 * 1024
private const val MIN_STEP = 0.01f // не чаще, чем раз в 1 %
