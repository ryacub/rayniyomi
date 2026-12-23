package eu.kanade.tachiyomi.ui.browse.sourceprefs

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.preference.DialogPreference
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceManager
import androidx.preference.PreferenceScreen
import androidx.preference.TwoStatePreference
import androidx.preference.getOnBindEditTextListener
import eu.kanade.presentation.browse.BrowseGroupCard
import eu.kanade.presentation.more.settings.LocalPreferenceMinHeight
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.data.preference.SharedPreferencesDataStore
import logcat.LogPriority
import logcat.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.SECONDARY_ALPHA
import tachiyomi.presentation.core.i18n.stringResource

private val JOINED_SIDE_PADDING = 16.dp
private val JOINED_ROW_MIN_HEIGHT = 64.dp

// The row title and summary already carry SECONDARY_ALPHA, so divide it out to land on DISABLED_ALPHA.
private const val DISABLED_ROW_ALPHA = DISABLED_ALPHA / SECONDARY_ALPHA

private data class PreferenceSection(
    val title: String?,
    val entries: List<Preference>,
)

fun buildSourcePreferenceScreen(
    context: Context,
    sourcePreferences: SharedPreferences,
    setup: (PreferenceScreen) -> Unit,
): PreferenceScreen {
    val preferenceManager = PreferenceManager(context)
    preferenceManager.preferenceDataStore = SharedPreferencesDataStore(sourcePreferences)

    val screen = preferenceManager.createPreferenceScreen(context)
    setup(screen)
    normalizePreferenceTree(screen)
    return screen
}

@Composable
fun SourcePreferencesContent(
    preferenceScreen: PreferenceScreen,
    sourcePreferences: SharedPreferences,
    contentPadding: PaddingValues,
    newUi: Boolean = false,
    onChangeRejected: () -> Unit = {},
) {
    val emptyTitle = stringResource(MR.strings.pref_source_preference_empty_title)

    var refreshSignal by rememberSaveable { mutableIntStateOf(0) }
    val listener = remember {
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            refreshSignal++
        }
    }

    DisposableEffect(sourcePreferences) {
        sourcePreferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { sourcePreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val sections = remember(preferenceScreen, refreshSignal) { preferenceScreen.toSections() }

    CompositionLocalProvider(
        LocalPreferenceMinHeight provides if (newUi) JOINED_ROW_MIN_HEIGHT else LocalPreferenceMinHeight.current,
    ) {
        ScrollbarLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            when {
                sections.none { it.entries.isNotEmpty() } -> item {
                    val empty = @Composable { TextPreferenceWidget(title = emptyTitle, onPreferenceClick = null) }
                    if (newUi) {
                        Box(Modifier.padding(horizontal = JOINED_SIDE_PADDING)) { BrowseGroupCard(content = empty) }
                    } else {
                        empty()
                    }
                }
                newUi -> joinedSections(sections, onChangeRejected)
                else -> plainSections(sections, onChangeRejected)
            }
        }
    }
}

private fun LazyListScope.plainSections(
    sections: List<PreferenceSection>,
    onChangeRejected: () -> Unit,
) {
    sections.forEach { section ->
        if (!section.title.isNullOrBlank()) {
            item(key = "header_${section.title}") {
                PreferenceGroupHeader(title = section.title)
            }
        }

        items(
            items = section.entries,
            key = { it.key ?: "pref_${it.hashCode()}" },
        ) { preference ->
            SourcePreferenceRow(preference, newUi = false, onChangeRejected)
        }
    }
}

private fun LazyListScope.joinedSections(sections: List<PreferenceSection>, onChangeRejected: () -> Unit) {
    sections.forEachIndexed { index, section ->
        if (!section.title.isNullOrBlank()) {
            item(key = "header_$index") {
                Text(
                    text = section.title.uppercase(),
                    modifier = Modifier.padding(start = JOINED_SIDE_PADDING + 4.dp, top = 14.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "section_$index") {
            Box(Modifier.padding(horizontal = JOINED_SIDE_PADDING)) {
                BrowseGroupCard {
                    Column {
                        section.entries.forEachIndexed { rowIndex, preference ->
                            key(preference.key ?: "pref_$rowIndex") {
                                if (rowIndex > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Box(if (preference.isEnabled) Modifier else Modifier.alpha(DISABLED_ROW_ALPHA)) {
                                    SourcePreferenceRow(preference, newUi = true, onChangeRejected)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// The preference object keeps its value outside snapshot state, so a skipped call would show a stale value.
@NonSkippableComposable
@Composable
private fun SourcePreferenceRow(preference: Preference, newUi: Boolean, onChangeRejected: () -> Unit) {
    val unavailableTemplate = stringResource(MR.strings.pref_source_preference_value_unavailable)
    val unsupportedSubtitleTemplate = stringResource(MR.strings.pref_source_preference_unsupported_type)
    val missingKey = stringResource(MR.strings.pref_source_preference_missing_key)
    val onText = stringResource(MR.strings.on)
    val offText = stringResource(MR.strings.off)

    val summary = preference.summary?.toString()?.takeUnless { it.isBlank() }
    when (preference) {
        is TwoStatePreference -> {
            val checked = preference.isChecked
            val state = if (checked) onText else offText
            SwitchPreferenceWidget(
                modifier = Modifier.semantics {
                    role = Role.Switch
                    stateDescription = state
                    contentDescription = buildString {
                        append(preference.title?.toString().orEmpty())
                        append(", ")
                        append(state)
                    }
                },
                title = preference.title?.toString().orEmpty(),
                subtitle = summary,
                checked = checked,
                onCheckedChanged = { newValue ->
                    if (preference.callChangeListener(newValue)) {
                        preference.isChecked = newValue
                    } else {
                        onChangeRejected()
                    }
                },
                enabled = preference.isEnabled,
            )
        }

        is ListPreference -> {
            val entryMap = preference.toEntryMap()
            val current = preference.value
            ListPreferenceWidget(
                value = current,
                title = preference.title?.toString().orEmpty(),
                subtitle = resolveListPreferenceSummary(
                    summary = summary,
                    currentValue = current,
                    entries = entryMap,
                    unavailableTemplate = unavailableTemplate,
                ),
                icon = null,
                entries = entryMap,
                onValueChange = { newValue ->
                    if (preference.callChangeListener(newValue)) {
                        preference.value = newValue
                    } else {
                        onChangeRejected()
                    }
                },
                enabled = preference.isEnabled,
            )
        }

        is MultiSelectListPreference -> {
            val entryMap = preference.toEntryMap()
            SourcePreferenceMultiSelectDialog(
                model = SourcePreferenceMultiSelectUiModel(
                    title = preference.title?.toString().orEmpty(),
                    subtitle = summary,
                    entries = entryMap,
                    selectedValues = preference.values,
                    enabled = preference.isEnabled,
                ),
                onValuesConfirmed = { next ->
                    if (preference.callChangeListener(next)) {
                        preference.values = next
                    } else {
                        onChangeRejected()
                    }
                },
            )
        }

        is EditTextPreference -> {
            SourcePreferenceEditTextDialog(
                newUi = newUi,
                model = SourcePreferenceEditTextUiModel(
                    title = preference.title?.toString().orEmpty(),
                    subtitle = summary,
                    dialogTitle = preference.dialogTitle?.toString(),
                    currentValue = preference.text.orEmpty(),
                    enabled = preference.isEnabled,
                    onBindEditText = { editText ->
                        preference.getOnBindEditTextListener()?.onBindEditText(editText)
                    },
                ),
                onValueConfirmed = { candidate ->
                    if (preference.callChangeListener(candidate)) {
                        preference.text = candidate
                        true
                    } else {
                        false
                    }
                },
            )
        }

        else -> {
            val isGenericClickable =
                preference.isSelectable || preference.intent != null ||
                    preference.onPreferenceClickListener != null
            if (isGenericClickable) {
                TextPreferenceWidget(
                    modifier = Modifier.semantics { role = Role.Button },
                    title = preference.title?.toString(),
                    subtitle = summary,
                    onPreferenceClick = { dispatchPreferenceClick(preference) },
                    enabled = preference.isEnabled,
                )
            } else {
                val fallbackTitle = preference.title?.toString()
                    ?.takeUnless { it.isBlank() }
                    ?: preference.javaClass.simpleName
                TextPreferenceWidget(
                    modifier = Modifier.semantics {
                        role = Role.Button
                        contentDescription = fallbackTitle
                    },
                    title = fallbackTitle,
                    subtitle = formatUnsupportedTypeSubtitle(
                        template = unsupportedSubtitleTemplate,
                        typeName = preference.javaClass.simpleName,
                        key = preference.key,
                        keyFallback = missingKey,
                    ),
                    onPreferenceClick = null,
                )
                logcat(tag = "SourcePreferencesRenderer", priority = LogPriority.DEBUG) {
                    "Unsupported source preference rendered as informational row: " +
                        "type=${preference.javaClass.name}, key=${preference.key ?: missingKey}"
                }
            }
        }
    }
}

internal fun resolveListPreferenceSummary(
    summary: String?,
    currentValue: String?,
    entries: Map<String, String>,
    unavailableTemplate: String,
): String? {
    if (!summary.isNullOrBlank()) return summary
    if (currentValue.isNullOrBlank()) return null
    return entries[currentValue] ?: unavailableTemplate.format(currentValue)
}

internal fun formatUnsupportedTypeSubtitle(
    template: String,
    typeName: String,
    key: String?,
    keyFallback: String,
): String {
    val keyOrUnknown = key ?: keyFallback
    return template.format(typeName, keyOrUnknown)
}

private fun ListPreference.toEntryMap(): Map<String, String> {
    val entries = entries ?: emptyArray()
    val values = entryValues ?: emptyArray()
    return buildMap {
        val size = minOf(entries.size, values.size)
        repeat(size) { index ->
            put(values[index].toString(), entries[index].toString())
        }
    }
}

private fun MultiSelectListPreference.toEntryMap(): Map<String, String> {
    val entries = entries ?: emptyArray()
    val values = entryValues ?: emptyArray()
    return buildMap {
        val size = minOf(entries.size, values.size)
        repeat(size) { index ->
            put(values[index].toString(), entries[index].toString())
        }
    }
}

private fun normalizePreferenceTree(group: PreferenceGroup) {
    repeat(group.preferenceCount) { index ->
        val pref = group.getPreference(index)
        pref.isIconSpaceReserved = false
        pref.isSingleLineTitle = false
        if (pref is DialogPreference && pref.dialogTitle.isNullOrBlank()) {
            pref.dialogTitle = pref.title
        }

        if (pref is PreferenceGroup) {
            normalizePreferenceTree(pref)
        }
    }
}

private fun dispatchPreferenceClick(preference: Preference) {
    preference.performClick()
}

private fun PreferenceScreen.toSections(): List<PreferenceSection> {
    val sections = mutableListOf<PreferenceSection>()

    fun collect(group: PreferenceGroup, title: String?) {
        val entries = mutableListOf<Preference>()
        repeat(group.preferenceCount) { index ->
            val pref = group.getPreference(index)
            if (!pref.isVisible) return@repeat

            if (pref is PreferenceCategory) {
                if (entries.isNotEmpty()) {
                    sections += PreferenceSection(title = title, entries = entries.toList())
                    entries.clear()
                }
                collect(pref, pref.title?.toString())
            } else if (pref is PreferenceGroup) {
                collect(pref, pref.title?.toString())
            } else {
                entries += pref
            }
        }

        if (entries.isNotEmpty()) {
            sections += PreferenceSection(title = title, entries = entries.toList())
        }
    }

    collect(this, null)
    return sections
}
