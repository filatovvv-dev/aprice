package ru.aprice.android.network

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * Создаёт [OkHttpClient] приложения: к каждому запросу добавляется [MobileUserAgent],
 * заданы таймауты соединения и чтения.
 */
fun createOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .callTimeout(10, TimeUnit.MINUTES) // файл справочника — десятки мегабайт
    .addInterceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .header("User-Agent", MobileUserAgent.VALUE)
                .build(),
        )
    }
    .build()
