package ru.aprice.android.network

/**
 * User-Agent мобильного браузера: добавляется ко всем запросам приложения
 * (см. [createOkHttpClient]).
 */
object MobileUserAgent {
    /** Значение заголовка User-Agent (Chrome на Android). */
    const val VALUE: String =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
}
