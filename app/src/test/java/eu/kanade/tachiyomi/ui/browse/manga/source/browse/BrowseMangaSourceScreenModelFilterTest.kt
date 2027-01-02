package eu.kanade.tachiyomi.ui.browse.manga.source.browse

import androidx.paging.PagingSource
import androidx.paging.PagingState
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterEdit
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseMangaSourceScreenModelFilterTest {
    private val vt = VirtualTime()

    private class TestSelect(name: String, options: List<String>, state: Int = 0) :
        Filter.Select<String>(name, options.toTypedArray(), state)
    private class TestCheckBox(name: String, state: Boolean = false) : Filter.CheckBox(name, state)
    private class TestGroup(name: String, state: List<Filter<*>>) : Filter.Group<Filter<*>>(name, state)

    private fun fixture(order: List<String> = listOf("Drama", "Action")) = FilterList(
        listOf(
            TestSelect("Genre", order, 0),
            TestCheckBox("Complete", false),
            TestGroup("Group", listOf(TestCheckBox("On", false))),
        ),
    )

    @BeforeEach
    fun setUp() = vt.setUpMain()

    @AfterEach
    fun tearDown() = vt.tearDownMain()

    @Test
    fun `an edit without Filter does not reach the next page`() = runTest(vt.scheduler) {
        val requests = mutableListOf<FilterList>()
        val source = source { fixture() }
        val model = createModel(source) { _, _, filters ->
            requests += filters
            pagingSource()
        }
        model.mangaPagerFlowFlow.first()
        val initialListing = model.state.value.listing
        val firstFilters = requests.single()

        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))
        model.setDialog(null)

        assertEquals(initialListing, model.state.value.listing)
        assertEquals(0, (firstFilters[0] as TestSelect).state)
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

        model.resetSheetFilters()

        assertEquals(0, model.state.value.filterSheet?.count)
        assertEquals(0, (model.state.value.filterSheet?.values?.get(0) as SourceFilterValue.Select).selected)
    }

    @Test
    fun `opening an unchanged sheet takes filters that the source loaded later`() = runTest(vt.scheduler) {
        var current = FilterList()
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
    fun `a valid empty list is not a failure`() = runTest(vt.scheduler) {
        val model = createModel(source { FilterList() })

        assertFalse(model.state.value.filtersFailed)
        assertNotNull(model.state.value.filterSheet)
        assertTrue(model.state.value.filterSheet?.values?.isEmpty() == true)
    }

    @Test
    fun `a failed list is a failure`() = runTest(vt.scheduler) {
        val model = createModel(source(null))

        assertTrue(model.state.value.filtersFailed)
        assertNull(model.state.value.filterSheet)
    }

    @Test
    fun `a failure on Filter keeps the draft and does not search`() = runTest(vt.scheduler) {
        var fail = false
        val model = createModel(source { if (fail) null else fixture() })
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
        assertEquals(SourceFilterScreenModelDialogFilter, model.state.value.dialog)
        assertEquals(0, (model.state.value.filterSheet?.values?.get(0) as SourceFilterValue.Select).selected)
    }

    @Test
    fun `a changed nested kind does not search`() = runTest(vt.scheduler) {
        var current = fixture()
        val model = createModel(source { current })
        val initialListing = model.state.value.listing
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(2, 0), SourceFilterEdit.ToggleCheckBox)
        current = FilterList(
            listOf(
                TestSelect("Genre", listOf("Drama", "Action"), 0),
                TestCheckBox("Complete", false),
                TestGroup("Group", listOf(TestSelect("On", listOf("A"), 0))),
            ),
        )

        model.applySheetFilters()

        assertTrue(model.state.value.listing === initialListing)
        assertEquals(true, model.state.value.filterSheet?.filtersChanged)
    }

    @Test
    fun `the same shape searches with the same named option`() = runTest(vt.scheduler) {
        val model = createModel(source { fixture() })
        model.openSourceFilterSheet()
        model.editSheetFilter(listOf(0), SourceFilterEdit.Choose(1))

        model.applySheetFilters()

        val listing = model.state.value.listing as BrowseMangaSourceScreenModel.Listing.Search
        assertEquals(1, (listing.filters[0] as TestSelect).state)
        assertNull(model.state.value.dialog)
    }

    private val SourceFilterScreenModelDialogFilter = BrowseMangaSourceScreenModel.Dialog.Filter

    private fun source(filters: () -> FilterList?) = mockk<CatalogueSource>(relaxed = true) {
        every { getFilterList() } answers { filters() }
        every { id } returns 1L
        every { name } returns "Source"
    }

    private fun pagingSource() = object : PagingSource<Long, SManga>() {
        override suspend fun load(params: LoadParams<Long>): LoadResult<Long, SManga> =
            LoadResult.Page(emptyList(), null, null)
        override fun getRefreshKey(state: PagingState<Long, SManga>): Long? = null
    }

    private fun createModel(
        source: CatalogueSource,
        subscribe: (Long, String, FilterList) -> PagingSource<Long, SManga> = { _, _, _ -> pagingSource() },
    ): BrowseMangaSourceScreenModel {
        val preferences = InMemoryPreferenceStore()
        return BrowseMangaSourceScreenModel(
            sourceId = 1L,
            listingQuery = "query",
            sourceManager = mockk(relaxed = true) {
                every { getOrStub(any()) } returns source
            },
            sourcePreferences = SourcePreferences(preferences),
            libraryPreferences = LibraryPreferences(preferences),
            uiPreferences = UiPreferences(preferences),
            coverCache = mockk<MangaCoverCache>(relaxed = true),
            getRemoteManga = mockk {
                every { subscribe(any(), any(), any()) } answers {
                    subscribe(firstArg(), secondArg(), thirdArg())
                }
            },
            getDuplicateLibraryManga = mockk(relaxed = true),
            getCategories = mockk<GetMangaCategories>(relaxed = true),
            setMangaDefaultChapterFlags = mockk(relaxed = true),
            getAnime = GetManga(mockk(relaxed = true)),
            networkToLocalAnime = mockk(relaxed = true),
            updateManga = mockk<UpdateManga>(relaxed = true),
            addTracks = mockk(relaxed = true),
            getIncognitoState = mockk { every { await(any()) } returns true },
            getFavorites = mockk { every { subscribe(any()) } returns emptyFlow() },
        )
    }
}
