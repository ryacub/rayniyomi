package eu.kanade.tachiyomi.ui.recovery

import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.test.VirtualTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.data.recovery.MangaRecoveryApplierImpl
import tachiyomi.data.recovery.MangaRecoveryDb
import tachiyomi.data.recovery.MangaRecoveryRepositoryImpl
import tachiyomi.data.recovery.claim
import tachiyomi.domain.recovery.RecoveryPreparer
import tachiyomi.domain.recovery.RecoverySourceSearch
import tachiyomi.domain.recovery.model.NewRecoveryEntry
import tachiyomi.domain.recovery.model.RecoveryApplyRequest
import tachiyomi.domain.recovery.model.RecoveryApplyResult
import tachiyomi.domain.recovery.model.RecoveryCandidate
import tachiyomi.domain.recovery.model.RecoveryDestination
import tachiyomi.domain.recovery.model.RecoveryEntry
import tachiyomi.domain.recovery.model.RecoveryIdentity
import tachiyomi.domain.recovery.model.RecoveryItem
import tachiyomi.domain.recovery.model.RecoveryItemPair
import tachiyomi.domain.recovery.model.RecoverySession
import tachiyomi.domain.recovery.model.RecoveryState
import tachiyomi.domain.recovery.repository.RecoveryApplier
import java.util.concurrent.Executors

class RecoveryScreenModelTest {

    private val vt = VirtualTime()

    @BeforeEach
    fun setUp() = vt.setUpMain()

    @AfterEach
    fun tearDown() = vt.tearDownMain()

    private class FakeBackend(
        db: MangaRecoveryDb,
        private val originalsList: List<RecoveryOriginal>,
        override val search: RecoverySourceSearch,
        private val seasonCandidates: Set<String> = emptySet(),
        applier: RecoveryApplier? = null,
        private val previewGate: suspend (RecoveryCandidate) -> Unit = {},
    ) : RecoveryBackend {
        override val repository = MangaRecoveryRepositoryImpl(db.handler)
        override val applier: RecoveryApplier = applier ?: MangaRecoveryApplierImpl(db.handler)
        override val preparer = object : RecoveryPreparer {
            override suspend fun identities(originalIds: List<Long>) =
                originalIds.associateWith { RecoveryIdentity(sourceId = 1, url = "url-$it") }

            override suspend fun prepare(entry: RecoveryEntry, session: RecoverySession) = RecoveryApplyRequest(
                entryId = entry.id,
                runToken = checkNotNull(entry.runToken),
                originalId = entry.originalId,
                destination = destination(checkNotNull(entry.choice)),
                pairs = entry.pairs,
                tracks = emptyList(),
                keepOriginal = session.keepOriginal,
                now = 5_000,
            )
        }
        val coverCopies = mutableListOf<Long>()

        private fun destination(candidate: RecoveryCandidate) = RecoveryDestination(
            sourceId = candidate.sourceId,
            url = candidate.url,
            title = candidate.title,
            items = listOf(RecoveryItem("d1", "Chapter 1", 1.0), RecoveryItem("d2", "Chapter 2", 2.0)),
            seasons = candidate.url in seasonCandidates,
        )

        override suspend fun originals(sourceId: Long?, originalIds: List<Long>) = if (originalIds.isEmpty()) {
            originalsList
        } else {
            originalIds.map { id ->
                originalsList.firstOrNull { it.id == id } ?: RecoveryOriginal(id, "Title $id", null, 1, false)
            }
        }

        override suspend fun destinationSources(excludeSourceIds: Set<Long>) = listOf(
            RecoverySourceOption(1, "Broken", "en"),
            RecoverySourceOption(20, "Source A", "en"),
            RecoverySourceOption(30, "Source B", "en"),
        ).filter { it.id !in excludeSourceIds }

        override suspend fun preview(originalId: Long, candidate: RecoveryCandidate): RecoveryPreview {
            previewGate(candidate)
            return previewOf(candidate)
        }

        private fun previewOf(candidate: RecoveryCandidate) = RecoveryPreview(
            destination = destination(candidate),
            pairs = listOf(RecoveryItemPair("o1", "d1")),
            originalItemCount = 2,
        )

        override suspend fun copyCover(originalId: Long, destinationId: Long) {
            coverCopies += destinationId
        }
    }

    private fun original(id: Long, seasons: Boolean = false) =
        RecoveryOriginal(id = id, title = "Title $id", thumbnailUrl = null, sourceId = 1, seasons = seasons)

    private fun results(vararg urls: String) = RecoverySourceSearch { sourceId, _ ->
        if (sourceId == 20L) urls.map { RecoveryCandidate(20, it, it) } else emptyList()
    }

    private fun MangaRecoveryDb.seed(vararg ids: Long) {
        ids.forEach { insertManga(it) }
        ids.forEach { insertChapter(it * 10 + 1, it, "o1", 1.0, read = true) }
    }

    private val models = mutableListOf<RecoveryScreenModel>()

    private fun model(backend: RecoveryBackend, sourceId: Long? = 1) =
        RecoveryScreenModel(
            RecoveryMedia.MANGA,
            sourceId,
            emptyList(),
            backend,
            now = { 1_000 },
            ioDispatcher = vt.io,
        ).also(models::add)

    private suspend inline fun withDb(block: (MangaRecoveryDb) -> Unit) {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { databaseDispatcher ->
            MangaRecoveryDb(queryDispatcher = databaseDispatcher).use { db ->
                try {
                    block(db)
                } finally {
                    models.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
                    models.clear()
                }
            }
        }
    }

    private suspend fun RecoveryScreenModel.awaitState(predicate: (RecoveryScreenModel.State) -> Boolean) =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first(predicate) } }

    @Test
    fun `an unfinished session resumes at review instead of starting over`() = runTest {
        withDb { db ->
            db.seed(1)
            val backend = FakeBackend(db, listOf(original(1)), results())
            val sessionId = backend.repository.createSession(
                listOf(20L),
                true,
                listOf(NewRecoveryEntry(1, "Title 1", RecoveryState.NEEDS_REVIEW)),
                500,
            )

            val model = model(backend)
            val state = model.awaitState { it.step == RecoveryScreenModel.Step.Review }

            assertEquals(sessionId, state.sessionId)
        }
    }

    @Test
    fun `find replacements searches all selected titles once and marks season titles unsupported`() = runTest {
        withDb { db ->
            db.seed(1, 2, 3)
            val queries = mutableListOf<String>()
            val search = RecoverySourceSearch { sourceId, query ->
                synchronized(queries) { if (sourceId == 20L) queries += query }
                listOf(RecoveryCandidate(sourceId, "/$query", query))
            }
            val backend = FakeBackend(db, listOf(original(1), original(2, seasons = true), original(3)), search)
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Select }

            model.toggleSource(20)
            model.toggleOriginal(3)
            model.findReplacements()
            val state = model.awaitState { s ->
                s.step == RecoveryScreenModel.Step.Review && s.entries.isNotEmpty() &&
                    s.busy == null
            }

            assertEquals(listOf("Title 1"), queries)
            assertEquals(
                listOf(RecoveryState.NEEDS_REVIEW, RecoveryState.UNSUPPORTED),
                state.entries.sortedBy { it.originalId }.map { it.state },
            )
        }
    }

    @Test
    fun `a previewed candidate proposes pairs and approval makes the row ready`() = runTest {
        withDb { db ->
            db.seed(1)
            val backend = FakeBackend(db, listOf(original(1)), results("/m/1"))
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Select }
            model.toggleSource(20)
            model.findReplacements()
            val entry = model.awaitState { s ->
                s.entries.any { it.state == RecoveryState.NEEDS_REVIEW }
            }.entries.single()

            model.choose(entry.id, entry.candidates.single())
            val previewed = model.awaitState { entry.id in it.previews }
            model.approve(entry.id)
            val approved = model.awaitState { s -> s.entries.single().state == RecoveryState.READY }

            assertEquals(listOf(RecoveryItemPair("o1", "d1")), previewed.previews.getValue(entry.id).pairs)
            assertEquals(RecoveryCandidate(20, "/m/1", "/m/1"), approved.entries.single().choice)
            assertEquals(listOf(RecoveryItemPair("o1", "d1")), approved.entries.single().pairs)
        }
    }

    @Test
    fun `a season-type candidate cannot be approved`() = runTest {
        withDb { db ->
            db.seed(1)
            val backend = FakeBackend(db, listOf(original(1)), results("/s/1"), seasonCandidates = setOf("/s/1"))
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Select }
            model.toggleSource(20)
            model.findReplacements()
            val entry = model.awaitState { s ->
                s.entries.any { it.state == RecoveryState.NEEDS_REVIEW }
            }.entries.single()

            model.choose(entry.id, entry.candidates.single())
            val previewed = model.awaitState { entry.id in it.previews }
            model.approve(entry.id)

            assertFalse(previewed.canApprove(entry.id))
            assertEquals(RecoveryState.NEEDS_REVIEW, backend.repository.getEntries(entry.sessionId).single().state)
        }
    }

    @Test
    fun `apply shows a partial batch as partial and copies covers for completed rows`() = runTest {
        withDb { db ->
            db.seed(1, 2)
            val backend = FakeBackend(db, listOf(original(1), original(2)), results("/m/x"))
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Select }
            model.toggleSource(20)
            model.findReplacements()
            val entries = model.awaitState { s ->
                s.busy == null &&
                    s.entries.size == 2 &&
                    s.entries.all { it.state == RecoveryState.NEEDS_REVIEW }
            }.entries
            val first = entries.single { it.originalId == 1L }
            model.choose(first.id, first.candidates.single())
            model.awaitState { first.id in it.previews }
            model.approve(first.id)
            model.awaitState { s -> s.busy == null && s.entries.any { it.state == RecoveryState.READY } }

            model.applySelected()
            val result = model.awaitState { it.step == RecoveryScreenModel.Step.Result }

            assertEquals(1, result.summary.completed)
            assertEquals(1, result.summary.unresolved)
            assertFalse(result.summary.fullyRecovered)
            assertEquals(1, backend.coverCopies.size)
        }
    }

    @Test
    fun `cancel during apply keeps finished rows and leaves the rest resumable`() = runTest {
        withDb { db ->
            db.seed(1)
            val started = CompletableDeferred<Unit>()
            val blocking = RecoveryApplier {
                started.complete(Unit)
                awaitCancellation()
            }
            val backend = FakeBackend(db, listOf(original(1)), results("/m/1"), applier = blocking)
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Select }
            model.toggleSource(20)
            model.findReplacements()
            val entry = model.awaitState { s ->
                s.entries.any { it.state == RecoveryState.NEEDS_REVIEW }
            }.entries.single()
            model.choose(entry.id, entry.candidates.single())
            model.awaitState { entry.id in it.previews }
            model.approve(entry.id)
            model.awaitState { s -> s.busy == null && s.entries.single().state == RecoveryState.READY }

            model.applySelected()
            started.await()
            model.cancel()
            val state = model.awaitState { s ->
                s.busy == null && s.entries.single().state == RecoveryState.INTERRUPTED
            }

            assertTrue(state.summary.unresolved == 1)
            assertEquals(1, state.applicableCount)
        }
    }

    @Test
    fun `a manual search replaces the candidates of one row only`() = runTest {
        withDb { db ->
            db.seed(1, 2)
            val search = RecoverySourceSearch { sourceId, query ->
                if (sourceId == 20L) listOf(RecoveryCandidate(20, "/q/$query", query)) else emptyList()
            }
            val backend = FakeBackend(db, listOf(original(1), original(2)), search)
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Select }
            model.toggleSource(20)
            val retry = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
                val entries = model.state.first { state ->
                    state.busy == null &&
                        state.entries.size == 2 &&
                        state.entries.all { it.state == RecoveryState.NEEDS_REVIEW }
                }.entries
                model.searchAgain(entries.single { it.originalId == 1L }.id, "Other name")
            }
            model.findReplacements()
            retry.join()
            val state = model.awaitState { state ->
                state.entries.single { it.originalId == 1L }.candidates.firstOrNull()?.title ==
                    "Other name" &&
                    state.busy == null
            }

            assertEquals(listOf("Title 2"), state.entries.single { it.originalId == 2L }.candidates.map { it.title })
        }
    }

    private fun entry(id: Long, state: RecoveryState, choice: RecoveryCandidate? = null) = RecoveryEntry(
        id = id,
        sessionId = 1,
        originalId = id,
        selected = true,
        state = state,
        searchQuery = "Title $id",
        candidates = emptyList(),
        searchErrors = emptyMap(),
        choice = choice,
        pairs = emptyList(),
        resultId = null,
        error = null,
        runToken = null,
    )

    private suspend fun RecoveryScreenModel.approveOnlyRow(): RecoveryEntry {
        awaitState { it.step == RecoveryScreenModel.Step.Select }
        toggleSource(20)
        findReplacements()
        val entry = awaitState { s -> s.entries.any { it.state == RecoveryState.NEEDS_REVIEW } }.entries.single()
        choose(entry.id, entry.candidates.first())
        awaitState { entry.id in it.previews }
        approve(entry.id)
        awaitState { s -> s.busy == null && s.entries.single().state == RecoveryState.READY }
        return entry
    }

    @Test
    fun `an open session for other titles does not take over a new recovery`() = runTest {
        withDb { db ->
            db.seed(1, 9)
            val backend = FakeBackend(db, listOf(original(1)), results())
            backend.repository.createSession(
                listOf(20L),
                true,
                listOf(NewRecoveryEntry(9, "Title 9", RecoveryState.MISSING)),
                500,
            )

            val state = model(backend).awaitState { it.step != RecoveryScreenModel.Step.Loading }

            assertEquals(RecoveryScreenModel.Step.Select, state.step)
            assertEquals(null, state.sessionId)
        }
    }

    @Test
    fun `reopening after a process death frees rows the old process left running`() = runTest {
        withDb { db ->
            db.seed(1)
            val backend = FakeBackend(db, listOf(original(1)), results())
            val sessionId = backend.repository.createSession(
                listOf(20L),
                true,
                listOf(NewRecoveryEntry(1, "Title 1", RecoveryState.NEEDS_REVIEW)),
                500,
            )
            db.driver.claim(backend.repository.getEntries(sessionId).map { it.id }, RecoveryState.APPLYING, "old")

            val state = model(backend).awaitState {
                it.step == RecoveryScreenModel.Step.Review && it.entries.isNotEmpty()
            }

            assertEquals(RecoveryState.INTERRUPTED, state.entries.single().state)
        }
    }

    @Test
    fun `a resumed session names every row by its title`() = runTest {
        withDb { db ->
            db.seed(1, 2)
            val backend = FakeBackend(db, listOf(original(1)), results())
            backend.repository.createSession(
                listOf(20L),
                true,
                listOf(
                    NewRecoveryEntry(1, "Title 1", RecoveryState.NEEDS_REVIEW),
                    NewRecoveryEntry(2, "Edited query", RecoveryState.NEEDS_REVIEW),
                ),
                500,
            )

            val state = model(backend).awaitState { it.step == RecoveryScreenModel.Step.Review }

            assertEquals("Title 2", state.titles[2L])
        }
    }

    @Test
    fun `the sources of the titles being recovered are not offered as destinations`() = runTest {
        withDb { db ->
            db.seed(1)
            val backend = FakeBackend(db, listOf(original(1)), results())

            val state = model(backend, sourceId = null).awaitState { it.step == RecoveryScreenModel.Step.Select }

            assertEquals(listOf(20L, 30L), state.sources.map { it.id })
        }
    }

    @Test
    fun `a slow preview of an earlier choice never replaces the preview of the current choice`() = runTest {
        withDb { db ->
            db.seed(1)
            val release = CompletableDeferred<Unit>()
            val backend = FakeBackend(
                db,
                listOf(original(1)),
                results("/m/a", "/m/b"),
                previewGate = { if (it.url == "/m/a") release.await() },
            )
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Select }
            model.toggleSource(20)
            model.findReplacements()
            val entry = model.awaitState { s ->
                s.entries.any { it.state == RecoveryState.NEEDS_REVIEW }
            }.entries.single()
            val (first, second) = entry.candidates

            model.choose(entry.id, first)
            runCurrent()
            model.choose(entry.id, second)
            model.awaitState { it.previews[entry.id]?.destination?.url == "/m/b" }
            release.complete(Unit)
            runCurrent()

            val state = model.state.value
            assertEquals("/m/b", state.previews.getValue(entry.id).destination.url)
            assertTrue(state.canApprove(entry.id))
        }
    }

    @Test
    fun `a preview of another candidate does not allow approval`() {
        val chosen = RecoveryCandidate(20, "/m/b", "B")
        val other = RecoveryCandidate(20, "/m/a", "A")
        val state = RecoveryScreenModel.State(
            entries = listOf(entry(1, RecoveryState.NEEDS_REVIEW)),
            chosen = mapOf(1L to chosen),
            previews = mapOf(
                1L to RecoveryPreview(
                    destination = RecoveryDestination(other.sourceId, other.url, other.title, emptyList()),
                    pairs = emptyList(),
                    originalItemCount = 0,
                ),
            ),
        )

        assertFalse(state.canApprove(1))
    }

    @Test
    fun `a batch with a skipped row is not reported as fully recovered`() {
        val state = RecoveryScreenModel.State(
            entries = listOf(entry(1, RecoveryState.COMPLETED), entry(2, RecoveryState.SKIPPED)),
        )

        assertFalse(state.summary.fullyRecovered)
    }

    @Test
    fun `an unexpected apply error ends the work, frees the row, and reports the error`() = runTest {
        withDb { db ->
            db.seed(1)
            val failing = RecoveryApplier { throw IllegalStateException("disk full") }
            val backend = FakeBackend(db, listOf(original(1)), results("/m/1"), applier = failing)
            val model = model(backend)
            val entry = model.approveOnlyRow()

            model.applySelected()
            val state = model.awaitState { it.busy == null && it.workError != null }

            assertEquals("disk full", state.workError)
            assertEquals(RecoveryState.INTERRUPTED, backend.repository.getEntries(entry.sessionId).single().state)
        }
    }

    @Test
    fun `a resumed session reports the requested titles it does not hold`() = runTest {
        withDb { db ->
            db.seed(1, 2)
            val backend = FakeBackend(db, listOf(original(1), original(2)), results())
            backend.repository.createSession(
                listOf(20L),
                true,
                listOf(NewRecoveryEntry(1, "Title 1", RecoveryState.NEEDS_REVIEW)),
                500,
            )

            val state = model(backend).awaitState { it.step == RecoveryScreenModel.Step.Review }

            assertEquals(1, state.notInSession)
        }
    }

    @Test
    fun `searching the remaining titles finds matches for rows whose search stopped`() = runTest {
        withDb { db ->
            db.seed(1)
            val backend = FakeBackend(db, listOf(original(1)), results("/m/1"))
            backend.repository.createSession(
                listOf(20L),
                true,
                listOf(NewRecoveryEntry(1, "Title 1", RecoveryState.INTERRUPTED)),
                500,
            )
            val model = model(backend)
            model.awaitState { it.step == RecoveryScreenModel.Step.Review && it.entries.isNotEmpty() }

            model.searchRemaining()
            val state = model.awaitState { s ->
                s.busy == null && s.entries.single().state == RecoveryState.NEEDS_REVIEW
            }

            assertEquals(listOf("/m/1"), state.entries.single().candidates.map { it.url })
        }
    }

    private suspend fun RecoveryScreenModel.chooseAndApprove(entryId: Long, url: String) {
        val candidate = state.value.entries.single { it.id == entryId }.candidates.single { it.url == url }
        choose(entryId, candidate)
        awaitState { entryId in it.previews && it.chosen[entryId] == candidate }
        approve(entryId)
        awaitState { s -> s.busy == null && s.entries.single { it.id == entryId }.state == RecoveryState.READY }
    }

    private suspend fun RecoveryScreenModel.approveAbSkipC(): List<RecoveryEntry> {
        awaitState { it.step == RecoveryScreenModel.Step.Select }
        toggleSource(20)
        findReplacements()
        val entries = awaitState { s ->
            s.busy == null && s.entries.size == 3 && s.entries.all { it.state == RecoveryState.NEEDS_REVIEW }
        }.entries
        val a = entries.single { it.originalId == 1L }
        val b = entries.single { it.originalId == 2L }
        val c = entries.single { it.originalId == 3L }
        chooseAndApprove(a.id, "/m/1")
        chooseAndApprove(b.id, "/m/2")
        skip(c.id)
        awaitState { s -> s.entries.single { it.id == c.id }.state == RecoveryState.SKIPPED }
        return listOf(a, b, c)
    }

    private fun failingB(
        db: MangaRecoveryDb,
        applied: MutableList<RecoveryApplyRequest>,
        failures: Int = 1,
        retryGate: CompletableDeferred<Unit>? = null,
    ): RecoveryApplier {
        val real = MangaRecoveryApplierImpl(db.handler)
        val repository = MangaRecoveryRepositoryImpl(db.handler)
        var attempts = 0
        return RecoveryApplier { request ->
            applied += request
            if (request.originalId != 2L) return@RecoveryApplier real.apply(request)
            attempts++
            if (attempts == 2) retryGate?.await()
            if (attempts <= failures) {
                repository.failRun(request.entryId, request.runToken, "boom")
                RecoveryApplyResult.Failed("boom")
            } else {
                real.apply(request)
            }
        }
    }

    @Test
    fun `changing a failed match from review completes it without applying finished rows again`() = runTest {
        withDb { db ->
            db.seed(1, 2, 3)
            val applied = mutableListOf<RecoveryApplyRequest>()
            val backend = FakeBackend(
                db,
                listOf(original(1), original(2), original(3)),
                results("/m/1", "/m/2", "/m/3"),
                applier = failingB(db, applied),
            )
            val model = model(backend)
            val (a, b, c) = model.approveAbSkipC()

            model.applySelected()
            val result = model.awaitState { it.step == RecoveryScreenModel.Step.Result && it.busy == null }
            val completedA = result.entries.single { it.id == a.id }
            assertEquals(RecoveryState.COMPLETED, completedA.state)
            assertEquals(RecoveryState.FAILED, result.entries.single { it.id == b.id }.state)

            model.reviewUnresolved()
            val review = model.awaitState { it.step == RecoveryScreenModel.Step.Review }
            assertEquals(result.sessionId, review.sessionId)

            model.reopen(b.id)
            model.awaitState { s -> s.entries.single { it.id == b.id }.state == RecoveryState.NEEDS_REVIEW }
            model.chooseAndApprove(b.id, "/m/3")
            model.applySelected()
            val final = model.awaitState { it.step == RecoveryScreenModel.Step.Result && it.busy == null }

            assertEquals(RecoveryState.COMPLETED, final.entries.single { it.id == b.id }.state)
            assertEquals("/m/3", applied.last { it.originalId == 2L }.destination.url)
            assertEquals(1, applied.count { it.originalId == 1L })
            assertEquals(completedA.resultId, final.entries.single { it.id == a.id }.resultId)
            assertEquals(RecoveryState.SKIPPED, final.entries.single { it.id == c.id }.state)
        }
    }

    @Test
    fun `a retry that fails again keeps the row failed and review opens on the same session`() = runTest {
        withDb { db ->
            db.seed(1, 2, 3)
            val retryGate = CompletableDeferred<Unit>()
            val backend = FakeBackend(
                db,
                listOf(original(1), original(2), original(3)),
                results("/m/1", "/m/2", "/m/3"),
                applier = failingB(db, mutableListOf(), failures = 2, retryGate = retryGate),
            )
            val model = model(backend)
            val (_, b, _) = model.approveAbSkipC()
            model.applySelected()
            val first = model.awaitState { it.step == RecoveryScreenModel.Step.Result && it.busy == null }

            model.retryFailed()
            val held = model.awaitState { it.busy == RecoveryScreenModel.Busy.Applying }
            assertEquals(RecoveryScreenModel.Step.Result, held.step)
            retryGate.complete(Unit)

            val settled = model.awaitState { it.busy == null && it.step == RecoveryScreenModel.Step.Result }
            assertEquals(RecoveryState.FAILED, settled.entries.single { it.id == b.id }.state)
            assertEquals(1, settled.summary.failed)

            model.reviewUnresolved()
            val review = model.awaitState { it.step == RecoveryScreenModel.Step.Review }
            assertEquals(first.sessionId, review.sessionId)
            assertEquals(RecoveryState.FAILED, review.entries.single { it.id == b.id }.state)
        }
    }

    @Test
    fun `a retry that completes the row leaves nothing needing attention`() = runTest {
        withDb { db ->
            db.seed(1, 2, 3)
            val backend = FakeBackend(
                db,
                listOf(original(1), original(2), original(3)),
                results("/m/1", "/m/2", "/m/3"),
                applier = failingB(db, mutableListOf()),
            )
            val model = model(backend)
            val (_, b, _) = model.approveAbSkipC()
            model.applySelected()
            model.awaitState { it.step == RecoveryScreenModel.Step.Result && it.busy == null }

            model.retryFailed()
            val settled = model.awaitState {
                it.busy == null && it.step == RecoveryScreenModel.Step.Result &&
                    it.entries.single { e -> e.id == b.id }.state == RecoveryState.COMPLETED
            }

            assertEquals(0, settled.summary.needsAttention)
        }
    }
}
