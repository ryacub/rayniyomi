package eu.kanade.tachiyomi.ui.browse.anime.extension

import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.extension.anime.interactor.GetAnimeExtensionsByType
import eu.kanade.domain.extension.anime.model.AnimeExtensions
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.ui.browse.HeldExtensionPhase
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class AnimeExtensionsScreenModelTest {

    private val mainDispatcher = UnconfinedTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `installer error remains after the flow completes`() = runTest {
        val extension = AnimeExtension.Available(
            name = "Extension",
            pkgName = "anime.extension",
            versionName = "1.0",
            versionCode = 1,
            libVersion = 1.0,
            lang = "en",
            isNsfw = false,
            sources = emptyList(),
            apkName = "extension.apk",
            iconUrl = "",
            repoUrl = "https://example.test/repo",
            signingKeyFingerprint = "signature",
        )
        val extensionManager = mockk<AnimeExtensionManager>(relaxed = true)
        val errorEmitted = CompletableDeferred<Unit>()
        val allowCompletion = CompletableDeferred<Unit>()
        every { extensionManager.installExtension(extension) } returns flow {
            emit(InstallStep.Error)
            errorEmitted.complete(Unit)
            allowCompletion.await()
        }
        val getExtensions = mockk<GetAnimeExtensionsByType> {
            every { subscribe() } returns flowOf(
                AnimeExtensions(
                    updates = emptyList(),
                    installed = emptyList(),
                    available = listOf(extension),
                    untrusted = emptyList(),
                ),
            )
        }
        val model = AnimeExtensionsScreenModel(
            preferences = SourcePreferences(InMemoryPreferenceStore()),
            basePreferences = BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore()),
            extensionManager = extensionManager,
            getExtensions = getExtensions,
            application = mockk(relaxed = true),
            installDispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()

        model.installExtension(extension)
        errorEmitted.await()
        model.installExtension(extension)
        verify(exactly = 1) { extensionManager.installExtension(extension) }
        allowCompletion.complete(Unit)
        advanceUntilIdle()

        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                model.state.first { state ->
                    state.items.values.flatten()
                        .firstOrNull { it.extension.pkgName == extension.pkgName }
                        ?.installStep == InstallStep.Error
                }
            }
        }
    }

    @Test
    fun `retry routes a failed available extension to install`() = runTest {
        val extensionManager = mockk<AnimeExtensionManager>(relaxed = true)
        val model = retryModel(extensionManager, testScheduler)
        val extension = availableExtension()

        model.retryInstallUpdateExtension(extension)
        advanceUntilIdle()

        verify(exactly = 1) { extensionManager.installExtension(extension) }
    }

    @Test
    fun `retry routes a failed installed extension to update`() = runTest {
        val extensionManager = mockk<AnimeExtensionManager>(relaxed = true)
        val model = retryModel(extensionManager, testScheduler)
        val extension = installedExtension()

        model.retryInstallUpdateExtension(extension)
        advanceUntilIdle()

        verify(exactly = 1) { extensionManager.updateExtension(extension) }
    }

    @Test
    fun `state carries the available version of each extension`() = runTest {
        val getExtensions = mockk<GetAnimeExtensionsByType> {
            every { subscribe() } returns flowOf(
                AnimeExtensions(
                    updates = listOf(installedExtension()),
                    installed = emptyList(),
                    available = emptyList(),
                    untrusted = emptyList(),
                    availableVersions = mapOf("anime.extension" to "2.0"),
                ),
            )
        }
        val model = AnimeExtensionsScreenModel(
            preferences = SourcePreferences(InMemoryPreferenceStore()),
            basePreferences = BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore()),
            extensionManager = mockk(relaxed = true),
            getExtensions = getExtensions,
            application = mockk(relaxed = true),
            installDispatcher = StandardTestDispatcher(testScheduler),
        )

        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                model.state.first { it.availableVersions == mapOf("anime.extension" to "2.0") }
            }
        }
    }

    @Test
    fun `a finished install is held for 1020 ms then leaves for 780 ms`() = runTest {
        val installs = installs()
        installs.install()
        installs.send(InstallStep.Downloading)
        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Downloading)
        installs.send(InstallStep.Installing)
        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Installing)

        installs.finish()
        installs.publish(installedLists())

        installs.phase shouldBe HeldExtensionPhase.Finished
        installs.advance(1019)
        installs.phase shouldBe HeldExtensionPhase.Finished
        installs.advance(1)
        installs.phase shouldBe HeldExtensionPhase.Leaving
        installs.advance(779)
        installs.phase shouldBe HeldExtensionPhase.Leaving
        installs.advance(1)
        installs.phase shouldBe null
        installs.distinctPhases() shouldBe listOf(
            null,
            HeldExtensionPhase.Running(InstallStep.Idle),
            HeldExtensionPhase.Running(InstallStep.Downloading),
            HeldExtensionPhase.Running(InstallStep.Installing),
            HeldExtensionPhase.Finished,
            HeldExtensionPhase.Leaving,
            null,
        )
    }

    @Test
    fun `a list change before the Installed step keeps the row held`() = runTest {
        val installs = installs()
        installs.install()
        installs.send(InstallStep.Installing)

        installs.publish(installedLists())
        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Installing)
        installs.finish()

        installs.phase shouldBe HeldExtensionPhase.Finished
        installs.advance(1019)
        installs.phase shouldBe HeldExtensionPhase.Finished
        installs.advance(1)
        installs.phase shouldBe HeldExtensionPhase.Leaving
        installs.advance(780)
        installs.phase shouldBe null
        installs.distinctPhases() shouldBe listOf(
            null,
            HeldExtensionPhase.Running(InstallStep.Idle),
            HeldExtensionPhase.Running(InstallStep.Installing),
            HeldExtensionPhase.Finished,
            HeldExtensionPhase.Leaving,
            null,
        )
    }

    @Test
    fun `the move waits for a late list change`() = runTest {
        val installs = installs()
        installs.install()
        installs.finish()
        installs.advance(3000)
        installs.phase shouldBe HeldExtensionPhase.Finished

        installs.publish(installedLists())

        installs.phase shouldBe HeldExtensionPhase.Leaving
        val firstLeaving = installs.states.first { it.heldRows[PKG]?.phase == HeldExtensionPhase.Leaving }
        firstLeaving.items.values.flatten()
            .any { it.extension is AnimeExtension.Installed } shouldBe true
        installs.advance(780)
        installs.phase shouldBe null
    }

    @Test
    fun `the hold ends after 5 s when the list never changes`() = runTest {
        val installs = installs()
        installs.install()
        installs.finish()

        installs.advance(4999)
        installs.phase shouldBe HeldExtensionPhase.Finished
        installs.advance(1)

        installs.phase shouldBe null
        (HeldExtensionPhase.Leaving in installs.phases()) shouldBe false
    }

    @Test
    fun `cancel removes the held row in each running step`() = runTest {
        val installs = installs()

        listOf(InstallStep.Pending, InstallStep.Downloading, InstallStep.Installing).forEach { step ->
            installs.install()
            installs.send(step)
            installs.phase shouldBe HeldExtensionPhase.Running(step)

            installs.cancel()

            installs.phase shouldBe null
        }
        (HeldExtensionPhase.Finished in installs.phases()) shouldBe false
    }

    @Test
    fun `a flow that ends after Idle removes the held row`() = runTest {
        val installs = installs()
        installs.install()
        installs.send(InstallStep.Installing)
        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Installing)

        installs.send(InstallStep.Idle)
        installs.end()

        installs.phase shouldBe null
        (HeldExtensionPhase.Finished in installs.phases()) shouldBe false
    }

    @Test
    fun `an error removes the held row and retry holds it again`() = runTest {
        val installs = installs()
        installs.install()
        installs.send(InstallStep.Downloading)
        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Downloading)

        installs.send(InstallStep.Error)
        installs.end()

        installs.phase shouldBe null
        installs.itemStep shouldBe InstallStep.Error
        installs.retry()
        installs.send(InstallStep.Downloading)
        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Downloading)
    }

    @Test
    fun `a flow without a step leaves no held row`() = runTest {
        val installs = installs()
        every { installs.manager.installExtension(any()) } returns emptyFlow()

        installs.install()

        verify(exactly = 1) { installs.manager.installExtension(any()) }
        installs.phase shouldBe null
    }

    @Test
    fun `a held row follows the search text`() = runTest {
        val installs = installs()
        installs.install()
        installs.send(InstallStep.Downloading)

        installs.model.search("no match")
        installs.advance(250)
        installs.phase shouldBe null
        installs.model.search("Exten")
        installs.advance(250)

        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Downloading)
    }

    @Test
    fun `an update is done when the installed version changes`() = runTest {
        val installs = installs(lists(updates = listOf(installedExtension())))
        installs.update()
        installs.finish()
        installs.advance(1020)
        installs.phase shouldBe HeldExtensionPhase.Finished
        installs.advance(3980)
        installs.phase shouldBe null

        installs.update()
        installs.finish()
        installs.publish(lists(updates = listOf(installedExtension().copy(versionCode = 2))))
        installs.advance(1019)
        installs.phase shouldBe HeldExtensionPhase.Finished
        installs.advance(1)

        installs.phase shouldBe HeldExtensionPhase.Leaving
    }

    @Test
    fun `an old hold does not clear a new install of the same row`() = runTest {
        val installs = installs()
        installs.install()
        installs.finish()
        installs.phase shouldBe HeldExtensionPhase.Finished

        installs.install()
        installs.send(InstallStep.Downloading)
        installs.advance(6000)

        installs.phase shouldBe HeldExtensionPhase.Running(InstallStep.Downloading)
    }

    @Test
    fun `a source row leaves when its package is installed`() = runTest {
        val row = availableExtension().copy(pkgName = "$PKG-1")
        val installs = installs(lists(available = listOf(row)))
        installs.model.installExtension(row)
        runCurrent()
        installs.finish()
        installs.publish(installedLists())

        installs.advance(1020)

        installs.model.state.value.heldRows["$PKG-1"]?.phase shouldBe HeldExtensionPhase.Leaving
    }

    @Test
    fun `an untrusted result lets the row leave`() = runTest {
        val installs = installs()
        installs.install()
        installs.finish()
        installs.publish(lists(untrusted = listOf(untrustedExtension())))

        installs.advance(1020)

        installs.phase shouldBe HeldExtensionPhase.Leaving
    }

    @Test
    fun `an update with the same version code lets the row leave`() = runTest {
        val installs = installs(lists(updates = listOf(installedExtension())))
        installs.update()
        installs.finish()
        installs.publish(installedLists())

        installs.advance(1020)

        installs.phase shouldBe HeldExtensionPhase.Leaving
    }

    @Test
    fun `Update all skips an update that just finished`() = runTest {
        val finished = installedExtension()
        val waiting = installedExtension().copy(name = "Other", pkgName = "$PKG.other")
        val installs = installs(lists(updates = listOf(finished, waiting)))
        installs.update()
        installs.finish()
        installs.phase shouldBe HeldExtensionPhase.Finished

        installs.updateAll()

        verify(exactly = 1) { installs.manager.updateExtension(finished) }
        verify(exactly = 1) { installs.manager.updateExtension(waiting) }
        installs.phase shouldBe HeldExtensionPhase.Finished

        installs.advance(5000)
        installs.phase shouldBe null
        installs.updateAll()

        verify(exactly = 2) { installs.manager.updateExtension(finished) }
        verify(exactly = 1) { installs.manager.updateExtension(waiting) }
    }

    @Test
    fun `items show the installer steps as before`() = runTest {
        val installs = installs()
        installs.install()
        installs.send(InstallStep.Downloading)
        installs.itemStep shouldBe InstallStep.Downloading

        installs.end()

        installs.itemStep shouldBe InstallStep.Idle
    }

    private fun retryModel(extensionManager: AnimeExtensionManager, scheduler: TestCoroutineScheduler) =
        AnimeExtensionsScreenModel(
            preferences = SourcePreferences(InMemoryPreferenceStore()),
            basePreferences = BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore()),
            extensionManager = extensionManager,
            getExtensions = mockk<GetAnimeExtensionsByType> { every { subscribe() } returns emptyFlow() },
            application = mockk(relaxed = true),
            installDispatcher = StandardTestDispatcher(scheduler),
        )

    private fun availableExtension() = AnimeExtension.Available(
        name = "Extension",
        pkgName = "anime.extension",
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = "en",
        isNsfw = false,
        sources = emptyList(),
        apkName = "extension.apk",
        iconUrl = "",
        repoUrl = "https://example.test/repo",
        signingKeyFingerprint = "signature",
    )

    private fun installedExtension() = AnimeExtension.Installed(
        name = "Extension",
        pkgName = "anime.extension",
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = "en",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = true,
        isShared = false,
        signatureHash = "signature",
    )

    private fun lists(
        updates: List<AnimeExtension.Installed> = emptyList(),
        installed: List<AnimeExtension.Installed> = emptyList(),
        available: List<AnimeExtension.Available> = emptyList(),
        untrusted: List<AnimeExtension.Untrusted> = emptyList(),
    ) = AnimeExtensions(updates = updates, installed = installed, available = available, untrusted = untrusted)

    private fun untrustedExtension() = AnimeExtension.Untrusted(
        name = "Extension",
        pkgName = PKG,
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        signatureHash = "signature",
    )

    private fun installedLists() = lists(installed = listOf(installedExtension().copy(hasUpdate = false)))

    private fun TestScope.installs(
        initial: AnimeExtensions = lists(available = listOf(availableExtension())),
    ): Installs {
        val lists = MutableStateFlow(initial)
        val channels = mutableListOf<Channel<InstallStep>>()
        val manager = mockk<AnimeExtensionManager>(relaxed = true)
        val newSteps = { Channel<InstallStep>(Channel.UNLIMITED).also { channels += it }.receiveAsFlow() }
        every { manager.installExtension(any()) } answers { newSteps() }
        every { manager.updateExtension(any()) } answers { newSteps() }
        val model = AnimeExtensionsScreenModel(
            preferences = SourcePreferences(InMemoryPreferenceStore()),
            basePreferences = BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore()),
            extensionManager = manager,
            getExtensions = mockk<GetAnimeExtensionsByType> { every { subscribe() } returns lists },
            application = mockk(relaxed = true),
            installDispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()
        val installs = Installs(this, model, manager, lists, channels)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            model.state.collect { installs.states += it }
        }
        return installs
    }

    private inner class Installs(
        private val scope: TestScope,
        val model: AnimeExtensionsScreenModel,
        val manager: AnimeExtensionManager,
        private val lists: MutableStateFlow<AnimeExtensions>,
        private val channels: List<Channel<InstallStep>>,
    ) {
        val states = CopyOnWriteArrayList<AnimeExtensionsScreenModel.State>()

        val phase get() = model.state.value.heldRows[PKG]?.phase

        val itemStep
            get() = model.state.value.items.values.flatten().single { it.extension.pkgName == PKG }.installStep

        fun phases() = states.map { it.heldRows[PKG]?.phase }

        fun distinctPhases() = phases().fold(emptyList<HeldExtensionPhase?>()) { seen, next ->
            if (seen.isNotEmpty() && seen.last() == next) seen else seen + next
        }

        fun install() = act { model.installExtension(availableExtension()) }

        fun update() = act { model.updateExtension(installedExtension()) }
        fun updateAll() = act { model.updateAllExtensions() }

        fun retry() = act { model.retryInstallUpdateExtension(availableExtension()) }

        fun cancel() = act { model.cancelInstallUpdateExtension(availableExtension()) }

        fun send(step: InstallStep) = act { channels.last().trySend(step) }

        fun end() = act { channels.last().close() }

        fun finish() {
            send(InstallStep.Installed)
            end()
        }

        fun publish(next: AnimeExtensions) = act { lists.value = next }

        fun advance(millis: Long) = act { scope.advanceTimeBy(millis) }

        private fun act(block: () -> Unit) {
            block()
            scope.runCurrent()
        }
    }

    private companion object {
        const val PKG = "anime.extension"
    }
}
