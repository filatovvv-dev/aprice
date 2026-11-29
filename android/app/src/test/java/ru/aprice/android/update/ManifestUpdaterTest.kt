package ru.aprice.android.update

import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.aprice.android.data.CatalogFixtures
import ru.aprice.android.data.catalog.CatalogRepository

private class MemoryDateStore(var value: LocalDate? = null) : CatalogDateStore {
    override val date = kotlinx.coroutines.flow.flow { emit(value) }
    override suspend fun set(date: LocalDate) { value = date }
    override suspend fun clear() { value = null }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManifestUpdaterTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var dbFile: File
    private lateinit var repo: CatalogRepository
    private lateinit var store: MemoryDateStore
    private lateinit var updater: ManifestUpdater

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        dbFile = File(tmp.root, "catalog/aprice.db")
        repo = CatalogRepository(dbFile)
        store = MemoryDateStore()
        updater = ManifestUpdater(
            client = OkHttpClient(),
            repository = repo,
            dateStore = store,
            databaseFile = dbFile,
            manifestUrl = server.url("/date.txt").toString(),
        )
    }

    @After
    fun tearDown() {
        repo.close()
        server.shutdown()
    }

    private fun manifest(text: String) = server.enqueue(MockResponse().setBody(text))

    private fun installLocal(date: LocalDate) {
        CatalogFixtures.copyTo("catalog_a.db", dbFile)
        repo.reopen()
        store.value = date
    }

    @Test
    fun newerDateGivesManifestInfo() = runBlocking {
        installLocal(LocalDate.of(2026, 1, 1))
        manifest("15.03.2026\nhttps://example.com/aprice.db\n")
        val result = updater.checkForUpdate()
        assertTrue(result is CheckResult.Available)
        val info = (result as CheckResult.Available).info
        assertEquals(LocalDate.of(2026, 3, 15), info.date)
        assertEquals("https://example.com/aprice.db", info.dbUrl)
    }

    @Test
    fun notLoadedCatalogAlwaysAvailable() = runBlocking {
        store.value = LocalDate.of(2030, 1, 1)
        manifest("15.03.2026\nhttps://example.com/aprice.db")
        assertTrue(updater.checkForUpdate() is CheckResult.Available)
    }

    @Test
    fun olderOrSameDateIsUpToDate() = runBlocking {
        installLocal(LocalDate.of(2026, 3, 15))
        manifest("15.03.2026\nhttps://example.com/aprice.db")
        assertEquals(CheckResult.UpToDate, updater.checkForUpdate())
        manifest("01.01.2026\nhttps://example.com/aprice.db")
        assertEquals(CheckResult.UpToDate, updater.checkForUpdate())
    }

    @Test
    fun badDateFormatIsInvalidManifest() = runBlocking {
        manifest("2026-03-15\nhttps://example.com/aprice.db")
        val result = updater.checkForUpdate()
        assertTrue(result is CheckResult.Failed)
        assertTrue((result as CheckResult.Failed).error is UpdateError.InvalidManifest)
    }

    @Test
    fun missingSecondLineIsInvalidManifest() = runBlocking {
        manifest("15.03.2026\n")
        val result = updater.checkForUpdate()
        assertTrue(result is CheckResult.Failed)
        assertTrue((result as CheckResult.Failed).error is UpdateError.InvalidManifest)
    }

    @Test
    fun invalidUrlIsInvalidUrl() = runBlocking {
        manifest("15.03.2026\nnot a url")
        val result = updater.checkForUpdate()
        assertTrue((result as CheckResult.Failed).error is UpdateError.InvalidUrl)
    }

    @Test
    fun serverErrorIsNetworkError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        val result = updater.checkForUpdate()
        assertTrue((result as CheckResult.Failed).error is UpdateError.Network)
    }

    @Test
    fun downloadInstallsDatabaseAndReportsProgress() = runBlocking {
        val bytes = CatalogFixtures.bytes("catalog_b.db")
        manifest("15.03.2026\n${server.url("/aprice.db")}")
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
        val progress = mutableListOf<Float>()
        val result = updater.downloadAndImport { progress += it }
        assertTrue(result is UpdateResult.Success)
        assertEquals(LocalDate.of(2026, 3, 15), store.value)
        assertTrue(repo.isLoaded)
        assertEquals(listOf("Лада"), repo.getManufacturers().map { it.name })
        assertFalse(File(dbFile.path + ".tmp").exists())
        assertEquals(1f, progress.last(), 0f)
    }

    @Test
    fun downloadedGarbageKeepsOldCatalog() = runBlocking {
        installLocal(LocalDate.of(2026, 1, 1))
        manifest("15.03.2026\n${server.url("/aprice.db")}")
        server.enqueue(MockResponse().setBody("<html>not a database</html>"))
        val result = updater.downloadAndImport { }
        assertTrue((result as UpdateResult.Failure).error is UpdateError.InvalidDatabase)
        assertEquals(LocalDate.of(2026, 1, 1), store.value)
        assertEquals(2, repo.getManufacturers().size)
        assertFalse(File(dbFile.path + ".tmp").exists())
    }
}
