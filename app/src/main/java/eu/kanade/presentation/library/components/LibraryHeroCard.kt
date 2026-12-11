package eu.kanade.presentation.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.formatEpisodeNumber
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

private val HeroShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(13.dp)
private val BandHeight = 208.dp

@Composable
fun LibraryHeroCard(
    hero: LibraryHero,
    onResume: () -> Unit,
    onOpenList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isAnime = hero.media == PillMedia.ANIME
    val accent = if (isAnime) colors.primary else colors.tertiary
    val numberLabel = if (isAnime) {
        AYMR.strings.library_hero_episode_number
    } else {
        AYMR.strings.library_hero_chapter_number
    }
    val number = if (isAnime) formatEpisodeNumber(hero.itemNumber) else formatChapterNumber(hero.itemNumber)
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(HeroShape)
            .background(colors.surfaceContainer),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(BandHeight)) {
            AsyncImage(
                model = hero.coverData,
                contentDescription = null,
                placeholder = ColorPainter(colors.surfaceContainerHighest),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.45f to Color.Transparent,
                            1f to colors.surfaceContainer,
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                HeroPill(
                    text = stringResource(
                        if (isAnime) {
                            AYMR.strings.library_hero_continue_playback
                        } else {
                            AYMR.strings.library_hero_continue_reading
                        },
                    ),
                )
                HeroPill(
                    text = listOf(hero.sourceName, hero.language.uppercase())
                        .filter { it.isNotEmpty() }
                        .joinToString(" • "),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = hero.title,
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(numberLabel, number),
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
            if (hero.itemName.isNotBlank()) {
                Text(
                    text = hero.itemName,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HeroProgressBar(fraction = hero.progress.fraction(), color = accent)
            val pageProgress = (hero.progress as? HeroProgress.InItem)?.takeIf { !isAnime }
            if (pageProgress != null) {
                Text(
                    text = stringResource(
                        AYMR.strings.library_hero_percent_read,
                        (pageProgress.fraction * 100).toInt(),
                    ),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onResume,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isAnime) 44.dp else 48.dp),
                ) {
                    Icon(
                        imageVector = if (isAnime) Icons.Filled.PlayArrow else Icons.Outlined.Book,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (isAnime) {
                            stringResource(AYMR.strings.library_hero_resume_episode, number)
                        } else {
                            stringResource(AYMR.strings.library_hero_resume_reading)
                        },
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                IconButton(
                    onClick = onOpenList,
                    modifier = Modifier.size(44.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ViewList,
                        contentDescription = stringResource(
                            if (isAnime) {
                                AYMR.strings.library_hero_episode_list
                            } else {
                                AYMR.strings.library_hero_chapter_list
                            },
                        ),
                    )
                }
            }
        }
    }
}

private fun HeroProgress.fraction(): Float = when (this) {
    is HeroProgress.InItem -> fraction
    is HeroProgress.OfTitle -> if (total > 0) (viewed.toFloat() / total).coerceIn(0f, 1f) else 0f
}

@Composable
private fun HeroPill(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .height(26.dp)
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.67f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun HeroProgressBar(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(3.dp)
                .background(color),
        )
    }
}

private val AnimeHero = LibraryHero(
    id = 1,
    coverData = AnimeCover(animeId = 1, sourceId = 1, isAnimeFavorite = true, url = null, lastModified = 0),
    title = "Frieren: Beyond Journey's End",
    sourceName = "AnimeKai",
    language = "en",
    media = PillMedia.ANIME,
    itemNumber = 8.0,
    itemName = "The Hero of the Village",
    progress = HeroProgress.InItem(0.4f),
)

private val MangaHero = LibraryHero(
    id = 2,
    coverData = MangaCover(mangaId = 2, sourceId = 2, isMangaFavorite = true, url = null, lastModified = 0),
    title = "Monster",
    sourceName = "MangaDex",
    language = "ja",
    media = PillMedia.MANGA,
    itemNumber = 12.0,
    itemName = "Chapter Twelve",
    progress = HeroProgress.OfTitle(viewed = 11, total = 162),
)

@BoardWidthPreview
@Composable
private fun LibraryHeroCardAnimePreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                LibraryHeroCard(hero = AnimeHero, onResume = {}, onOpenList = {})
            }
        }
    }
}

@BoardWidthPreview
@Composable
private fun LibraryHeroCardMangaPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                LibraryHeroCard(hero = MangaHero, onResume = {}, onOpenList = {})
            }
        }
    }
}

@BoardWidthPreview
@Composable
private fun LibraryHeroCardMangaPageProgressPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                LibraryHeroCard(
                    hero = MangaHero.copy(progress = HeroProgress.InItem(0.25f)),
                    onResume = {},
                    onOpenList = {},
                )
            }
        }
    }
}
