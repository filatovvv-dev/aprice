package ru.aprice.android.parsers.drom

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.aprice.android.parsers.ParsedListing
import ru.aprice.android.parsers.SearchCriteria

/**
 * Результат пробного захода на Drom (для временной debug-секции в настройках).
 *
 * @property url запрошенный адрес.
 * @property status HTTP-статус; `null` — запрос не состоялся ([error]).
 * @property bodyBytes размер тела ответа, байт.
 * @property parsed сколько объявлений распарсено.
 * @property filtered сколько осталось после пост-фильтра.
 * @property preview первые объявления после фильтра.
 * @property error описание сетевой ошибки.
 */
data class DromProbeResult(
    val url: String,
    val status: Int?,
    val bodyBytes: Int,
    val parsed: Int,
    val filtered: Int,
    val preview: List<ParsedListing>,
    val error: String? = null,
) {
    /** Многострочный текст для показа на экране. */
    fun toText(): String = buildString {
        appendLine("URL: $url")
        if (error != null) {
            append("Ошибка: $error")
            return@buildString
        }
        appendLine("HTTP: $status, тело: $bodyBytes байт")
        appendLine("Распарсено $parsed объявлений, после фильтра $filtered")
        preview.forEachIndexed { i, l ->
            appendLine("${i + 1}. ${l.title} — ${l.price?.let { "${groupThousands(it)} ₽" } ?: "цена не найдена"}")
        }
    }.trimEnd()
}

private fun groupThousands(value: Long): String = value.toString().reversed().chunked(3).joinToString(" ").reversed()

/**
 * Один сетевой заход на Drom: GET → [DromParser.parse] → [DromParser.postFilter]. Ничего не
 * сохраняет. Временный инструмент проверки с устройства (будет удалён).
 *
 * @param urlFor построение адреса (в тестах подменяется адресом локального сервера).
 */
class DromProbe(
    private val client: OkHttpClient,
    private val parser: DromParser = DromParser(),
    private val urlFor: (SearchCriteria) -> String = { parser.buildUrl(it) },
) {
    /** Выполняет заход; исключения наружу не выходят (сетевые ошибки — в [DromProbeResult.error]). */
    suspend fun run(criteria: SearchCriteria): DromProbeResult = withContext(Dispatchers.IO) {
        val url = urlFor(criteria)
        try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                val body = response.body?.bytes() ?: ByteArray(0)
                val all = if (response.code == 200) parser.parse(String(body, Charsets.UTF_8), criteria) else emptyList()
                val kept = parser.postFilter(all, criteria)
                DromProbeResult(url, response.code, body.size, all.size, kept.size, kept.take(PREVIEW_COUNT))
            }
        } catch (e: IOException) {
            DromProbeResult(url, null, 0, 0, 0, emptyList(), "${e::class.simpleName}: ${e.message}")
        }
    }

    private companion object {
        const val PREVIEW_COUNT = 3
    }
}
