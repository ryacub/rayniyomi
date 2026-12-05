package eu.kanade.tachiyomi.data.migration

import androidx.work.Data
import androidx.work.workDataOf
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MigrationJobDataTest {

    private val request = MigrationJobRequest(
        media = MigrationMedia.Manga,
        oldId = 1L,
        newId = 2L,
        title = "New",
        replace = true,
        flags = 0b10011,
        oldDateAdded = 7_000L,
        oldItemFlags = 3L,
        oldViewerFlags = 5L,
        newDateAdded = 7_000L,
        linkOtherId = 9L,
    )

    @Test
    fun `output keys never repeat an input key and all start with out_`() {
        (MigrationJobData.inputKeys intersect MigrationJobData.outputKeys) shouldBe emptySet()
        MigrationJobData.outputKeys.all { it.startsWith("out_") } shouldBe true
    }

    @Test
    fun `a request survives a round trip through Data`() {
        MigrationJobData.fromData(MigrationJobData.toData(request)) shouldBe request
        val withoutLink = request.copy(media = MigrationMedia.Anime, linkOtherId = null)
        MigrationJobData.fromData(MigrationJobData.toData(withoutLink)) shouldBe withoutLink
    }

    @Test
    fun `a request writes exactly the input keys`() {
        MigrationJobData.toData(request).keyValueMap.keys shouldBe MigrationJobData.inputKeys
    }

    @Test
    fun `a result writes only output keys`() {
        MigrationJobData.outputOf(MigrationResult.Success).keyValueMap.keys.all {
            it in MigrationJobData.outputKeys
        } shouldBe true
        MigrationJobData.outputOf(MigrationResult.Failure("boom")).keyValueMap.keys.all {
            it in MigrationJobData.outputKeys
        } shouldBe true
    }

    @Test
    fun `WorkInfo states map to job states`() {
        val failed = MigrationJobData.outputOf(MigrationResult.Failure("boom"))
        val succeeded = MigrationJobData.outputOf(MigrationResult.Success)

        migrationJobState(androidx.work.WorkInfo.State.ENQUEUED, Data.EMPTY, newId = 2L, position = 3) shouldBe
            MigrationJobState.Waiting(3)
        migrationJobState(androidx.work.WorkInfo.State.BLOCKED, Data.EMPTY, newId = 2L, position = 1) shouldBe
            MigrationJobState.Waiting(1)
        migrationJobState(androidx.work.WorkInfo.State.RUNNING, Data.EMPTY, newId = 2L, position = 0) shouldBe
            MigrationJobState.Running
        migrationJobState(androidx.work.WorkInfo.State.SUCCEEDED, succeeded, newId = 2L, position = 0) shouldBe
            MigrationJobState.Succeeded(2L)
        migrationJobState(androidx.work.WorkInfo.State.SUCCEEDED, failed, newId = 2L, position = 0) shouldBe
            MigrationJobState.Failed("boom")
        migrationJobState(androidx.work.WorkInfo.State.FAILED, workDataOf(), newId = 2L, position = 0) shouldBe
            MigrationJobState.Failed("The migration did not finish")
        migrationJobState(androidx.work.WorkInfo.State.CANCELLED, workDataOf(), newId = 2L, position = 0) shouldBe
            MigrationJobState.Failed("The migration did not finish")
    }
}
