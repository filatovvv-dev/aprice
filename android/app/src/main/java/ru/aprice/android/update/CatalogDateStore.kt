package ru.aprice.android.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Формат даты манифеста и хранилища: `DD.MM.YYYY` (строгий: 31.02.2026 — ошибка). */
val CATALOG_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)

/** Разбирает `DD.MM.YYYY`; `null`, если формат неверный или даты не существует. */
fun parseCatalogDate(text: String): LocalDate? = try {
    LocalDate.parse(text.trim(), CATALOG_DATE_FORMAT)
} catch (e: DateTimeParseException) {
    null
}

/** Дата установленного справочника (локальная), с которой сравнивается дата манифеста. */
interface CatalogDateStore {
    /** Дата установленного справочника как поток (`null` — не загружен или выбран вручную). */
    val date: Flow<LocalDate?>

    /** Текущее значение даты. */
    suspend fun get(): LocalDate? = date.first()

    /** Запоминает дату установленного справочника. */
    suspend fun set(date: LocalDate)

    /** Забывает дату (файл установлен вручную, дата неизвестна). */
    suspend fun clear()
}

/** Реализация на DataStore Preferences: ключ `catalog_date`, значение `DD.MM.YYYY`. */
class PreferencesCatalogDateStore(
    private val store: DataStore<Preferences>,
) : CatalogDateStore {

    constructor(context: Context) : this(context.applicationContext.catalogDataStore)

    override val date: Flow<LocalDate?> =
        store.data.map { prefs -> prefs[KEY]?.let(::parseCatalogDate) }

    override suspend fun set(date: LocalDate) {
        store.edit { it[KEY] = date.format(CATALOG_DATE_FORMAT) }
    }

    override suspend fun clear() {
        store.edit { it.remove(KEY) }
    }

    private companion object {
        val KEY = stringPreferencesKey("catalog_date")
    }
}

private val Context.catalogDataStore: DataStore<Preferences> by preferencesDataStore(name = "catalog")
