package eu.kanade.tachiyomi.data.migration

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MigrationJobSchedulerTest {

    @Test
    fun `an entry is busy while a job waits, runs or is blocked`() {
        isEntryBusy(listOf(WorkInfo.State.ENQUEUED)) shouldBe true
        isEntryBusy(listOf(WorkInfo.State.RUNNING)) shouldBe true
        isEntryBusy(listOf(WorkInfo.State.BLOCKED)) shouldBe true
        isEntryBusy(listOf(WorkInfo.State.SUCCEEDED, WorkInfo.State.RUNNING)) shouldBe true
    }

    @Test
    fun `an entry is free when its jobs are finished or it has none`() {
        isEntryBusy(emptyList()) shouldBe false
        isEntryBusy(
            listOf(WorkInfo.State.SUCCEEDED, WorkInfo.State.FAILED, WorkInfo.State.CANCELLED),
        ) shouldBe false
    }

    @Test
    fun `the tags of a job name the queue, both entries, the pair and the sequence`() {
        migrationJobTags(MigrationMedia.Manga, oldId = 1L, newId = 2L, sequence = 7L, replace = true) shouldBe setOf(
            "migration",
            "migration-manga-1",
            "migration-manga-2",
            "migration-manga-1-2",
            "migration-seq-7",
            "migration-mode-migrate",
        )
    }

    @Test
    fun `a Copy job carries the copy mode tag`() {
        migrationJobTags(MigrationMedia.Manga, oldId = 1L, newId = 2L, sequence = 7L, replace = false) shouldBe setOf(
            "migration",
            "migration-manga-1",
            "migration-manga-2",
            "migration-manga-1-2",
            "migration-seq-7",
            "migration-mode-copy",
        )
    }

    @Test
    fun `the mode of a job is read from its tags`() {
        migrationJobMode(setOf("migration", "migration-mode-migrate")) shouldBe true
        migrationJobMode(setOf("migration", "migration-mode-copy")) shouldBe false
        migrationJobMode(setOf("migration")) shouldBe null
    }

    @Test
    fun `jobs run in one unique chain that appends`() {
        WorkManagerMigrationJobScheduler.UNIQUE_NAME shouldBe "migration"
        WorkManagerMigrationJobScheduler.POLICY shouldBe ExistingWorkPolicy.APPEND_OR_REPLACE
    }

    @Test
    fun `the sequence of a job is read from its tags`() {
        migrationJobSequence(setOf("migration", "migration-seq-12", "other")) shouldBe 12L
        migrationJobSequence(setOf("migration")) shouldBe null
    }
}
