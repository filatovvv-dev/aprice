package ru.aprice.android

import android.app.Application
import android.content.Context
import ru.aprice.android.data.catalog.CatalogRepository
import ru.aprice.android.network.createOkHttpClient
import ru.aprice.android.update.CatalogDateStore
import ru.aprice.android.update.ManifestUpdater
import ru.aprice.android.update.PreferencesCatalogDateStore

/** Application: хранит общий [AppContainer] (ручное внедрение зависимостей, без DI-фреймворка). */
class APriceApp : Application() {
    /** Общие объекты приложения; создаются при первом обращении. */
    val container: AppContainer by lazy { AppContainer(this) }
}

/**
 * Общие зависимости приложения.
 *
 * Справочник — отдельный read-only файл `filesDir/catalog/aprice.db`; он не входит в Room-БД.
 */
class AppContainer(context: Context) {
    private val catalogFile = CatalogRepository.catalogFile(context)

    /** Общий HTTP-клиент (мобильный User-Agent). */
    val httpClient = createOkHttpClient()

    /** Читатель справочника. */
    val catalogRepository = CatalogRepository(catalogFile)

    /** Дата установленного справочника (DataStore Preferences, ключ `catalog_date`). */
    val catalogDateStore: CatalogDateStore = PreferencesCatalogDateStore(context)

    /** Проверка и загрузка обновлений справочника. */
    val manifestUpdater = ManifestUpdater(
        client = httpClient,
        repository = catalogRepository,
        dateStore = catalogDateStore,
        databaseFile = catalogFile,
        manifestUrl = BuildConfig.CATALOG_MANIFEST_URL,
    )
}
