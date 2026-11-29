package ru.aprice.android.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.aprice.android.data.catalog.CatalogRepository

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun dbFile() = File(tmp.root, "catalog/aprice.db")

    @Test
    fun loadedFixtureReturnsManufacturersAndModels() = runBlocking {
        val repo = CatalogRepository(CatalogFixtures.copyTo("catalog_a.db", dbFile()))
        assertTrue(repo.isLoaded)
        val manufacturers = repo.getManufacturers()
        assertEquals(listOf("Audi", "BMW"), manufacturers.map { it.name })
        val bmw = manufacturers.first { it.name == "BMW" }
        assertEquals(setOf("3 Series", "X5"), repo.getModels(bmw.id).map { it.name }.toSet())
        val audi = manufacturers.first { it.name == "Audi" }
        assertEquals(listOf("A4"), repo.getModels(audi.id).map { it.name })
        assertEquals(3, manufacturers.sumOf { repo.getModels(it.id).size })
        repo.close()
    }

    @Test
    fun generationsAndConfigurationsAreRead() = runBlocking {
        val repo = CatalogRepository(CatalogFixtures.copyTo("catalog_a.db", dbFile()))
        val x5 = repo.getModels(1).first { it.name == "X5" }
        val generations = repo.getGenerations(x5.id)
        assertEquals(2, generations.size)
        val g05 = generations.first { it.name.contains("G05") }
        assertEquals(2018, g05.yearFrom)
        assertNull(g05.yearTo)
        val configs = repo.getConfigurations(g05.id)
        assertEquals(3, configs.size)
        assertTrue(configs.any { it.transmission == null && it.fuelType == "Гибрид" && it.powerFrom == null })
        repo.close()
    }

    @Test
    fun reopenAfterReplacingFileServesNewData() = runBlocking {
        val file = CatalogFixtures.copyTo("catalog_a.db", dbFile())
        val repo = CatalogRepository(file)
        assertEquals(2, repo.getManufacturers().size)
        file.writeBytes(CatalogFixtures.bytes("catalog_b.db"))
        assertTrue(repo.reopen())
        assertEquals(listOf("Лада"), repo.getManufacturers().map { it.name })
        repo.close()
    }

    @Test
    fun missingFileIsNotLoadedAndReturnsEmptyLists() = runBlocking {
        val repo = CatalogRepository(dbFile())
        assertFalse(repo.isLoaded)
        assertTrue(repo.getManufacturers().isEmpty())
        assertTrue(repo.getModels(1).isEmpty())
        assertTrue(repo.getGenerations(1).isEmpty())
        assertTrue(repo.getConfigurations(1).isEmpty())
        assertFalse(repo.reopen())
        repo.close()
    }

    @Test
    fun fileAppearingLaterIsPickedUpByReopen() = runBlocking {
        val file = dbFile()
        val repo = CatalogRepository(file)
        assertFalse(repo.isLoaded)
        CatalogFixtures.copyTo("catalog_a.db", file)
        assertTrue(repo.reopen())
        assertTrue(repo.isLoaded)
        repo.close()
    }
}
