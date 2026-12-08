package eu.kanade.tachiyomi.ui.library

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.presentation.util.Tab
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

data object LibraryTab : Tab {

    override val options: TabOptions
        @Composable
        get() = TabOptions(
            index = 0u,
            title = stringResource(MR.strings.label_library),
        )

    @Composable
    override fun Content() {
    }
}
