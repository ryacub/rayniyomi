package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionActions
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionGroups
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionKind
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionRow
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(AndroidJUnit4::class)
class BrowseExtensionsContentAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun failedInstallShowsInstallFailedWithRetryAndDismissForAnimeAndManga() {
        val rows = listOf(
            animeRow("AnimeToki", "a.toki", BrowseExtensionKind.AVAILABLE, InstallStep.Error),
            mangaRow("MangaToki", "m.toki", BrowseExtensionKind.AVAILABLE, InstallStep.Error),
        )
        val retried = mutableListOf<String>()
        val dismissed = mutableListOf<String>()
        show(
            groups = groups(available = rows),
            actions = BrowseExtensionActions(
                onRetry = { retried += it.name },
                onDismissError = { dismissed += it.name },
            ),
        )

        composeRule.onAllNodesWithText(context.stringResource(AYMR.strings.ext_install_failed)).assertCountEquals(2)
        composeRule.onAllNodesWithContentDescription(context.stringResource(MR.strings.action_retry))[0].performClick()
        composeRule.onAllNodesWithContentDescription(context.stringResource(MR.strings.action_close))[1].performClick()

        assertEquals(listOf("AnimeToki"), retried)
        assertEquals(listOf("MangaToki"), dismissed)
    }

    @Test
    fun failedUpdateShowsUpdateFailedWithRetryAndDismiss() {
        show(
            groups = groups(
                updates = listOf(mangaRow("MangaToki", "m.toki", BrowseExtensionKind.UPDATE, InstallStep.Error)),
            ),
        )

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.ext_update_failed)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_retry)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_close)).assertIsDisplayed()
    }

    @Test
    fun needsActionRowsShowTheirTagAndAction() {
        show(
            groups = groups(
                needsAction = listOf(
                    mangaRow("Shady", "m.shady", BrowseExtensionKind.ACTION, untrusted = true),
                    animeRow("Old", "a.old", BrowseExtensionKind.ACTION, obsolete = true),
                ),
            ),
        )

        composeRule.onNodeWithText(
            context.stringResource(AYMR.strings.browse_needs_action).uppercase(),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(MR.strings.ext_untrusted).uppercase()).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(MR.strings.ext_obsolete).uppercase()).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(MR.strings.ext_trust)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(MR.strings.ext_uninstall)).assertIsDisplayed()
    }

    @Test
    fun updatesCardShowsTheCountAndUpdateAllUnderAll() {
        var updatedAll = 0
        show(
            groups = groups(
                updates = listOf(
                    animeRow("AnimeToki", "a.toki", BrowseExtensionKind.UPDATE),
                    mangaRow("MangaToki", "m.toki", BrowseExtensionKind.UPDATE),
                ),
            ),
            actions = BrowseExtensionActions(onUpdateAll = { updatedAll++ }),
        )

        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.browse_updates_pending, 2, 2),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(MR.strings.ext_update_all)).performClick()
        assertEquals(1, updatedAll)
        val animeSubtitle = context.stringResource(AYMR.strings.label_anime) + " ·"
        composeRule.onNodeWithText(animeSubtitle, substring = true).assertIsDisplayed()
    }

    @Test
    fun anInstalledRowWithoutAnUpdateShowsDismissButNoRetryOnError() {
        show(
            groups = groups(
                installed = listOf(mangaRow("Plain", "m.plain", BrowseExtensionKind.INSTALLED, InstallStep.Error)),
            ),
        )

        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_close)).assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription(
            context.stringResource(MR.strings.action_retry),
        ).assertCountEquals(0)
    }

    @Test
    fun anAvailableRowWithoutSourcesShowsNoWebViewAction() {
        show(groups = groups(available = listOf(mangaRow("Bare", "m.bare", BrowseExtensionKind.AVAILABLE))))

        composeRule.onNodeWithText(context.stringResource(MR.strings.ext_install)).assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription(context.stringResource(MR.strings.action_open_in_web_view))
            .assertCountEquals(0)
    }

    @Test
    fun theMediaLabelShowsUnderAllAndIsAbsentUnderAnimeForInstalledRows() {
        val rows = listOf(animeRow("AnimeToki", "a.toki", BrowseExtensionKind.INSTALLED))
        val label = context.stringResource(AYMR.strings.label_anime) + " ·"
        show(groups = groups(installed = rows), media = BrowseMedia.ALL)
        composeRule.onNodeWithText(label, substring = true).assertIsDisplayed()
    }

    @Test
    fun theMediaLabelIsAbsentUnderAnime() {
        val rows = listOf(animeRow("AnimeToki", "a.toki", BrowseExtensionKind.INSTALLED))
        val label = context.stringResource(AYMR.strings.label_anime) + " ·"
        show(groups = groups(installed = rows), media = BrowseMedia.ANIME)
        composeRule.onAllNodesWithText(label, substring = true).assertCountEquals(0)
    }

    @Test
    fun theReposCardIsAButtonWithAName() {
        show(groups = groups(installed = listOf(animeRow("AnimeToki", "a.toki", BrowseExtensionKind.INSTALLED))))

        composeRule.onNode(hasClickAction() and hasText(context.stringResource(MR.strings.label_extension_repos)))
            .assertIsDisplayed()
    }

    private fun show(
        groups: BrowseExtensionGroups,
        actions: BrowseExtensionActions = BrowseExtensionActions(),
        media: BrowseMedia = BrowseMedia.ALL,
    ) {
        composeRule.setContent {
            MaterialTheme {
                Content(groups, actions, media)
            }
        }
    }

    @Composable
    private fun Content(groups: BrowseExtensionGroups, actions: BrowseExtensionActions, media: BrowseMedia) {
        BrowseExtensionsContent(
            media = media,
            groups = groups,
            query = "",
            showPermissionBanner = false,
            repoCount = 1,
            contentPadding = PaddingValues(),
            actions = actions,
        )
    }

    private fun groups(
        updates: List<BrowseExtensionRow> = emptyList(),
        needsAction: List<BrowseExtensionRow> = emptyList(),
        installed: List<BrowseExtensionRow> = emptyList(),
        available: List<BrowseExtensionRow> = emptyList(),
    ) = BrowseExtensionGroups(
        updates = updates,
        needsAction = needsAction,
        installed = installed,
        available = if (available.isEmpty()) emptyList() else listOf("en" to available),
        isLoading = false,
        isRefreshing = false,
    )

    private fun animeRow(
        name: String,
        pkgName: String,
        kind: BrowseExtensionKind,
        step: InstallStep = InstallStep.Idle,
        untrusted: Boolean = false,
        obsolete: Boolean = false,
    ): BrowseExtensionRow {
        val extension: AnimeExtension = when {
            untrusted -> AnimeExtension.Untrusted(name, pkgName, "1.0", 1, 1.0, "hash")
            kind == BrowseExtensionKind.AVAILABLE -> AnimeExtension.Available(
                name = name,
                pkgName = pkgName,
                versionName = "1.0",
                versionCode = 1,
                libVersion = 1.0,
                lang = "en",
                isNsfw = false,
                sources = emptyList(),
                apkName = "$pkgName.apk",
                iconUrl = "",
                repoUrl = "https://example.test",
                signingKeyFingerprint = "hash",
            )
            else -> AnimeExtension.Installed(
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
                hasUpdate = kind == BrowseExtensionKind.UPDATE,
                isObsolete = obsolete,
                isShared = false,
                signatureHash = "hash",
            )
        }
        return BrowseExtensionRow.Anime(AnimeExtensionUiModel.Item(extension, step), kind)
    }

    private fun mangaRow(
        name: String,
        pkgName: String,
        kind: BrowseExtensionKind,
        step: InstallStep = InstallStep.Idle,
        untrusted: Boolean = false,
    ): BrowseExtensionRow {
        val extension: MangaExtension = when {
            untrusted -> MangaExtension.Untrusted(name, pkgName, "1.0", 1, 1.0, "hash")
            kind == BrowseExtensionKind.AVAILABLE -> MangaExtension.Available(
                name = name,
                pkgName = pkgName,
                versionName = "1.0",
                versionCode = 1,
                libVersion = 1.0,
                lang = "en",
                isNsfw = false,
                sources = emptyList(),
                apkName = "$pkgName.apk",
                iconUrl = "",
                repoUrl = "https://example.test",
                signingKeyFingerprint = "hash",
            )
            else -> MangaExtension.Installed(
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
                hasUpdate = kind == BrowseExtensionKind.UPDATE,
                isShared = false,
                signatureHash = "hash",
            )
        }
        return BrowseExtensionRow.Manga(MangaExtensionUiModel.Item(extension, step), kind)
    }
}
