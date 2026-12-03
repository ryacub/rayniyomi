package eu.kanade.presentation.browse

import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.drawable.toBitmap
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.browse.BrowseSourceRow
import tachiyomi.core.common.util.lang.withIOContext
import eu.kanade.domain.source.anime.model.icon as animeIcon
import eu.kanade.domain.source.manga.model.icon as mangaIcon

@Composable
internal fun BrowseSourceIcon(source: BrowseSourceRow, modifier: Modifier = Modifier) {
    val icon = key(source.key) {
        val bitmap by produceState<ImageBitmap?>(null) {
            value = withIOContext {
                val drawable = when (source) {
                    is BrowseSourceRow.Anime -> source.source.animeIcon
                    is BrowseSourceRow.Manga -> source.source.mangaIcon
                }
                drawable?.let {
                    val copy = it.constantState?.newDrawable() ?: it
                    synchronized(copy) { copy.toBitmap().asImageBitmap() }
                }
            }
        }
        bitmap
    }
    val isStub = when (source) {
        is BrowseSourceRow.Anime -> source.source.isStub
        is BrowseSourceRow.Manga -> source.source.isStub
    }
    when {
        icon != null -> Image(bitmap = icon, contentDescription = null, modifier = modifier)
        isStub -> Image(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.error),
            modifier = modifier,
        )
        else -> Image(
            painter = painterResource(if (source.isLocal) R.mipmap.ic_local_source else R.mipmap.ic_default_source),
            contentDescription = null,
            modifier = modifier,
        )
    }
}
