package eu.kanade.tachiyomi.ui.browse

import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.extension.anime.interactor.GetAnimeExtensionsByType
import eu.kanade.domain.extension.anime.model.AnimeExtensions
import eu.kanade.domain.extension.manga.interactor.GetMangaExtensionsByType
import eu.kanade.domain.extension.manga.model.MangaExtensions
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsScreenModel
import io.mockk.clearMocks
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.i18n.MR

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseExtensionsDataTest {

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `an obsolete extension with an update shows once and only in updates`() {
        val obsoleteWithUpdate = mangaInstalled("Alpha", "m.alpha", hasUpdate = true, isObsolete = true)

        val groups = browseExtensionGroups(
            anime = null,
            manga = mangaState(MR.strings.ext_updates_pending to listOf(obsoleteWithUpdate)),
        )

        assertEquals(listOf("Alpha"), groups.updates.map { it.name })
        assertTrue(groups.needsAction.isEmpty())
        assertTrue(groups.installed.isEmpty())
    }

    @Test
    fun `untrusted and obsolete rows without an update need action and the rest are installed`() {
        val groups = browseExtensionGroups(
            anime = null,
            manga = mangaState(
                MR.strings.ext_installed to listOf(
                    mangaInstalled("Obsolete", "m.obsolete", isObsolete = true),
                    mangaInstalled("Fine", "m.fine"),
                    mangaUntrusted("Shady", "m.shady"),
                ),
            ),
        )

        assertEquals(listOf("Obsolete", "Shady"), groups.needsAction.map { it.name })
        assertEquals(listOf("Fine"), groups.installed.map { it.name })
        assertTrue(groups.updates.isEmpty())
    }

    @Test
    fun `All merges anime and manga rows in one name order and names the media`() {
        val groups = browseExtensionGroups(
            anime = animeState(MR.strings.ext_installed to listOf(animeInstalled("beta", "shared.pkg"))),
            manga = mangaState(
                MR.strings.ext_installed to listOf(
                    mangaInstalled("Alpha", "m.alpha"),
                    mangaInstalled("Gamma", "shared.pkg"),
                ),
            ),
        )

        assertEquals(listOf("Alpha", "beta", "Gamma"), groups.installed.map { it.name })
        assertEquals(
            listOf(BrowseMedia.MANGA, BrowseMedia.ANIME, BrowseMedia.MANGA),
            groups.installed.map { it.media },
        )
        assertEquals(groups.installed.size, groups.installed.map { it.key }.toSet().size)
    }

    @Test
    fun `an update row shows the old and the new version and others show their own`() {
        val groups = browseExtensionGroups(
            anime = null,
            manga = mangaState(
                MR.strings.ext_updates_pending to listOf(mangaInstalled("Alpha", "m.alpha", hasUpdate = true)),
                MR.strings.ext_installed to listOf(mangaInstalled("Beta", "m.beta")),
            ).copy(availableVersions = mapOf("m.alpha" to "2.0", "m.beta" to "3.0")),
        )

        assertEquals("1.0 → 2.0", groups.updates.single().versionLabel)
        assertEquals("1.0", groups.installed.single().versionLabel)
    }

    @Test
    fun `one package that is untrusted and installed gets two distinct keys`() {
        val groups = browseExtensionGroups(
            anime = null,
            manga = mangaState(
                MR.strings.ext_installed to listOf(
                    mangaInstalled("Twin", "m.twin"),
                    mangaUntrusted("Twin", "m.twin"),
                ),
            ),
        )

        val keys = (groups.installed + groups.needsAction).map { it.key }
        assertEquals(2, keys.size)
        assertEquals(2, keys.toSet().size)
    }

    @Test
    fun `available rows group by language across both media`() {
        val groups = browseExtensionGroups(
            anime = animeState(
                "x" to listOf(
                    animeAvailable("Zeta", "a.zeta", lang = "en"),
                    animeAvailable("Kana", "a.kana", lang = "ja"),
                ),
            ),
            manga = mangaState(
                "x" to listOf(
                    mangaAvailable("Eta", "m.eta", lang = "en"),
                    mangaAvailable("All lang", "m.all", lang = "all"),
                ),
            ),
        )

        assertEquals(listOf("all", "en", "ja"), groups.available.map { it.first })
        assertEquals(listOf("Eta", "Zeta"), groups.available[1].second.map { it.name })
        assertEquals(
            listOf(BrowseMedia.MANGA, BrowseMedia.ANIME),
            groups.available[1].second.map { it.media },
        )
    }

    @Test
    fun `All waits for both media and a media that is not covered does not count`() {
        val loading = MangaExtensionsScreenModel.State(isLoading = true)
        val ready = animeState(MR.strings.ext_installed to listOf(animeInstalled("A", "a.a")))

        assertTrue(browseExtensionGroups(anime = ready, manga = loading).isLoading)
        assertFalse(browseExtensionGroups(anime = ready, manga = null).isLoading)
        assertTrue(
            browseExtensionGroups(anime = null, manga = loading.copy(isRefreshing = true)).isRefreshing,
        )
    }

    @Test
    fun `the repo count follows the shown chip`() {
        assertEquals(5, extensionRepoCountFor(BrowseMedia.ALL, animeRepos = 2, mangaRepos = 3))
        assertEquals(3, extensionRepoCountFor(BrowseMedia.MANGA, animeRepos = 2, mangaRepos = 3))
    }

    @Test
    fun `the All search reaches both models and a media search reaches its own`() {
        val queries = mapOf(
            (BrowseSection.EXTENSIONS to BrowseMedia.ALL) to "all",
            (BrowseSection.EXTENSIONS to BrowseMedia.ANIME) to "anime",
            (BrowseSection.EXTENSIONS to BrowseMedia.MANGA) to "manga",
        )

        val all = BrowseScreenModel.State(selectedMedia = BrowseMedia.ALL, queries = queries)
        assertEquals("all", all.extensionQueryFor(BrowseMedia.ANIME))
        assertEquals("all", all.extensionQueryFor(BrowseMedia.MANGA))

        val manga = BrowseScreenModel.State(selectedMedia = BrowseMedia.MANGA, queries = queries)
        assertEquals("anime", manga.extensionQueryFor(BrowseMedia.ANIME))
        assertEquals("manga", manga.extensionQueryFor(BrowseMedia.MANGA))
    }

    @Test
    fun `Update all under All updates anime and manga and under Anime only anime`() {
        val fixture = Fixture(
            animeUpdates = listOf(animeInstalled("A1", "a.one", hasUpdate = true)),
            mangaUpdates = listOf(mangaInstalled("M1", "m.one", hasUpdate = true)),
        )
        fixture.awaitUpdateCounts(anime = 1, manga = 1)

        updateAllExtensions(BrowseMedia.ANIME, fixture.anime, fixture.manga)
        verify(timeout = 5_000, exactly = 1) { fixture.animeManager.updateExtension(any()) }
        verify(exactly = 0) { fixture.mangaManager.updateExtension(any()) }

        updateAllExtensions(BrowseMedia.ALL, fixture.anime, fixture.manga)
        verify(timeout = 5_000, exactly = 1) { fixture.mangaManager.updateExtension(any()) }
    }

    @Test
    fun `Update all during a search updates only the matches in both media`() {
        val fixture = Fixture(
            animeUpdates = listOf(
                animeInstalled("Alpha anime", "a.alpha", hasUpdate = true),
                animeInstalled("Beta anime", "a.beta", hasUpdate = true),
            ),
            mangaUpdates = listOf(
                mangaInstalled("Alpha manga", "m.alpha", hasUpdate = true),
                mangaInstalled("Beta manga", "m.beta", hasUpdate = true),
            ),
        )
        fixture.anime.search("alpha")
        fixture.manga.search("alpha")
        fixture.awaitUpdateCounts(anime = 1, manga = 1)

        updateAllExtensions(BrowseMedia.ALL, fixture.anime, fixture.manga)

        verify(timeout = 5_000, exactly = 1) {
            fixture.animeManager.updateExtension(match { it.pkgName == "a.alpha" })
        }
        verify(timeout = 5_000, exactly = 1) {
            fixture.mangaManager.updateExtension(match { it.pkgName == "m.alpha" })
        }
        verify(exactly = 0) { fixture.animeManager.updateExtension(match { it.pkgName == "a.beta" }) }
        verify(exactly = 0) { fixture.mangaManager.updateExtension(match { it.pkgName == "m.beta" }) }
    }

    @Test
    fun `refresh under All refreshes both media and under Manga only manga`() {
        val fixture = Fixture()
        fixture.awaitIdle()
        coVerify(timeout = 5_000) { fixture.animeManager.findAvailableExtensions() }
        coVerify(timeout = 5_000) { fixture.mangaManager.findAvailableExtensions() }
        clearMocks(fixture.animeManager, fixture.mangaManager, answers = false)

        refreshExtensions(BrowseMedia.MANGA, fixture.anime, fixture.manga)
        coVerify(timeout = 5_000, exactly = 1) { fixture.mangaManager.findAvailableExtensions() }
        coVerify(exactly = 0) { fixture.animeManager.findAvailableExtensions() }

        refreshExtensions(BrowseMedia.ALL, fixture.anime, fixture.manga)
        coVerify(timeout = 5_000, exactly = 1) { fixture.animeManager.findAvailableExtensions() }
        coVerify(timeout = 5_000, exactly = 2) { fixture.mangaManager.findAvailableExtensions() }
    }

    @Test
    fun `a finished update stays in updates and hides the installed row`() {
        val manga = mangaGroups(
            mapOf(held("m.x", mangaInstalled("X", "m.x", hasUpdate = true), HeldExtensionPhase.Finished)),
            MR.strings.ext_installed to listOf(mangaInstalled("X", "m.x")),
        )
        val anime = animeGroups(
            mapOf(held("a.x", animeInstalled("X", "a.x", hasUpdate = true), HeldExtensionPhase.Finished)),
            MR.strings.ext_installed to listOf(animeInstalled("X", "a.x")),
        )

        listOf(manga, anime).forEach { groups ->
            assertEquals(listOf(InstallStep.Installed), groups.updates.map { it.installStep })
            assertTrue(groups.installed.isEmpty())
        }
    }

    @Test
    fun `a held available row hides the installed row until it leaves`() {
        fun manga(phase: HeldExtensionPhase) = mangaGroups(
            mapOf(held("m.x-1", mangaAvailable("X", "m.x-1", lang = "en"), phase)),
            MR.strings.ext_installed to listOf(mangaInstalled("X", "m.x")),
        )
        fun anime(phase: HeldExtensionPhase) = animeGroups(
            mapOf(held("a.x-1", animeAvailable("X", "a.x-1", lang = "en"), phase)),
            MR.strings.ext_installed to listOf(animeInstalled("X", "a.x")),
        )

        listOf(manga(HeldExtensionPhase.Finished), anime(HeldExtensionPhase.Finished)).forEach { groups ->
            assertEquals(listOf("x-1"), groups.availableRows().map { it.pkgName.substringAfter('.') })
            assertTrue(groups.installed.isEmpty())
        }
        listOf(manga(HeldExtensionPhase.Leaving), anime(HeldExtensionPhase.Leaving)).forEach { groups ->
            assertEquals(listOf(BrowseExtensionMove.LEAVING), groups.availableRows().map { it.move })
            assertEquals(listOf(BrowseExtensionMove.ENTERING), groups.installed.map { it.move })
        }
    }

    @Test
    fun `a held row shows once while the list still has it`() {
        val step = HeldExtensionPhase.Running(InstallStep.Downloading)
        val manga = mangaGroups(
            mapOf(held("m.x-1", mangaAvailable("X 1", "m.x-1", lang = "en"), step)),
            "en" to listOf(mangaAvailable("X 1", "m.x-1", lang = "en"), mangaAvailable("X 2", "m.x-2", lang = "en")),
        )
        val anime = animeGroups(
            mapOf(held("a.x-1", animeAvailable("X 1", "a.x-1", lang = "en"), step)),
            "en" to listOf(animeAvailable("X 1", "a.x-1", lang = "en"), animeAvailable("X 2", "a.x-2", lang = "en")),
        )

        listOf(manga, anime).forEach { groups ->
            val rows = groups.availableRows()
            assertEquals(listOf("X 1", "X 2"), rows.map { it.name })
            assertEquals(listOf(InstallStep.Downloading, InstallStep.Idle), rows.map { it.installStep })
        }
    }

    @Test
    fun `an untrusted result enters under needs action`() {
        fun manga(phase: HeldExtensionPhase) = mangaGroups(
            mapOf(held("m.x-1", mangaAvailable("X", "m.x-1", lang = "en"), phase)),
            MR.strings.ext_installed to listOf(mangaUntrusted("X", "m.x")),
        )
        fun anime(phase: HeldExtensionPhase) = animeGroups(
            mapOf(held("a.x-1", animeAvailable("X", "a.x-1", lang = "en"), phase)),
            MR.strings.ext_installed to listOf(animeUntrusted("X", "a.x")),
        )

        listOf(manga(HeldExtensionPhase.Finished), anime(HeldExtensionPhase.Finished)).forEach { groups ->
            assertTrue(groups.needsAction.isEmpty())
        }
        listOf(manga(HeldExtensionPhase.Leaving), anime(HeldExtensionPhase.Leaving)).forEach { groups ->
            assertEquals(listOf(BrowseExtensionMove.ENTERING), groups.needsAction.map { it.move })
        }
    }

    @Test
    fun `an update that still has an update stays in place`() {
        val manga = mangaGroups(
            mapOf(held("m.x", mangaInstalled("X", "m.x", hasUpdate = true), HeldExtensionPhase.Leaving)),
            MR.strings.ext_updates_pending to listOf(mangaInstalled("X", "m.x", hasUpdate = true)),
        )
        val anime = animeGroups(
            mapOf(held("a.x", animeInstalled("X", "a.x", hasUpdate = true), HeldExtensionPhase.Leaving)),
            MR.strings.ext_updates_pending to listOf(animeInstalled("X", "a.x", hasUpdate = true)),
        )

        listOf(manga, anime).forEach { groups ->
            assertEquals(listOf(InstallStep.Idle), groups.updates.map { it.installStep })
            assertEquals(listOf(BrowseExtensionMove.NONE), groups.updates.map { it.move })
        }
    }

    @Test
    fun `a second held source keeps the installed row hidden`() {
        val running = HeldExtensionPhase.Running(InstallStep.Downloading)
        val manga = mangaGroups(
            mapOf(
                held("m.x-1", mangaAvailable("X 1", "m.x-1", lang = "en"), HeldExtensionPhase.Leaving),
                held("m.x-2", mangaAvailable("X 2", "m.x-2", lang = "en"), running),
            ),
            MR.strings.ext_installed to listOf(mangaInstalled("X", "m.x")),
        )
        val anime = animeGroups(
            mapOf(
                held("a.x-1", animeAvailable("X 1", "a.x-1", lang = "en"), HeldExtensionPhase.Leaving),
                held("a.x-2", animeAvailable("X 2", "a.x-2", lang = "en"), running),
            ),
            MR.strings.ext_installed to listOf(animeInstalled("X", "a.x")),
        )

        listOf(manga, anime).forEach { groups ->
            assertEquals(listOf("X 1", "X 2"), groups.availableRows().map { it.name })
            assertTrue(groups.installed.isEmpty())
        }
    }

    private class Fixture(
        animeUpdates: List<AnimeExtension.Installed> = emptyList(),
        mangaUpdates: List<MangaExtension.Installed> = emptyList(),
    ) {
        val animeManager = mockk<AnimeExtensionManager>(relaxed = true)
        val mangaManager = mockk<MangaExtensionManager>(relaxed = true)
        val anime = AnimeExtensionsScreenModel(
            preferences = SourcePreferences(InMemoryPreferenceStore()),
            basePreferences = BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore()),
            extensionManager = animeManager,
            getExtensions = mockk<GetAnimeExtensionsByType> {
                every { subscribe() } returns
                    flowOf(AnimeExtensions(animeUpdates, emptyList(), emptyList(), emptyList()))
            },
            application = mockk(relaxed = true),
            installDispatcher = Dispatchers.Unconfined,
        )
        val manga = MangaExtensionsScreenModel(
            preferences = SourcePreferences(InMemoryPreferenceStore()),
            basePreferences = BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore()),
            extensionManager = mangaManager,
            getExtensions = mockk<GetMangaExtensionsByType> {
                every { subscribe() } returns
                    flowOf(MangaExtensions(mangaUpdates, emptyList(), emptyList(), emptyList()))
            },
            application = mockk(relaxed = true),
            installDispatcher = Dispatchers.Unconfined,
        )

        fun awaitIdle() = runBlocking {
            withTimeout(5_000) {
                anime.state.first { !it.isLoading }
                manga.state.first { !it.isLoading }
            }
        }

        fun awaitUpdateCounts(anime: Int, manga: Int) = runBlocking {
            withTimeout(5_000) {
                this@Fixture.anime.state.first { it.items.values.flatten().size == anime }
                this@Fixture.manga.state.first { it.items.values.flatten().size == manga }
            }
        }
    }

    @Test
    fun `an error stays until the retry has a step`() {
        val step = HeldExtensionPhase.Running(InstallStep.Idle)
        val available = mangaAvailable("X", "m.x-1", lang = "en")
        val manga = browseExtensionGroups(
            anime = null,
            manga = mangaState("en" to listOf(available)).copy(
                items = mutableMapOf(
                    MangaExtensionUiModel.Header.Text("en") to
                        listOf(MangaExtensionUiModel.Item(available, InstallStep.Error)),
                ),
                heldRows = mapOf(held("m.x-1", available, step)),
            ),
        )
        val other = animeAvailable("X", "a.x-1", lang = "en")
        val anime = browseExtensionGroups(
            anime = animeState("en" to listOf(other)).copy(
                items = mutableMapOf(
                    AnimeExtensionUiModel.Header.Text("en") to
                        listOf(AnimeExtensionUiModel.Item(other, InstallStep.Error)),
                ),
                heldRows = mapOf(held("a.x-1", other, step)),
            ),
            manga = null,
        )

        listOf(manga, anime).forEach { groups ->
            assertEquals(listOf(InstallStep.Error), groups.availableRows().map { it.installStep })
        }
    }

    private fun <T> held(rowPkgName: String, extension: T, phase: HeldExtensionPhase) =
        rowPkgName to HeldExtension(extension, phase)

    private fun mangaGroups(
        held: Map<String, HeldExtension<MangaExtension>>,
        vararg sections: Pair<Any, List<MangaExtension>>,
    ) = browseExtensionGroups(anime = null, manga = mangaState(*sections).copy(heldRows = held))

    private fun animeGroups(
        held: Map<String, HeldExtension<AnimeExtension>>,
        vararg sections: Pair<Any, List<AnimeExtension>>,
    ) = browseExtensionGroups(anime = animeState(*sections).copy(heldRows = held), manga = null)

    private fun BrowseExtensionGroups.availableRows() = available.flatMap { it.second }

    private fun animeUntrusted(name: String, pkgName: String) = AnimeExtension.Untrusted(
        name = name,
        pkgName = pkgName,
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        signatureHash = "hash",
    )

    private fun animeState(vararg sections: Pair<Any, List<AnimeExtension>>) = AnimeExtensionsScreenModel.State(
        isLoading = false,
        items = sections.associateTo(linkedMapOf()) { (header, items) ->
            val key = when (header) {
                is StringResource -> AnimeExtensionUiModel.Header.Resource(header)
                else -> AnimeExtensionUiModel.Header.Text(header.toString())
            }
            key to items.map { AnimeExtensionUiModel.Item(it, InstallStep.Idle) }
        },
    )

    private fun mangaState(vararg sections: Pair<Any, List<MangaExtension>>) = MangaExtensionsScreenModel.State(
        isLoading = false,
        items = sections.associateTo(linkedMapOf()) { (header, items) ->
            val key = when (header) {
                is StringResource -> MangaExtensionUiModel.Header.Resource(header)
                else -> MangaExtensionUiModel.Header.Text(header.toString())
            }
            key to items.map { MangaExtensionUiModel.Item(it, InstallStep.Idle) }
        },
    )

    private fun mangaInstalled(
        name: String,
        pkgName: String,
        hasUpdate: Boolean = false,
        isObsolete: Boolean = false,
    ) = MangaExtension.Installed(
        name = name,
        pkgName = pkgName,
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = "en",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
        isObsolete = isObsolete,
        isShared = false,
        signatureHash = "hash",
    )

    private fun animeInstalled(
        name: String,
        pkgName: String,
        hasUpdate: Boolean = false,
        isObsolete: Boolean = false,
    ) = AnimeExtension.Installed(
        name = name,
        pkgName = pkgName,
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = "en",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
        isObsolete = isObsolete,
        isShared = false,
        signatureHash = "hash",
    )

    private fun mangaUntrusted(name: String, pkgName: String) = MangaExtension.Untrusted(
        name = name,
        pkgName = pkgName,
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        signatureHash = "hash",
    )

    private fun mangaAvailable(name: String, pkgName: String, lang: String) = MangaExtension.Available(
        name = name,
        pkgName = pkgName,
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = lang,
        isNsfw = false,
        sources = emptyList(),
        apkName = "$pkgName.apk",
        iconUrl = "",
        repoUrl = "https://example.test/repo",
        signingKeyFingerprint = "fingerprint",
    )

    private fun animeAvailable(name: String, pkgName: String, lang: String) = AnimeExtension.Available(
        name = name,
        pkgName = pkgName,
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = lang,
        isNsfw = false,
        sources = emptyList(),
        apkName = "$pkgName.apk",
        iconUrl = "",
        repoUrl = "https://example.test/repo",
        signingKeyFingerprint = "fingerprint",
    )
}
