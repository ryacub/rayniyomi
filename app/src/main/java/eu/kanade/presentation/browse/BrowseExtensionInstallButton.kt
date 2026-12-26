package eu.kanade.presentation.browse

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.accentTextOn
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionActions
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionKind
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionRow
import eu.kanade.tachiyomi.ui.browse.EXTENSION_RING_CLOSE_MILLIS
import eu.kanade.tachiyomi.ui.reader.viewer.pager.liveAnimatorDurationScale
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

internal val browseExtensionEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val BUTTON_RESIZE_MILLIS = 200
private const val RING_TURN_MILLIS = 550
private const val RING_ARC = 0.25f

private val browseActionButtonShape = RoundedCornerShape(24.dp)

internal fun extensionMotionEnabled(): Boolean = liveAnimatorDurationScale() != 0f

/** Update or Install. While the install runs it is a ring with a cancel cross, then a check mark. */
@Composable
internal fun BrowseExtensionInstallButton(
    row: BrowseExtensionRow,
    actions: BrowseExtensionActions,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isUpdate = row.kind == BrowseExtensionKind.UPDATE
    val label = stringResource(if (isUpdate) MR.strings.ext_update else MR.strings.ext_install)
    val isIdle = row.installStep == InstallStep.Idle
    // A group composes all its buttons in one frame, so only a button that runs pays for the animation.
    val startsIdle = remember { isIdle }
    var hasRun by remember { mutableStateOf(false) }
    if (!isIdle) hasRun = true
    val action = when (row.installStep) {
        InstallStep.Idle -> Modifier.clickable(interactionSource, indication = null, role = Role.Button) {
            if (isUpdate) actions.onUpdate(row) else actions.onInstall(row)
        }
        InstallStep.Installed -> {
            val installed = stringResource(MR.strings.ext_installed)
            // Its own node, like Cancel, so TalkBack focus can stay on the button when the install ends.
            Modifier.semantics(mergeDescendants = true) { contentDescription = installed }
        }
        else -> {
            val cancel = stringResource(MR.strings.action_cancel)
            Modifier
                .semantics { contentDescription = cancel }
                .clickable(interactionSource, indication = null, role = Role.Button) { actions.onCancel(row) }
        }
    }
    BrowseExtensionPill(interactionSource, modifier.then(action)) { color ->
        if (hasRun) {
            BrowseExtensionChangingLabel(row.installStep, label, startsIdle, color)
        } else {
            BrowseExtensionButtonLabel(label, color)
        }
    }
}

@Composable
internal fun BrowseExtensionUpdateAllButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    BrowseExtensionPill(
        interactionSource = interactionSource,
        modifier = Modifier.clickable(interactionSource, indication = null, role = Role.Button, onClick = onClick),
    ) { color -> BrowseExtensionButtonLabel(stringResource(MR.strings.ext_update_all), color) }
}

/** The filled shape of a button. The touch target around it is at least 48 dp. */
@Composable
private fun BrowseExtensionPill(
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
    content: @Composable (Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fill = colors.primary.copy(alpha = 0.17f).compositeOver(colors.surface)
    val contentColor = colors.accentTextOn(background = fill, primaryShare = 0.7f)
    Box(
        modifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(browseActionButtonShape)
                .background(fill)
                .indication(interactionSource, ripple(color = contentColor)),
        ) {
            content(contentColor)
        }
    }
}

/** Changes between the label and the ring. With [startsIdle] the first change starts from the label. */
@Composable
private fun BrowseExtensionChangingLabel(
    installStep: InstallStep,
    label: String,
    startsIdle: Boolean,
    color: Color,
) {
    val isIdle = installStep == InstallStep.Idle
    val isAnimated = extensionMotionEnabled()
    // The ring that fades out keeps its last step, so a check mark does not turn back into a cross.
    val ringStep = remember { mutableStateOf(installStep) }
    if (!isIdle) ringStep.value = installStep
    val labelState = remember { MutableTransitionState(startsIdle) }
    labelState.targetState = isIdle
    rememberTransition(labelState, label = "extension install button").AnimatedContent(
        transitionSpec = {
            if (isAnimated) {
                fadeIn(tween(BUTTON_RESIZE_MILLIS, easing = browseExtensionEasing)) togetherWith
                    fadeOut(tween(BUTTON_RESIZE_MILLIS, easing = browseExtensionEasing)) using
                    SizeTransform { _, _ -> tween(BUTTON_RESIZE_MILLIS, easing = browseExtensionEasing) }
            } else {
                EnterTransition.None togetherWith ExitTransition.None using SizeTransform { _, _ -> snap() }
            }
        },
        contentAlignment = Alignment.Center,
    ) { showsLabel ->
        if (showsLabel) {
            // The label that fades out is no longer the button.
            BrowseExtensionButtonLabel(label, color, if (isIdle) Modifier else Modifier.clearAndSetSemantics {})
        } else {
            BrowseExtensionProgressRing(
                isFinished = ringStep.value == InstallStep.Installed,
                color = color,
            )
        }
    }
}

@Composable
private fun BrowseExtensionButtonLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .heightIn(min = 36.dp)
            .wrapContentHeight()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        color = color,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun BrowseExtensionProgressRing(isFinished: Boolean, color: Color) {
    val isAnimated = extensionMotionEnabled()
    val closed: State<Float> = animateFloatAsState(
        targetValue = if (isFinished) 1f else 0f,
        animationSpec = if (isAnimated) {
            tween(EXTENSION_RING_CLOSE_MILLIS, easing = browseExtensionEasing)
        } else {
            snap()
        },
        label = "extension ring close",
    )
    val isClosed by remember(closed) { derivedStateOf { closed.value == 1f } }
    // A preview gets a still arc, so its screenshot is the same each time.
    val angle = if (isAnimated && !isClosed && !LocalInspectionMode.current) rememberRingAngle() else null

    Box(Modifier.size(36.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { RING_ARC + (1f - RING_ARC) * closed.value },
            modifier = Modifier.size(32.dp).graphicsLayer { rotationZ = angle?.value ?: 0f },
            color = color,
            strokeWidth = 2.4.dp,
            trackColor = Color.Transparent,
            gapSize = 0.dp,
        )
        Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = null,
            modifier = Modifier.size(18.dp).graphicsLayer { alpha = 1f - closed.value },
            tint = color,
        )
        Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            // Draws the mark from left to right.
            modifier = Modifier.size(18.dp).drawWithContent {
                clipRect(right = size.width * closed.value) { this@drawWithContent.drawContent() }
            },
            tint = color,
        )
    }
}

@Composable
private fun rememberRingAngle(): State<Float> = rememberInfiniteTransition(label = "extension ring")
    .animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(RING_TURN_MILLIS, easing = LinearEasing)),
        label = "extension ring angle",
    )
