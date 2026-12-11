package tachiyomi.data.items.chapter

import app.cash.sqldelight.db.SqlDriver
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.data.recovery.exec
import tachiyomi.data.recovery.inMemoryDriver
import tachiyomi.data.recovery.strings

class ChapterTotalPagesMigrationTest {

    @Test
    fun `a new database has a nullable total pages column on chapters`() {
        val driver = inMemoryDriver().also { Database.Schema.create(it) }
        try {
            assertTrue(
                "total_pages INTEGER 0" in driver.chapterColumns(),
                "chapters must have a nullable total_pages column, got ${driver.chapterColumns()}",
            )
        } finally {
            driver.close()
        }
    }

    @Test
    fun `the migration adds a null total pages to existing chapters and matches a new database`() {
        val fresh = inMemoryDriver().also { Database.Schema.create(it) }
        val driver = inMemoryDriver().also { Database.Schema.create(it) }
        try {
            driver.exec("ALTER TABLE chapters DROP COLUMN total_pages")
            driver.exec(
                "INSERT INTO mangas(_id, source, url, title, status, favorite, initialized, " +
                    "viewer, chapter_flags, cover_last_modified, date_added) " +
                    "VALUES (1, 1, '/series/1', 'Series', 0, 1, 1, 0, 0, 0, 0)",
            )
            driver.exec(
                "INSERT INTO chapters(_id, manga_id, url, name, read, bookmark, last_page_read, " +
                    "chapter_number, source_order, date_fetch, date_upload) " +
                    "VALUES (1, 1, '/ch/1', '1', 0, 0, 4, 1.0, 0, 0, 0)",
            )

            Database.Schema.migrate(driver, oldVersion = 43, newVersion = 44)

            assertEquals(listOf("4"), driver.strings("SELECT last_page_read FROM chapters WHERE _id = 1"))
            assertEquals(listOf<String?>(null), driver.strings("SELECT total_pages FROM chapters WHERE _id = 1"))
            assertEquals(fresh.chapterColumns(), driver.chapterColumns())
        } finally {
            driver.close()
            fresh.close()
        }
    }

    private fun SqlDriver.chapterColumns(): List<String?> = strings(
        "SELECT name || ' ' || type || ' ' || \"notnull\" FROM pragma_table_info('chapters')",
    )
}
