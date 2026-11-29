package ru.aprice.android.data

import java.io.File

/** Помощники тестов: фикстуры справочника из classpath-ресурсов `catalog/`. */
object CatalogFixtures {
    /** Байты фикстуры (`catalog_a.db` / `catalog_b.db`). */
    fun bytes(name: String): ByteArray =
        checkNotNull(CatalogFixtures::class.java.getResourceAsStream("/catalog/$name")) { "нет фикстуры $name" }
            .use { it.readBytes() }

    /** Копирует фикстуру в [target]. */
    fun copyTo(name: String, target: File): File {
        target.parentFile?.mkdirs()
        target.writeBytes(bytes(name))
        return target
    }
}
