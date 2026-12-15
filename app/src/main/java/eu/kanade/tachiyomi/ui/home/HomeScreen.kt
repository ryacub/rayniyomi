package eu.kanade.tachiyomi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.HomeNavigationTabs
import eu.kanade.domain.ui.model.homeNavigation
import eu.kanade.domain.ui.model.startTab
import eu.kanade.presentation.util.HomeNavigationLayout
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.currentWindowWidthClass
import eu.kanade.presentation.util.homeNavigationLayoutFor
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.download.DownloadsTab
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.NavigationBar
import tachiyomi.presentation.core.components.material.NavigationRail
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.tab.Tab as VoyagerTab

object HomeScreen : Screen() {

    private val librarySearchEvent = Channel<String>()
    private val openTabEvent = Channel<Tab>()
    private val showBottomNavEvent = Channel<Boolean>()

    private const val TAB_FADE_DURATION = 200
    private const val TAB_NAVIGATOR_KEY = "HomeTabs"

    private val uiPreferences: UiPreferences by lazy { appGraph.uiPreferences }
    private val usageAnalytics by lazy { appGraph.usageAnalytics }

    private fun currentStartTab(): eu.kanade.presentation.util.Tab {
        return startTab(uiPreferences.startScreen().get(), uiPreferences.newUi().get())
    }

    private fun currentMovedTab(): eu.kanade.presentation.util.Tab? {
        return homeNavigation(uiPreferences.navStyle().get(), uiPreferences.newUi().get()).movedStyle?.moreTab
    }

    @Composable
    override fun Content() {
        val navStyle by uiPreferences.navStyle().collectAsStateWithLifecycle()
        val newUi by uiPreferences.newUi().collectAsStateWithLifecycle()
        val startScreenPreference = remember { uiPreferences.startScreen() }
        val chipPreference = remember { uiPreferences.libraryMediaChip() }
        val navigation = homeNavigation(navStyle, newUi)
        val navigationLayout = homeNavigationLayoutFor(currentWindowWidthClass())
        val navigator = LocalNavigator.currentOrThrow
        var previousNewUi by rememberSaveable { mutableStateOf(newUi) }
        var lastLoggedTab by rememberSaveable { mutableStateOf<String?>(null) }
        TabNavigator(
            tab = startTab(startScreenPreference.get(), newUi),
            key = TAB_NAVIGATOR_KEY,
        ) { tabNavigator ->
            // Provide usable navigator to content screen
            CompositionLocalProvider(LocalNavigator provides navigator) {
                HomeNavigation(
                    navigation = navigation,
                    newUi = newUi,
                    navigationLayout = navigationLayout,
                )
            }

            val goToStartScreen = {
                val defaultTab = currentStartTab()
                if (defaultTab != currentMovedTab()) {
                    tabNavigator.current = defaultTab
                } else {
                    tabNavigator.current = AnimeLibraryTab
                }
            }
            val defaultTab = currentStartTab()
            val moreTab = currentMovedTab()
            BackHandler(
                enabled = (tabNavigator.current == moreTab || tabNavigator.current != defaultTab) &&
                    (tabNavigator.current != AnimeLibraryTab || defaultTab != moreTab),
                onBack = goToStartScreen,
            )

            LaunchedEffect(newUi) {
                if (previousNewUi && !newUi) {
                    tabNavigator.current = tabAfterSwitchOff(
                        tabNavigator.current,
                        navStyle,
                        startScreenPreference.get(),
                    )
                }
                previousNewUi = newUi
            }

            LaunchedEffect(tabNavigator.current, newUi) {
                val (mapped, chip) = tabForLayout(tabNavigator.current, newUi)
                if (mapped != tabNavigator.current) {
                    chip?.let(chipPreference::set)
                    tabNavigator.current = mapped
                }
            }

            val loggedTab = tabForLayout(tabNavigator.current, newUi).first
            LaunchedEffect(loggedTab) {
                homeTabToLog(loggedTab, lastLoggedTab)?.let {
                    usageAnalytics.logHomeTab(it)
                    lastLoggedTab = it
                }
            }

            LaunchedEffect(Unit) {
                launch {
                    librarySearchEvent.receiveAsFlow().collectLatest {
                        goToStartScreen()
                        when (currentStartTab()) {
                            AnimeLibraryTab -> AnimeLibraryTab.search(it)
                            MangaLibraryTab -> MangaLibraryTab.search(it)
                            LibraryTab -> LibraryTab.search(it)
                            else -> {}
                        }
                    }
                }
                launch {
                    openTabEvent.receiveAsFlow().collectLatest {
                        val (target, chip) = openTabTarget(it, uiPreferences.newUi().get())
                        chip?.let(chipPreference::set)
                        if (it is Tab.Browse && it.toExtensions) {
                            if (!it.anime) {
                                BrowseTab.showExtension()
                            } else {
                                BrowseTab.showAnimeExtension()
                            }
                        }
                        tabNavigator.current = target

                        if (it is Tab.AnimeLib && it.animeIdToOpen != null) {
                            navigator.push(AnimeScreen(it.animeIdToOpen))
                        }
                        if (it is Tab.Library && it.mangaIdToOpen != null) {
                            navigator.push(MangaScreen(it.mangaIdToOpen))
                        }
                        if (it is Tab.More && it.toDownloads) {
                            navigator.push(DownloadsTab)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun HomeNavigation(
        navigation: HomeNavigationTabs,
        newUi: Boolean,
        navigationLayout: HomeNavigationLayout,
    ) {
        if (navigationLayout == HomeNavigationLayout.Drawer) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet {
                        val shownTab = tabForLayout(LocalTabNavigator.current.current, newUi).first
                        navigation.tabs.fastForEach {
                            NavigationDrawerItem(it, shownTab)
                        }
                    }
                },
            ) {
                HomeScaffold(navigation = navigation, newUi = newUi, navigationLayout = navigationLayout)
            }
        } else {
            HomeScaffold(navigation = navigation, newUi = newUi, navigationLayout = navigationLayout)
        }
    }

    @Composable
    private fun HomeScaffold(
        navigation: HomeNavigationTabs,
        newUi: Boolean,
        navigationLayout: HomeNavigationLayout,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val shownTab = tabForLayout(tabNavigator.current, newUi).first
        Scaffold(
            startBar = {
                if (navigationLayout == HomeNavigationLayout.Rail) {
                    NavigationRail {
                        navigation.tabs.fastForEach {
                            NavigationRailItem(it, shownTab)
                        }
                    }
                }
            },
            bottomBar = {
                if (navigationLayout == HomeNavigationLayout.BottomBar) {
                    val bottomNavVisible by produceState(initialValue = true) {
                        showBottomNavEvent.receiveAsFlow().collectLatest { value = it }
                    }
                    AnimatedVisibility(
                        visible = bottomNavVisible && shownTab != navigation.movedStyle?.moreTab,
                        enter = expandVertically(),
                        exit = shrinkVertically(),
                    ) {
                        NavigationBar {
                            navigation.tabs.fastForEach {
                                NavigationBarItem(it, shownTab)
                            }
                        }
                    }
                }
            },
            contentWindowInsets = WindowInsets(0),
        ) { contentPadding ->
            Box(
                modifier = Modifier
                    .padding(contentPadding)
                    .consumeWindowInsets(contentPadding),
            ) {
                AnimatedContent(
                    targetState = shownTab,
                    transitionSpec = {
                        materialFadeThroughIn(
                            initialScale = 1f,
                            durationMillis = TAB_FADE_DURATION,
                        ) togetherWith
                            materialFadeThroughOut(durationMillis = TAB_FADE_DURATION)
                    },
                    label = "tabContent",
                ) {
                    tabNavigator.saveableState(key = "currentTab", it) {
                        it.Content()
                    }
                }
            }
        }
    }

    @Composable
    private fun RowScope.NavigationBarItem(
        tab: eu.kanade.presentation.util.Tab,
        shownTab: VoyagerTab,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = shownTab::class == tab::class
        NavigationBarItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            label = {
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            alwaysShowLabel = true,
        )
    }

    @Composable
    fun NavigationRailItem(
        tab: eu.kanade.presentation.util.Tab,
        shownTab: VoyagerTab,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = shownTab::class == tab::class
        NavigationRailItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            label = {
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            alwaysShowLabel = true,
        )
    }

    @Composable
    private fun NavigationDrawerItem(
        tab: eu.kanade.presentation.util.Tab,
        shownTab: VoyagerTab,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = shownTab::class == tab::class
        NavigationDrawerItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            label = {
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }

    @Composable
    private fun NavigationIconItem(tab: eu.kanade.presentation.util.Tab) {
        BadgedBox(
            badge = {
                when {
                    UpdatesTab::class.isInstance(tab) -> {
                        val count by produceState(initialValue = 0) {
                            val pref = appGraph.libraryPreferences
                            combine(
                                pref.newAnimeUpdatesCount().changes(),
                                pref.newMangaUpdatesCount().changes(),
                            ) { countAnime, countManga -> countAnime + countManga }
                                .collectLatest { value = if (pref.newShowUpdatesCount().get()) it else 0 }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.notification_chapters_generic,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                    BrowseTab::class.isInstance(tab) -> {
                        val count by produceState(initialValue = 0) {
                            val pref = appGraph.sourcePreferences
                            combine(
                                pref.mangaExtensionUpdatesCount().changes(),
                                pref.animeExtensionUpdatesCount().changes(),
                            ) { extCount, animeExtCount -> extCount + animeExtCount }
                                .collectLatest { value = it }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.update_check_notification_ext_updates,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                }
            },
        ) {
            Icon(
                painter = tab.options.icon!!,
                contentDescription = tab.options.title,
            )
        }
    }

    suspend fun search(query: String) {
        librarySearchEvent.send(query)
    }

    suspend fun openTab(tab: Tab) {
        openTabEvent.send(tab)
    }

    suspend fun showBottomNav(show: Boolean) {
        showBottomNavEvent.send(show)
    }

    sealed interface Tab {
        data class AnimeLib(val animeIdToOpen: Long? = null) : Tab
        data class Library(val mangaIdToOpen: Long? = null) : Tab
        data object Updates : Tab
        data object History : Tab
        data class Browse(val toExtensions: Boolean = false, val anime: Boolean = false) : Tab
        data class More(val toDownloads: Boolean) : Tab
    }
}
