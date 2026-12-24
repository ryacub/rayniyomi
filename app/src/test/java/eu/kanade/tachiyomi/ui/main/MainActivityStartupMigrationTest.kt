package eu.kanade.tachiyomi.ui.main

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import mihon.core.migration.Migration
import mihon.core.migration.Migrator
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.text.Charsets.UTF_8

class MainActivityStartupMigrationTest {

    @AfterEach
    fun tearDown() {
        Migrator.release()
    }

    @Test
    fun `startup composition is not gated on migration completion`() {
        val source = loadMainActivitySource()

        assertFalse(
            source.contains("migrationChecked"),
            "MainActivity must not keep composition behind a migrationChecked state gate",
        )
        assertFalse(
            source.contains("return@setComposeContent"),
            "MainActivity must not return from setComposeContent while waiting on migration",
        )
    }

    @Test
    fun `successful migration shows changelog in release builds`() {
        assertTrue(shouldShowPostMigrationChangelog(didMigration = true, isDebugBuild = false))
    }

    @Test
    fun `successful migration does not show changelog in debug builds`() {
        assertFalse(shouldShowPostMigrationChangelog(didMigration = true, isDebugBuild = true))
    }

    @Test
    fun `failed or noop migration does not show changelog`() {
        assertFalse(shouldShowPostMigrationChangelog(didMigration = false, isDebugBuild = false))
        assertFalse(shouldShowPostMigrationChangelog(didMigration = false, isDebugBuild = true))
    }

    @Test
    fun `fresh install does not show changelog in release builds`() = runTest {
        startWithStoredVersion(0)

        assertFalse(
            shouldShowPostMigrationChangelog(Migrator.await(), isDebugBuild = false),
            "A fresh install showed the update message",
        )
    }

    @Test
    fun `update shows changelog in release builds`() = runTest {
        startWithStoredVersion(1)

        assertTrue(
            shouldShowPostMigrationChangelog(Migrator.await(), isDebugBuild = false),
            "An update did not show the update message",
        )
    }

    @Test
    fun `fresh install runs the always migrations and saves the version`() = runTest {
        val migrationsThatRan = mutableListOf<String>()
        val versionSaved = CompletableDeferred<Unit>()
        Migrator.initialize(
            old = 0,
            new = 2,
            migrations = listOf(
                Migration.of(Migration.ALWAYS) { migrationsThatRan.add("always") },
                Migration.of(2f) { migrationsThatRan.add("version 2") },
            ),
            onMigrationComplete = { versionSaved.complete(Unit) },
        )

        Migrator.await()

        assertEquals(listOf("always"), migrationsThatRan)
        versionSaved.await()
    }

    private fun startWithStoredVersion(storedVersion: Int) {
        Migrator.initialize(
            old = storedVersion,
            new = 2,
            migrations = listOf(
                Migration.of(Migration.ALWAYS) { true },
                Migration.of(2f) { true },
            ),
            onMigrationComplete = {},
        )
    }

    private fun loadMainActivitySource(): String {
        val moduleRelative = Paths.get(
            "src/main/java/eu/kanade/tachiyomi/ui/main/MainActivity.kt",
        )
        val rootRelative = Paths.get(
            "app/src/main/java/eu/kanade/tachiyomi/ui/main/MainActivity.kt",
        )
        val sourcePath = when {
            Files.exists(moduleRelative) -> moduleRelative
            Files.exists(rootRelative) -> rootRelative
            else -> throw java.nio.file.NoSuchFileException(
                "Could not find MainActivity.kt from module or repo root paths",
            )
        }
        return String(Files.readAllBytes(sourcePath), UTF_8)
    }
}
