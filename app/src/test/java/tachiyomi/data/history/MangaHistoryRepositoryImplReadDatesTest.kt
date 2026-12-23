package tachiyomi.data.history

import eu.kanade.tachiyomi.data.backup.restore.restorers.InMemoryMangaDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.data.history.manga.MangaHistoryRepositoryImpl
import tachiyomi.domain.history.manga.interactor.GetMangaDailyActivity
import tachiyomi.domain.history.manga.model.MangaHistoryUpdate
import tachiyomi.domain.history.model.DailyActivity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class MangaHistoryRepositoryImplReadDatesTest {

    private val sundayNoon = Instant.parse("2026-12-20T12:00:00Z")
    private val mondayNoon = Instant.parse("2026-12-21T12:00:00Z")
    private val tuesdayNoon = Instant.parse("2026-12-22T12:00:00Z")

    @Test
    fun `only rows with a play date are returned`() = runTest {
        InMemoryMangaDb().use { db ->
            db.insertManga(id = 1, url = "/one", title = "One")
            db.insertManga(id = 2, url = "/two", title = "Two")
            db.insertChapter(id = 10, mangaId = 1, url = "/10")
            db.insertChapter(id = 11, mangaId = 1, url = "/11")
            db.insertChapter(id = 12, mangaId = 1, url = "/12")
            db.insertChapter(id = 13, mangaId = 1, url = "/13")
            db.insertChapter(id = 20, mangaId = 2, url = "/20")
            db.insertHistory(id = 1, chapterId = 10, lastRead = sundayNoon.toEpochMilli())
            db.insertHistory(id = 2, chapterId = 11, lastRead = mondayNoon.toEpochMilli())
            db.insertHistory(id = 3, chapterId = 12, lastRead = 0)
            db.driver.execute(
                null,
                "INSERT INTO history(_id, chapter_id, last_read, time_read) VALUES (4, 13, NULL, 0)",
                0,
            )
            db.insertHistory(id = 5, chapterId = 20, lastRead = tuesdayNoon.toEpochMilli())

            val dates = MangaHistoryRepositoryImpl(db.handler).getReadDates().first()

            assertEquals(listOf(sundayNoon, mondayNoon, tuesdayNoon), dates.map { it.toInstant() }.sorted())
        }
    }

    @Test
    fun `a title outside the library is included`() = runTest {
        InMemoryMangaDb().use { db ->
            db.insertManga(id = 1, url = "/one", title = "One")
            db.insertManga(id = 2, url = "/two", title = "Two", favorite = false)
            db.insertChapter(id = 10, mangaId = 1, url = "/10")
            db.insertChapter(id = 20, mangaId = 2, url = "/20")
            db.insertChapter(id = 21, mangaId = 2, url = "/21")
            db.insertHistory(id = 1, chapterId = 10, lastRead = sundayNoon.toEpochMilli())
            db.insertHistory(id = 2, chapterId = 20, lastRead = mondayNoon.toEpochMilli())
            db.insertHistory(id = 3, chapterId = 21, lastRead = tuesdayNoon.toEpochMilli())

            val dates = MangaHistoryRepositoryImpl(db.handler).getReadDates().first()

            assertEquals(listOf(sundayNoon, mondayNoon, tuesdayNoon), dates.map { it.toInstant() }.sorted())
        }
    }

    @Test
    fun `an upsert moves one chapter from Monday to Tuesday for an active collector`() = runTest {
        InMemoryMangaDb().use { db ->
            val monday = LocalDate.of(2026, 12, 21)
            val tuesday = LocalDate.of(2026, 12, 22)
            db.insertManga(id = 1, url = "/one", title = "One")
            db.insertChapter(id = 10, mangaId = 1, url = "/10")
            db.insertChapter(id = 11, mangaId = 1, url = "/11")
            db.insertHistory(id = 1, chapterId = 10, lastRead = mondayNoon.toEpochMilli())
            db.insertHistory(id = 2, chapterId = 11, lastRead = mondayNoon.toEpochMilli())
            val repository = MangaHistoryRepositoryImpl(db.handler)
            val activity = GetMangaDailyActivity(repository)
                .subscribe(tuesday, ZoneId.of("Europe/Warsaw"))
                .produceIn(backgroundScope)

            assertEquals(DailyActivity(mapOf(monday to 2), streakDays = 1), activity.receive())

            repository.upsertMangaHistory(
                MangaHistoryUpdate(
                    chapterId = 10,
                    readAt = Date.from(Instant.parse("2026-12-21T23:30:00Z")),
                    sessionReadDuration = 0,
                ),
            )

            assertEquals(DailyActivity(mapOf(monday to 1, tuesday to 1), streakDays = 2), activity.receive())
            activity.cancel()
        }
    }
}
