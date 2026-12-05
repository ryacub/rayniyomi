package eu.kanade.presentation.browse.migration

import eu.kanade.tachiyomi.data.migration.MigrationJobState
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MigrationProgressKindTest {

    @Test
    fun `a running or first waiting job shows the active wording for its mode`() {
        migrationProgressKind(MigrationJobState.Running, replace = true) shouldBe MigrationProgressKind.Migrating
        migrationProgressKind(MigrationJobState.Running, replace = false) shouldBe MigrationProgressKind.Copying
        migrationProgressKind(MigrationJobState.Waiting(0), replace = false) shouldBe MigrationProgressKind.Copying
    }

    @Test
    fun `a job that waits behind others shows the waiting wording`() {
        migrationProgressKind(MigrationJobState.Waiting(2), replace = true) shouldBe
            MigrationProgressKind.WaitingToMigrate
        migrationProgressKind(MigrationJobState.Waiting(1), replace = false) shouldBe
            MigrationProgressKind.WaitingToCopy
    }

    @Test
    fun `an idle or finished job shows no progress`() {
        migrationProgressKind(null, replace = null) shouldBe null
        migrationProgressKind(MigrationJobState.Failed("x"), replace = true) shouldBe null
    }
}
