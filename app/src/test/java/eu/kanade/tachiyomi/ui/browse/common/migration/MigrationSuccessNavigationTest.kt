package eu.kanade.tachiyomi.ui.browse.common.migration

import eu.kanade.tachiyomi.data.migration.MigrationMedia
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MigrationSuccessNavigationTest {

    private val old = 1L
    private val new = 2L

    private fun step(caller: MigrationCaller, media: MigrationMedia) = migrationSuccessStep(caller, media, old, new)

    @Test
    fun `manga MigrationSearch gives its step`() {
        step(MigrationCaller.MigrationSearch, MigrationMedia.Manga) shouldBe
            MigrationSuccessStep.ReplaceWithEntry(MigrationMedia.Manga, new, popIfEntryOnTop = true)
    }

    @Test
    fun `manga SourceSearch gives its step`() {
        step(MigrationCaller.SourceSearch, MigrationMedia.Manga) shouldBe
            MigrationSuccessStep.OpenBrowseThenPush(MigrationMedia.Manga, new)
    }

    @Test
    fun `manga SeasonSelect gives its step`() {
        step(MigrationCaller.SeasonSelect, MigrationMedia.Manga) shouldBe MigrationSuccessStep.DismissDialog
    }

    @Test
    fun `manga EntryDuplicate gives its step`() {
        step(MigrationCaller.EntryDuplicate, MigrationMedia.Manga) shouldBe
            MigrationSuccessStep.ReplaceWithEntry(MigrationMedia.Manga, new, popIfEntryOnTop = false)
    }

    @Test
    fun `manga HistoryDuplicate pushes the new entry`() {
        step(MigrationCaller.HistoryDuplicate, MigrationMedia.Manga) shouldBe
            MigrationSuccessStep.PushEntry(MigrationMedia.Manga, new)
    }

    @Test
    fun `manga BrowseSourceDuplicate gives its step`() {
        step(MigrationCaller.BrowseSourceDuplicate, MigrationMedia.Manga) shouldBe MigrationSuccessStep.DismissDialog
    }

    @Test
    fun `anime MigrationSearch gives its step`() {
        step(MigrationCaller.MigrationSearch, MigrationMedia.Anime) shouldBe
            MigrationSuccessStep.ReplaceWithEntry(MigrationMedia.Anime, new, popIfEntryOnTop = true)
    }

    @Test
    fun `anime SourceSearch gives its step`() {
        step(MigrationCaller.SourceSearch, MigrationMedia.Anime) shouldBe
            MigrationSuccessStep.OpenBrowseThenPush(MigrationMedia.Anime, new)
    }

    @Test
    fun `anime SeasonSelect gives its step`() {
        step(MigrationCaller.SeasonSelect, MigrationMedia.Anime) shouldBe MigrationSuccessStep.DismissDialog
    }

    @Test
    fun `anime EntryDuplicate gives its step`() {
        step(MigrationCaller.EntryDuplicate, MigrationMedia.Anime) shouldBe
            MigrationSuccessStep.ReplaceWithEntry(MigrationMedia.Anime, new, popIfEntryOnTop = false)
    }

    @Test
    fun `anime HistoryDuplicate pushes the new entry`() {
        step(MigrationCaller.HistoryDuplicate, MigrationMedia.Anime) shouldBe
            MigrationSuccessStep.PushEntry(MigrationMedia.Anime, new)
    }

    @Test
    fun `anime BrowseSourceDuplicate gives its step`() {
        step(MigrationCaller.BrowseSourceDuplicate, MigrationMedia.Anime) shouldBe MigrationSuccessStep.DismissDialog
    }
}
