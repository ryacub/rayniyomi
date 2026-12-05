package eu.kanade.tachiyomi.ui.browse.anime.migration.search

import eu.kanade.tachiyomi.data.migration.AnimeMigrationRequest
import eu.kanade.tachiyomi.data.migration.AnimeMigrator
import eu.kanade.tachiyomi.data.migration.MigrationResult
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.anime.model.Anime

class MigrateAnimeDialogScreenModelTest {

    private val oldAnime = Anime.create().copy(id = 1L, source = 10L, title = "Old", dateAdded = 7_000L)
    private val newAnime = Anime.create().copy(id = 2L, source = 20L, title = "New")
    private val migrator = mockk<AnimeMigrator>()
    private val model = MigrateAnimeDialogScreenModel(
        migrator = migrator,
        scheduler = mockk(),
        notifier = mockk(),
        preferenceStore = mockk<PreferenceStore>(relaxed = true),
    )

    @Test
    fun `a failed migration leaves the migrating state off`() = runTest {
        coEvery { migrator.migrate(any()) } returns MigrationResult.Failure("offline")

        model.migrateAnime(oldAnime, newAnime, replace = true, flags = 3, savedFlags = 3) shouldBe false

        model.state.value.isMigrating shouldBe false
    }

    @Test
    fun `a Migrate request carries the old date added and a Copy request a new one`() = runTest {
        val request = slot<AnimeMigrationRequest>()
        coEvery { migrator.migrate(capture(request)) } returns MigrationResult.Success

        model.migrateAnime(oldAnime, newAnime, replace = true, flags = 3, savedFlags = 3) shouldBe true
        request.captured.newDateAdded shouldBe 7_000L

        model.migrateAnime(oldAnime, newAnime, replace = false, flags = 3, savedFlags = 3) shouldBe true
        (request.captured.newDateAdded > 7_000L) shouldBe true
    }
}
