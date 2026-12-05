package eu.kanade.tachiyomi.ui.browse.manga.migration.search

import eu.kanade.tachiyomi.data.migration.MangaMigrationRequest
import eu.kanade.tachiyomi.data.migration.MangaMigrator
import eu.kanade.tachiyomi.data.migration.MigrationResult
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.manga.model.Manga

class MigrateMangaDialogScreenModelTest {

    private val oldManga = Manga.create().copy(id = 1L, source = 10L, title = "Old", dateAdded = 7_000L)
    private val newManga = Manga.create().copy(id = 2L, source = 20L, title = "New")
    private val migrator = mockk<MangaMigrator>()
    private val model = MigrateMangaDialogScreenModel(
        migrator = migrator,
        scheduler = mockk(),
        notifier = mockk(),
        sourceLinkRepository = mockk(),
        preferenceStore = mockk<PreferenceStore>(relaxed = true),
    )

    @Test
    fun `a failed migration leaves the migrating state off`() = runTest {
        coEvery { migrator.migrate(any()) } returns MigrationResult.Failure("offline")

        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3) shouldBe false

        model.state.value.isMigrating shouldBe false
    }

    @Test
    fun `a Migrate request carries the old date added and a Copy request a new one`() = runTest {
        val request = slot<MangaMigrationRequest>()
        coEvery { migrator.migrate(capture(request)) } returns MigrationResult.Success

        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3) shouldBe true
        request.captured.newDateAdded shouldBe 7_000L

        model.migrateManga(oldManga, newManga, replace = false, flags = 3, savedFlags = 3) shouldBe true
        (request.captured.newDateAdded > 7_000L) shouldBe true
    }
}
