# АвтоПрайс — Android (скелет)

Android-версия APrice: оценка рыночной стоимости автомобиля по объявлениям.
Это **скелет проекта**: структура пакетов, зависимости, навигация и расчёт статистики.
Парсинга площадок и сетевых запросов пока нет. Папка `android/` — отдельный Gradle-проект,
desktop-часть в корне репозитория (Python) его не использует.

## Требования

* **Android Studio** (Koala 2024.1.1 или новее) — рекомендуемый способ открыть проект:
  *File → Open → папка `android/`*. Студия сама скачает Android SDK 34 и Gradle.
* JDK 17 (поставляется с Android Studio как JetBrains Runtime).
* Android SDK Platform 34.

## Сборка и тесты

Из папки `android/`:

```bash
./gradlew assembleDebug            # или ./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest   # юнит-тесты (JUnit)
```

Windows: `gradlew.bat assembleDebug`. APK: `app/build/outputs/apk/debug/app-debug.apk`.
Если Gradle не находит SDK, создайте `local.properties` с `sdk.dir=<путь к Android SDK>`
(файл в `.gitignore`) или задайте `ANDROID_HOME`.

## Структура (`ru.aprice.android`)

| Пакет | Назначение |
|---|---|
| `data/` | Room: `Manufacturer`, `Model`, `Generation`, `Configuration`, `Listing`, `SearchTask`, DAO, `AppDatabase` (версия 1) |
| `network/` | `HttpClient` (обёртка над OkHttp), заглушка `MobileUserAgent` |
| `parsers/` | `SiteParser` и заглушки `AutoRuParser`, `DromParser`, `AvitoParser` |
| `stats/` | `StatsCalculator`: min, max, mean, median, trimmedMean (реализовано, с тестами) |
| `service/` | `ScrapeService` (foreground-сервис), `TaskQueue` — заглушки |
| `captcha/` | `CaptchaActivity` с `WebView` — заглушка |
| `ui/` | Compose-экраны `SpecInputScreen`, `TaskProgressScreen`, `ResultsScreen`, `SettingsScreen`, `AppNavHost` |
| `update/` | `ManifestUpdater` — интерфейс обновления справочной базы |

## Статистика цен

`StatsCalculator` повторяет логику desktop-версии (`client/stats.py`): `trimmedMean` отбрасывает
`k = floor(N · 0.10)` значений с каждого конца; при `N < 10` получается `k = 0`, и усечённое
среднее равно обычному. Для пустого списка все функции возвращают `null`.

## Схема БД

Room экспортирует схему в `android/schemas/` (`room.schemaLocation`). После первой сборки
появится `schemas/ru.aprice.android.data.AppDatabase/1.json` — его нужно закоммитить; файлы схем
понадобятся для миграций.

## Версии зависимостей

Все версии заданы в одном месте — `gradle/libs.versions.toml`.

| Компонент | Версия |
|---|---|
| Android Gradle Plugin | 8.5.2 (Gradle 8.9 через wrapper) |
| Kotlin / Compose-плагин | 2.0.21 |
| KSP | 2.0.21-1.0.28 |
| Compose BOM (Material 3) | 2024.09.03 |
| Navigation-Compose | 2.8.4 |
| Lifecycle ViewModel Compose | 2.8.7 |
| Room (runtime, ktx, compiler/KSP) | 2.6.1 |
| OkHttp | 4.12.0 |
| Jsoup | 1.18.1 |
| Kotlinx Coroutines | 1.9.0 |
| WorkManager | 2.9.1 |
| Vico (графики) | 1.15.0 |
| activity-compose / core-ktx | 1.9.3 / 1.13.1 |
| JUnit | 4.13.2 |

Версии подобраны так, чтобы работать с `compileSdk 34` (более новые AndroidX требуют 35).

## Выбор библиотеки графиков: Vico, а не MPAndroidChart

* Vico — **Compose-native** (`compose-m3`), MPAndroidChart — View-библиотека, ей нужна обёртка `AndroidView`.
* Vico публикуется в **Maven Central**; MPAndroidChart — только через JitPack (лишний репозиторий и риск недоступности).
* MPAndroidChart не обновлялся с 2020 года, Vico активно поддерживается.
* Для задач проекта (гистограмма и линия цен) возможностей Vico достаточно.

## Справочник (каталог марок/моделей)

Справочник — отдельный **read-only** SQLite-файл `filesDir/catalog/aprice.db` (тот же формат, что у
desktop Builder, схема v2: `manufacturers → models → generations → configurations`). В Room он **не**
импортируется: Room хранит только `Listing` и `SearchTask`. Читает файл `data/catalog/CatalogRepository`
(`SQLiteDatabase.openDatabase(..., OPEN_READONLY)`, после замены файла — `reopen()`). С объявлениями
данные соединяются в Kotlin (`associateBy`), не в SQL.

Обновление — `update/ManifestUpdater`: `date.txt` (1-я строка `DD.MM.YYYY`, 2-я — ссылка на `aprice.db`;
публичные ссылки Яндекс.Диска разрешаются через API Диска) → загрузка в `aprice.db.tmp` →
проверка → атомарное переименование → `reopen()`. Дата хранится в DataStore (`catalog_date`).
Ссылка на манифест: `-PcatalogManifestUrl=...` (по умолчанию как в desktop). UI: Настройки → «Справочник»,
в т.ч. «Указать файл aprice.db вручную».
