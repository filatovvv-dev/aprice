package ru.aprice.android.net

import java.io.File
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.experimental.categories.Category
import ru.aprice.android.network.MobileUserAgent
import ru.aprice.android.parsers.autoru.AutoRuParser
import ru.aprice.android.parsers.AvitoParser
import ru.aprice.android.parsers.drom.DromParser
import ru.aprice.android.parsers.Fuel
import ru.aprice.android.parsers.SearchCriteria
import ru.aprice.android.parsers.SiteParser
import ru.aprice.android.parsers.Transmission

/**
 * Пробный заход на реальные сайты: собираем факты (статус, длина, капча/блокировка), HTML не
 * разбираем. Тест пропускается, пока не задана переменная окружения `RUN_NETWORK_SMOKE=true`
 * (её ставит CI-job `network-smoke`), поэтому на обычных PR он не выполняется.
 *
 * Тела ответов — в `app/build/outputs/smoke/<site>.html`. Единственная проверка: статус 200.
 */
@Category(NetworkSmoke::class)
class RealSiteSmokeTest {

    @Test
    fun visitRealSites() {
        assumeTrue("RUN_NETWORK_SMOKE != true — сетевой пробник пропущен", System.getenv("RUN_NETWORK_SMOKE") == "true")

        val client = OkHttpClient.Builder()
            .callTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        val outDir = File("build/outputs/smoke").apply { mkdirs() }
        val failures = mutableListOf<String>()

        for (parser in listOf<SiteParser>(AutoRuParser(), DromParser(), AvitoParser())) {
            val site = parser.siteName()
            val url = parser.buildUrl(SAMPLE_CRITERIA)
            val request = Request.Builder().url(url).header("User-Agent", MobileUserAgent.VALUE).build()
            try {
                client.newCall(request).execute().use { response ->
                    val bytes = response.body?.bytes() ?: ByteArray(0)
                    File(outDir, "$site.html").writeBytes(bytes)
                    val head = String(bytes, 0, minOf(bytes.size, HEAD_BYTES), Charsets.UTF_8).lowercase()
                    val hasCaptcha = "captcha" in head || "showcaptcha" in head
                    val hasBlock = "доступ ограничен" in head || "blocked" in head
                    println(
                        "SMOKE site=$site finalUrl=${response.request.url} status=${response.code} " +
                            "bodyLength=${bytes.size} hasCaptcha=$hasCaptcha hasBlockPage=$hasBlock",
                    )
                    if (response.code != 200) failures += "$site: status ${response.code} (запрошено $url)"
                }
            } catch (e: java.io.IOException) {
                println("SMOKE site=$site requestUrl=$url status=-1 error=${e::class.simpleName}: ${e.message}")
                failures += "$site: ${e::class.simpleName}: ${e.message}"
            }
        }
        if (failures.isNotEmpty()) fail("Сетевой пробник: " + failures.joinToString("; "))
    }

    private companion object {
        /** Сколько начальных байт тела просматривать на признаки капчи/блокировки (4 KB). */
        const val HEAD_BYTES = 4096

        val SAMPLE_CRITERIA = SearchCriteria(
            brand = "Ford",
            model = "Focus",
            yearFrom = 2021,
            yearTo = 2023,
            transmissions = setOf(Transmission.AT, Transmission.ROBOT),
            fuels = setOf(Fuel.GASOLINE),
        )
    }
}
