package ru.aprice.android.network

/**
 * Ответ HTTP-запроса.
 *
 * @property code код ответа.
 * @property body тело ответа (HTML/JSON) в виде строки.
 */
data class HttpResponse(val code: Int, val body: String)

/**
 * Обёртка над OkHttp: единая точка сетевого доступа приложения.
 *
 * Парсеры и загрузчик базы получают [HttpClient] через конструктор, поэтому в тестах
 * его можно подменить фейком без сети. Реализация на OkHttp появится в отдельной задаче.
 */
interface HttpClient {
    /**
     * Выполняет GET-запрос.
     *
     * @param url адрес запроса.
     * @param headers дополнительные заголовки (User-Agent добавляет реализация).
     * @return ответ сервера.
     */
    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): HttpResponse
}
