package eu.kanade.tachiyomi.ui.browse.anime.source.browse

import androidx.paging.PagingSource
import androidx.paging.PagingState
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterEdit
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.interactor.GetRemoteAnime

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseAnimeSourceScreenModelFilterTest {
    private val vt = VirtualTime()

    private class TestSelect(name: String, options: List<String>, state: Int = 0) :
        AnimeFilter.Select<String>(name, options.toTypedArray(), state)
    private class TestCheckBox(name: String, state: Boolean = false) : AnimeFilter.CheckBox(name, state)
    private class TestGroup(name: String, state: List<AnimeFilter<*>>) : AnimeFilter.Group<AnimeFilter<*>>(name, state)

    private fun fixture(order: List<String> = listOf("Drama", "Action")) = AnimeFilterList(
        listOf(
            TestSelect("Genre", order, 0),
            TestCheckBox("Complete", false),
            TestGroup("Group", listOf(TestCheckBox("On", false))),
        ),
    )

    private class RecordingSource(
        private val filters: AnimeFilterList,
        private val loaded: MutableList<Int>,
    ) : PagingSource<Long, SAnime>() {
        override suspend fun load(params: LoadParams<Long>): LoadResult<Long, SAnime> {
            loaded += (filters[0] as TestSelect).state
            return LoadResult.Page(emptyList(), nextKey = if (params.key == null) 2L else null, prevKey = null)
        }

        override fun getRefreshKey(state: PagingState<Long, SAnime>): Long? = null
    }

    @BeforeEach
    fun setUp() = vt.setUpMain()

    @AfterEach
    fun tearDown() = vt.tearDownMain()

    @Test
    fun `an edit without Filter does not reach the next page`() = runTest(vt.scheduler) {
        val loaded = mutableListOf<Int>()
        val sourceReady = CompletableDeferred<RecordingSource>()
        val model = createModel(
            source = source { fixture() },
            search = { _, _, filters ->
                RecordingSource(filters, loaded).also { sourceReady.complete(it) }
            },
        )
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))
        model.applySheetFilters()
        model.setDialog(null)

        val pagerJob = backgroundScope.launch(Dispatchers.Unconfined) {
            model.animePagerFlowFlow.flatMapLatest { it }.collect {}
        }
        val pagerSource = withContext(Dispatchers.Default) {
            withTimeout(5_000) { sourceReady.await() }
        }
        pagerSource.load(PagingSource.LoadParams.Refresh(null, 25, false))
        assertEquals(listOf(1), loaded)

        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(0))
        model.setDialog(null)

        pagerSource.load(PagingSource.LoadParams.Append(2L, 25, true))
        assertEquals(listOf(1, 1), loaded)
        pagerJob.cancel()
    }

    @Test
    fun `reopening the sheet keeps the change`() = runTest(vt.scheduler) {
        val model = createModel(source { fixture() })
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))
        model.setDialog(null)
        model.openSourceFilterSheet()
        assertEquals(1, model.state.value.filterSheet?.count)
        assertEquals(1, (model.state.value.filterSheet?.values?.get(0) as SourceFilterValue.Select).selected)
    }

    @Test
    fun `Filter searches once and closes the sheet`() = runTest(vt.scheduler) {
        val source = source { fixture() }
        val model = createModel(source)
        val initialListing = model.state.value.listing
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))

        model.applySheetFilters()
        val searched = model.state.value.listing
        model.applySheetFilters()

        assertTrue(searched !== initialListing)
        assertTrue(model.state.value.listing === searched)
        assertNull(model.state.value.dialog)
        assertEquals(1, (searched.filters[0] as TestSelect).state)
    }

    @Test
    fun `Reset gives the source defaults and does not search`() = runTest(vt.scheduler) {
        val model = createModel(source { fixture() })
        val initialListing = model.state.value.listing
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))

        model.resetSheetFilters()

        assertEquals(0, model.state.value.filterSheet?.count)
        assertTrue(model.state.value.listing === initialListing)
    }

    @Test
    fun `Reset keeps the defaults when the source returns a cached list`() = runTest(vt.scheduler) {
        val cached = fixture()
        val model = createModel(source { cached })
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))
        model.applySheetFilters()
        model.openSourceFilterSheet()

        model.resetSheetFilters()

        assertEquals(0, model.state.value.filterSheet?.count)
        assertEquals(0, (model.state.value.filterSheet?.values?.get(0) as SourceFilterValue.Select).selected)
    }

    @Test
    fun `opening an unchanged sheet takes filters that the source loaded later`() = runTest(vt.scheduler) {
        var current = AnimeFilterList()
        val model = createModel(source { current })
        current = fixture()

        model.openSourceFilterSheet()

        assertEquals(3, model.state.value.filterSheet?.values?.size)
    }

    @Test
    fun `a genre search shows that genre on`() = runTest(vt.scheduler) {
        val model = createModel(source { fixture() })

        model.searchGenre("Action")

        assertEquals(1, model.state.value.filterSheet?.count)
    }

    @Test
    fun `a genre search ticks a grouped checkbox`() = runTest(vt.scheduler) {
        val model = createModel(
            source { AnimeFilterList(listOf(TestGroup("Genres", listOf(TestCheckBox("Action", false))))) },
        )

        model.searchGenre("Action")

        val group = model.state.value.filterSheet?.values?.single() as SourceFilterValue.Group
        assertEquals(true, (group.children.single() as SourceFilterValue.CheckBox).checked)
        assertEquals(1, model.state.value.filterSheet?.count)
    }

    @Test
    fun `Reset at count 0 loads the genres and does not search`() = runTest(vt.scheduler) {
        var genresLoaded = false
        val model = createModel(
            source {
                if (genresLoaded) fixture() else AnimeFilterList(listOf(TestCheckBox("Press Reset", false)))
            },
        )
        val initialListing = model.state.value.listing
        model.openSourceFilterSheet()
        genresLoaded = true

        model.resetSheetFilters()

        assertEquals(3, model.state.value.filterSheet?.values?.size)
        assertEquals(0, model.state.value.filterSheet?.count)
        assertTrue(model.state.value.listing === initialListing)
    }

    @Test
    fun `a valid empty list is not a failure`() = runTest(vt.scheduler) {
        val model = createModel(source { AnimeFilterList() })

        assertFalse(model.state.value.filtersFailed)
        assertNotNull(model.state.value.filterSheet)
        assertTrue(model.state.value.filterSheet?.values?.isEmpty() == true)
    }

    @Test
    fun `a failed list is a failure`() = runTest(vt.scheduler) {
        val model = createModel(source { throw IllegalStateException("no filters") })

        assertTrue(model.state.value.filtersFailed)
        assertNull(model.state.value.filterSheet)
    }

    @Test
    fun `a failure on Filter keeps the draft and does not search`() = runTest(vt.scheduler) {
        var fail = false
        val model = createModel(source { if (fail) throw IllegalStateException("no filters") else fixture() })
        val initialListing = model.state.value.listing
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))
        fail = true

        model.applySheetFilters()

        assertTrue(model.state.value.filtersFailed)
        assertNull(model.state.value.dialog)
        assertTrue(model.state.value.listing === initialListing)
        assertEquals(1, model.state.value.filterSheet?.count)
    }

    @Test
    fun `a changed option order does not search`() = runTest(vt.scheduler) {
        var current = fixture()
        val model = createModel(source { current })
        val initialListing = model.state.value.listing
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))
        current = fixture(order = listOf("Action", "Drama"))

        model.applySheetFilters()

        assertTrue(model.state.value.listing === initialListing)
        assertEquals(true, model.state.value.filterSheet?.filtersChanged)
        assertEquals(sourceFilterScreenModelDialogFilter, model.state.value.dialog)
        assertEquals(0, (model.state.value.filterSheet?.values?.get(0) as SourceFilterValue.Select).selected)
    }

    @Test
    fun `a changed nested kind does not search`() = runTest(vt.scheduler) {
        var current = fixture()
        val model = createModel(source { current })
        val initialListing = model.state.value.listing
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(2, 0), SourceFilterEdit.ToggleCheckBox)
        current = AnimeFilterList(
            listOf(
                TestSelect("Genre", listOf("Drama", "Action"), 0),
                TestCheckBox("Complete", false),
                TestGroup("Group", listOf(TestSelect("On", listOf("A"), 0))),
            ),
        )

        model.applySheetFilters()

        assertTrue(model.state.value.listing === initialListing)
        assertEquals(true, model.state.value.filterSheet?.filtersChanged)
        assertEquals(sourceFilterScreenModelDialogFilter, model.state.value.dialog)
    }

    @Test
    fun `the same shape searches with the same named option`() = runTest(vt.scheduler) {
        val source = source { fixture() }
        val model = createModel(source)
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))

        model.applySheetFilters()

        val listing = model.state.value.listing as BrowseAnimeSourceScreenModel.Listing.Search
        assertEquals(1, (listing.filters[0] as TestSelect).state)
        assertEquals(0, (source.getFilterList()[0] as TestSelect).state)
        assertNull(model.state.value.dialog)
    }

    @Test
    fun `Filter with Popular listing does not load filters again`() = runTest(vt.scheduler) {
        var calls = 0
        val source = mockk<AnimeCatalogueSource>(relaxed = true) {
            every { getFilterList() } answers {
                calls++
                if (calls == 4) throw IllegalStateException("extra load")
                fixture()
            }
            every { id } returns 1L
            every { name } returns "Source"
        }
        val model = createModel(source, listingQuery = GetRemoteAnime.QUERY_POPULAR)

        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))
        model.applySheetFilters()

        assertEquals(3, calls)
        assertFalse(model.state.value.filtersFailed)
        val listing = model.state.value.listing as BrowseAnimeSourceScreenModel.Listing.Search
        assertNull(listing.query)
        assertEquals(1, (listing.filters[0] as TestSelect).state)
    }

    private val sourceFilterScreenModelDialogFilter = BrowseAnimeSourceScreenModel.Dialog.Filter

    private fun source(filters: () -> AnimeFilterList) = mockk<AnimeCatalogueSource>(relaxed = true) {
        every { getFilterList() } answers { filters() }
        every { id } returns 1L
        every { name } returns "Source"
    }

    private fun pagingSource() = object : PagingSource<Long, SAnime>() {
        override suspend fun load(params: LoadParams<Long>): LoadResult<Long, SAnime> =
            LoadResult.Page(emptyList(), null, null)
        override fun getRefreshKey(state: PagingState<Long, SAnime>): Long? = null
    }

    private fun createModel(
        source: AnimeCatalogueSource,
        listingQuery: String = "query",
        search: (Long, String, AnimeFilterList) -> PagingSource<Long, SAnime> = { _, _, _ -> pagingSource() },
    ): BrowseAnimeSourceScreenModel {
        val preferences = InMemoryPreferenceStore()
        return BrowseAnimeSourceScreenModel(
            sourceId = 1L,
            listingQuery = listingQuery,
            sourceManager = mockk(relaxed = true) {
                every { getOrStub(any()) } returns source
            },
            sourcePreferences = SourcePreferences(preferences),
            libraryPreferences = LibraryPreferences(preferences),
            uiPreferences = UiPreferences(preferences),
            coverCache = mockk<AnimeCoverCache>(relaxed = true),
            backgroundCache = mockk<AnimeBackgroundCache>(relaxed = true),
            getRemoteAnime = mockk {
                every { subscribe(any(), any(), any()) } answers {
                    search(firstArg<Long>(), secondArg<String>(), thirdArg<AnimeFilterList>())
                }
            },
            getDuplicateAnimelibAnime = mockk(relaxed = true),
            getCategories = mockk<GetAnimeCategories>(relaxed = true),
            setAnimeDefaultEpisodeFlags = mockk(relaxed = true),
            getAnime = GetAnime(mockk(relaxed = true)),
            networkToLocalAnime = mockk(relaxed = true),
            updateAnime = mockk<UpdateAnime>(relaxed = true),
            addTracks = mockk(relaxed = true),
            getIncognitoState = mockk { every { await(any()) } returns true },
            getFavorites = mockk { every { subscribe(any()) } returns emptyFlow() },
        )
    }
}
