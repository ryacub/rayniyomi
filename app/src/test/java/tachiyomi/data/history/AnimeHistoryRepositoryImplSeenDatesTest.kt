package tachiyomi.data.history

import eu.kanade.tachiyomi.data.backup.restore.restorers.InMemoryAnimeDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.data.history.anime.AnimeHistoryRepositoryImpl
import tachiyomi.domain.history.anime.interactor.GetAnimeDailyActivity
import tachiyomi.domain.history.anime.model.AnimeHistoryUpdate
import tachiyomi.domain.history.model.DailyActivity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class AnimeHistoryRepositoryImplSeenDatesTest {

    private val sundayNoon = Instant.parse("2026-12-20T12:00:00Z")
    private val mondayNoon = Instant.parse("2026-12-21T12:00:00Z")
    private val tuesdayNoon = Instant.parse("2026-12-22T12:00:00Z")

    @Test
    fun `only rows with a play date are returned`() = runTest {
        InMemoryAnimeDb().use { db ->
            db.insertAnime(id = 1, url = "/one", title = "One")
            db.insertAnime(id = 2, url = "/two", title = "Two")
            db.insertEpisode(id = 10, animeId = 1, url = "/10")
            db.insertEpisode(id = 11, animeId = 1, url = "/11")
            db.insertEpisode(id = 12, animeId = 1, url = "/12")
            db.insertEpisode(id = 13, animeId = 1, url = "/13")
            db.insertEpisode(id = 20, animeId = 2, url = "/20")
            db.insertHistory(id = 1, episodeId = 10, lastSeen = sundayNoon.toEpochMilli())
            db.insertHistory(id = 2, episodeId = 11, lastSeen = mondayNoon.toEpochMilli())
            db.insertHistory(id = 3, episodeId = 12, lastSeen = 0)
            db.driver.execute(
                null,
                "INSERT INTO animehistory(_id, episode_id, last_seen) VALUES (4, 13, NULL)",
                0,
            )
            db.insertHistory(id = 5, episodeId = 20, lastSeen = tuesdayNoon.toEpochMilli())

            val dates = AnimeHistoryRepositoryImpl(db.handler).getSeenDates().first()

            assertEquals(listOf(sundayNoon, mondayNoon, tuesdayNoon), dates.map { it.toInstant() }.sorted())
        }
    }

    @Test
    fun `a title outside the library is included`() = runTest {
        InMemoryAnimeDb().use { db ->
            db.insertAnime(id = 1, url = "/one", title = "One")
            db.insertAnime(id = 2, url = "/two", title = "Two")
            db.driver.execute(null, "UPDATE animes SET favorite = 0 WHERE _id = 2", 0)
            db.insertEpisode(id = 10, animeId = 1, url = "/10")
            db.insertEpisode(id = 20, animeId = 2, url = "/20")
            db.insertEpisode(id = 21, animeId = 2, url = "/21")
            db.insertHistory(id = 1, episodeId = 10, lastSeen = sundayNoon.toEpochMilli())
            db.insertHistory(id = 2, episodeId = 20, lastSeen = mondayNoon.toEpochMilli())
            db.insertHistory(id = 3, episodeId = 21, lastSeen = tuesdayNoon.toEpochMilli())

            val dates = AnimeHistoryRepositoryImpl(db.handler).getSeenDates().first()

            assertEquals(listOf(sundayNoon, mondayNoon, tuesdayNoon), dates.map { it.toInstant() }.sorted())
        }
    }

    @Test
    fun `an upsert moves one episode from Monday to Tuesday for an active collector`() = runTest {
        InMemoryAnimeDb().use { db ->
            val monday = LocalDate.of(2026, 12, 21)
            val tuesday = LocalDate.of(2026, 12, 22)
            db.insertAnime(id = 1, url = "/one", title = "One")
            db.insertEpisode(id = 10, animeId = 1, url = "/10")
            db.insertEpisode(id = 11, animeId = 1, url = "/11")
            db.insertHistory(id = 1, episodeId = 10, lastSeen = mondayNoon.toEpochMilli())
            db.insertHistory(id = 2, episodeId = 11, lastSeen = mondayNoon.toEpochMilli())
            val repository = AnimeHistoryRepositoryImpl(db.handler)
            val activity = GetAnimeDailyActivity(repository)
                .subscribe(tuesday, ZoneId.of("Europe/Warsaw"))
                .produceIn(backgroundScope)

            assertEquals(DailyActivity(mapOf(monday to 2), streakDays = 1), activity.receive())

            repository.upsertAnimeHistory(
                AnimeHistoryUpdate(episodeId = 10, seenAt = Date.from(Instant.parse("2026-12-21T23:30:00Z"))),
            )

            assertEquals(DailyActivity(mapOf(monday to 1, tuesday to 1), streakDays = 2), activity.receive())
            activity.cancel()
        }
    }
}
