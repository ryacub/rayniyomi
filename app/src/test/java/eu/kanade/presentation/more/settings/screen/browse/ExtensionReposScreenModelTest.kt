package eu.kanade.presentation.more.settings.screen.browse

import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.test.assertClearingStoreCancelsScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import mihon.domain.extensionrepo.model.ExtensionRepo
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Unit tests for ExtensionReposScreenModel.
 *
 * Note: Many tests are limited because the model extends StateViewModel,
 * which requires viewModelScope. Tests are focused on constructor and static behavior.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExtensionReposScreenModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is Loading`() {
        // Keep the state deterministic by preventing any repo emission during init.
        val deps = createMockDependencies(emptyFlow())
        val model = ExtensionReposScreenModel(deps)

        // Model starts in Loading state before any repository list is emitted.
        assertInstanceOf(RepoScreenState.Loading::class.java, model.state.value)
    }

    @Test
    fun `dependencies interface is called correctly`() {
        val deps = createMockDependencies(flowOf(emptyList()))
        val model = ExtensionReposScreenModel(deps)

        // subscribeAll() runs on Dispatchers.IO through launchIO, outside every test
        // scheduler. The state transition is the completion signal: first {} resumes on
        // that event alone, so no polling and no fixed wait participate in the ordering.
        // runBlocking keeps withTimeout on the real clock, where it only caps a broken
        // run; it never gates the happy path.
        runBlocking {
            withTimeout(5_000) {
                model.state.first { it !is RepoScreenState.Loading }
            }
        }

        coVerify { deps.subscribeAll() }
    }

    @Test
    fun `invalid url event is delivered even when collector attaches late`() {
        val deps = createMockDependencies(emptyFlow())
        coEvery { deps.createRepo("not-a-url") } returns ExtensionReposScreenModel.CreateResult.InvalidUrl
        val model = ExtensionReposScreenModel(deps)

        model.createRepo("not-a-url")

        // The producer runs on Dispatchers.IO through launchIO. The buffered channel
        // hands the event to this late collector as an event wait, not a timed one.
        val event = runBlocking {
            withTimeout(5_000) {
                model.events.first()
            }
        }

        assertEquals(RepoEvent.InvalidUrl, event)
        coVerify { deps.createRepo("not-a-url") }
    }

    @Test
    fun `a dialog requested before the first emission shows after it`() {
        val repos = MutableSharedFlow<List<ExtensionRepo>>(replay = 1)
        val model = ExtensionReposScreenModel(createMockDependencies(repos))

        model.showDialog(RepoDialog.Confirm("https://example.com/index.min.json"))
        repos.tryEmit(emptyList())

        val state = awaitSuccess(model)
        assertEquals(RepoDialog.Confirm("https://example.com/index.min.json"), state.dialog)
    }

    @Test
    fun `a later emission keeps an open dialog`() {
        val repos = MutableSharedFlow<List<ExtensionRepo>>(replay = 1)
        val model = ExtensionReposScreenModel(createMockDependencies(repos))
        repos.tryEmit(emptyList())
        awaitSuccess(model)
        model.showDialog(RepoDialog.Delete("https://example.com/index.min.json"))

        repos.tryEmit(listOf(createTestRepo("https://example.com/index.min.json")))

        val state = runBlocking {
            withTimeout(5_000) {
                model.state.first { it is RepoScreenState.Success && it.repos.isNotEmpty() }
            }
        } as RepoScreenState.Success
        assertEquals(RepoDialog.Delete("https://example.com/index.min.json"), state.dialog)
    }

    @Test
    fun `each create result sends its own event`() {
        val deps = createMockDependencies(emptyFlow())
        val model = ExtensionReposScreenModel(deps)
        val results = mapOf(
            ExtensionReposScreenModel.CreateResult.Success to RepoEvent.Created,
            ExtensionReposScreenModel.CreateResult.Error to RepoEvent.CreateFailed,
            ExtensionReposScreenModel.CreateResult.InvalidUrl to RepoEvent.InvalidUrl,
            ExtensionReposScreenModel.CreateResult.RepoAlreadyExists to RepoEvent.RepoAlreadyExists,
        )

        results.forEach { (result, expected) ->
            coEvery { deps.createRepo("url") } returns result
            model.createRepo("url")
            val event = runBlocking { withTimeout(5_000) { model.events.first() } }
            assertEquals(expected, event)
        }
    }

    @Test
    fun `a failed create is not a toast message`() {
        val events: List<RepoEvent> = listOf(RepoEvent.CreateFailed, RepoEvent.Created)

        events.forEach { assertFalse(it is RepoEvent.LocalizedMessage) }
    }

    @Test
    fun `a duplicate fingerprint opens the conflict dialog`() {
        val repos = MutableSharedFlow<List<ExtensionRepo>>(replay = 1)
        val deps = createMockDependencies(repos)
        val old = createTestRepo("https://old.example.com/index.min.json")
        val new = createTestRepo("https://new.example.com/index.min.json")
        coEvery { deps.createRepo("url") } returns ExtensionReposScreenModel.CreateResult.DuplicateFingerprint(old, new)
        val model = ExtensionReposScreenModel(deps)
        repos.tryEmit(listOf(old))
        awaitSuccess(model)

        model.createRepo("url")

        val state = runBlocking {
            withTimeout(5_000) { model.state.first { it is RepoScreenState.Success && it.dialog != null } }
        } as RepoScreenState.Success
        assertEquals(RepoDialog.Conflict(old, new), state.dialog)
    }

    private fun awaitSuccess(model: ExtensionReposScreenModel): RepoScreenState.Success = runBlocking {
        withTimeout(5_000) { model.state.first { it is RepoScreenState.Success } }
    } as RepoScreenState.Success

    private fun createMockDependencies(
        reposFlow: Flow<List<ExtensionRepo>>,
    ): ExtensionReposScreenModel.Dependencies {
        return mockk {
            every { subscribeAll() } returns reposFlow
            coEvery { createRepo(any()) } returns ExtensionReposScreenModel.CreateResult.Success
            coEvery { deleteRepo(any()) } returns Unit
            coEvery { replaceRepo(any()) } returns Unit
            coEvery { updateAll() } returns Unit
        }
    }

    private fun createTestRepo(baseUrl: String): ExtensionRepo {
        return ExtensionRepo(
            baseUrl = baseUrl,
            name = "Test Repo",
            shortName = "TR",
            website = "https://example.com",
            signingKeyFingerprint = "ABC123",
        )
    }

    @Test
    fun `clearing the store cancels the model scope`() = runTest {
        val deps = createMockDependencies(emptyFlow())
        assertClearingStoreCancelsScope { ExtensionReposScreenModel(deps) }
    }
}
