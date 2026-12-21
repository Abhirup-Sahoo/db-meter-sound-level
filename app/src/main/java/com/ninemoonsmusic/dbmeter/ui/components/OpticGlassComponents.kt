package com.ninemoonsmusic.dbmeter.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Stable
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTokens
import com.ninemoonsmusic.dbmeter.ui.glass.isAppDarkTheme
import com.ninemoonsmusic.dbmeter.ui.glass.rememberPrefersReducedMotion
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassProgressStyle
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTabItem
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassButton
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassPreset
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassProgress
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassSurface
import com.ninemoonsmusic.dbmeter.ui.glass.AppGlassTabBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Smoked Optical Glass II — OPTIC Surface.
 *
 * Uses cached native Compose gradients, subtle directional specular edge highlights,
 * and restrained inner shading without stacked blur layers so it maintains 60 FPS
 * on API 24+ even during 10 Hz acoustic metering.
 */
@Composable
fun SmokedGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppGlassTokens.CardCornerRadius,
    accentColor: Color? = null,
    capsuleMode: Boolean = false,
    elevation: Dp = 0.dp,
    dark: Boolean = isAppDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    AppGlassSurface(
        modifier = modifier,
        preset = AppGlassPreset.REGULAR,
        cornerRadius = if (capsuleMode) AppGlassTokens.PillCornerRadius else cornerRadius,
        accentColor = accentColor,
        useLiveBackdrop = false,
        elevation = elevation,
        dark = dark,
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun SmokedGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = true,
    isDestructive: Boolean = false,
    cornerRadius: Dp = AppGlassTokens.ControlCornerRadius,
    accentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    AppGlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        isPrimary = isPrimary,
        isDestructive = isDestructive,
        accentColor = accentColor ?: AppGlassTokens.CyanAccent,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Data model for [LiquidSegmentedTabs] slots.
 */
data class OpticTabItem<T>(
    val id: T,
    val label: String,
    val icon: ImageVector? = null
)

/**
 * OPTIC Micro-Interaction A: **Liquid Tabs**.
 * Single smoked-glass capsule container with sliding optical indicator, restrained cyan/teal
 * active border, press feedback, zero layout shift, and TalkBack tab semantics.
 */
@Composable
fun <T> LiquidSegmentedTabs(
    items: List<OpticTabItem<T>>,
    selectedId: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    height: Dp = AppGlassTokens.TabBarHeight
) {
    val nativeItems = remember(items) {
        items.map { AppGlassTabItem(id = it.id, label = it.label, icon = it.icon) }
    }
    AppGlassTabBar(
        items = nativeItems,
        selectedId = selectedId,
        onSelect = onSelect,
        modifier = modifier,
        accentColor = accentColor,
        height = height
    )
}

/**
 * OPTIC Micro-Interaction G: **Theme Switch** & Segmented Option Toggle.
 * Smooth sliding smoked-glass selector with crisp active icon & label transition.
 */
@Composable
fun <T> GlassToggle(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector)? = null,
    accentColor: Color? = null
) {
    val items = remember(options) {
        options.map { opt ->
            OpticTabItem(
                id = opt,
                label = label(opt),
                icon = icon?.invoke(opt)
            )
        }
    }
    LiquidSegmentedTabs(
        items = items,
        selectedId = selected,
        onSelect = onSelect,
        modifier = modifier,
        accentColor = accentColor,
        height = 48.dp
    )
}

/**
 * OPTIC Micro-Interaction E: **Live Search**.
 * Smoked-glass search capsule with focus illumination, clear action, and live result badge.
 * Never triggers network requests on keystrokes; caller performs debounced local filtering.
 */
@Composable
fun GlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    resultCountText: String? = null,
    onSearchAction: (() -> Unit)? = null
) {
    val isDark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    var isFocused by remember { mutableStateOf(false) }

    val activeAccent = if (isDark) AppGlassTokens.DarkTealPrimary else AppGlassTokens.LightTealPrimary
    val borderAccent by animateColorAsState(
        targetValue = if (isFocused) activeAccent else Color.Transparent,
        animationSpec = if (reducedMotion) snap() else tween(AppGlassTokens.MotionFastMs),
        label = "searchFocusBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isFocused || query.isNotEmpty()) {
            activeAccent
        } else if (isDark) {
            AppGlassTokens.DarkTextMuted
        } else {
            AppGlassTokens.LightTextMuted
        },
        animationSpec = if (reducedMotion) snap() else tween(AppGlassTokens.MotionFastMs),
        label = "searchIconTint"
    )
    val textColor = if (isDark) AppGlassTokens.DarkTextPrimary else AppGlassTokens.LightTextPrimary
    val hintColor = if (isDark) AppGlassTokens.DarkTextMuted else AppGlassTokens.LightTextMuted

    AppGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppGlassTokens.SearchFieldHeight),
        preset = AppGlassPreset.REGULAR,
        cornerRadius = AppGlassTokens.PillCornerRadius,
        accentColor = if (isFocused) borderAccent else null,
        useLiveBackdrop = true,
        elevation = if (isFocused) 4.dp else 2.dp,
        dark = isDark,
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = hintColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(activeAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { onSearchAction?.invoke() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            if (query.isEmpty()) contentDescription = placeholder
                        }
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }

            if (!resultCountText.isNullOrBlank() && query.isNotBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = resultCountText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = activeAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(activeAccent.copy(alpha = if (isDark) 0.16f else 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(tween(130)) + scaleIn(tween(130), initialScale = 0.8f),
                exit = fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.8f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Clear search"
                        }
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = hintColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

enum class GlassProgressStyle { LinearPill, CircularRing }

/**
 * OPTIC Micro-Interaction C: **Live Download** Progress Indicator.
 * Smoked-glass pill bar or circular progress ring with smooth monotonic fill and
 * subtle indeterminate connecting state that stops cleanly when complete or idle.
 */
@Composable
fun GlassProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    indeterminate: Boolean = false,
    style: GlassProgressStyle = GlassProgressStyle.LinearPill,
    accentColor: Color? = null,
    centerContent: (@Composable BoxScope.() -> Unit)? = null
) {
    val resolvedAccent = accentColor ?: AppGlassTokens.CyanAccent
    AppGlassProgress(
        progress = progress,
        modifier = modifier,
        indeterminate = indeterminate,
        style = if (style == GlassProgressStyle.LinearPill) {
            AppGlassProgressStyle.LinearPill
        } else {
            AppGlassProgressStyle.CircularRing
        },
        accentColor = resolvedAccent,
        centerContent = centerContent
    )
}

/**
 * OPTIC Micro-Interaction H: **Split Confirm**.
 * Explicit confirmation dialog splitting Cancel and Confirm into distinct optical glass actions
 * so destructive operations (Delete All History, Reset Calibration, Clear Settings) never fire
 * accidentally.
 */
@Composable
fun GlassConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelLabel: String = "Cancel",
    isDestructive: Boolean = true,
    icon: ImageVector = Icons.Rounded.WarningAmber
) {
    val isDark = isAppDarkTheme()
    val accent = if (isDestructive) {
        if (isDark) AppGlassTokens.DarkWarningRed else AppGlassTokens.LightWarningRed
    } else {
        if (isDark) AppGlassTokens.DarkTealPrimary else AppGlassTokens.LightTealPrimary
    }

    LiquidGlassDialog(
        onDismissRequest = onDismiss,
        accentColor = accent
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = if (isDark) 0.16f else 0.12f))
                    .border(0.85.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SmokedGlassButton(
                onClick = onDismiss,
                isPrimary = false,
                isDestructive = false,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                Text(
                    text = cancelLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            SmokedGlassButton(
                onClick = onConfirm,
                isPrimary = !isDestructive,
                isDestructive = isDestructive,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * OPTIC Inline Confirmation Badge (**Liquid Copy** / **Magnetic Save** / Action status feedback).
 */
@Composable
fun GlassActionFeedback(
    visible: Boolean,
    message: String,
    modifier: Modifier = Modifier,
    isSuccess: Boolean = true,
    icon: ImageVector = Icons.Rounded.Check
) {
    val isDark = isAppDarkTheme()
    val reducedMotion = rememberPrefersReducedMotion()
    val accent = if (isSuccess) {
        if (isDark) AppGlassTokens.DarkSuccess else AppGlassTokens.LightSuccess
    } else {
        if (isDark) AppGlassTokens.DarkTealPrimary else AppGlassTokens.LightTealPrimary
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(if (reducedMotion) snap() else tween(AppGlassTokens.MotionFastMs)) +
            scaleIn(if (reducedMotion) snap() else tween(AppGlassTokens.MotionFastMs), initialScale = 0.92f),
        exit = fadeOut(if (reducedMotion) snap() else tween(140)) +
            scaleOut(if (reducedMotion) snap() else tween(140), targetScale = 0.92f)
    ) {
        SmokedGlassSurface(
            cornerRadius = AppGlassTokens.CapsuleRadius,
            accentColor = accent,
            capsuleMode = true,
            elevation = 4.dp,
            dark = isDark
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * OPTIC Micro-Interaction F: **Hold to Delete**.
 * Shows a live optical sweep indicator while pressed (`750ms`). Early release cleanly cancels.
 * Includes an accessible long-click semantic action and invokes [onEarlyReleaseHint] on quick taps.
 */
@Composable
fun HoldToDeleteButton(
    itemLabel: String,
    onConfirmHoldDelete: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMs: Long = AppGlassTokens.HoldToDeleteDurationMs,
    onEarlyReleaseHint: (() -> Unit)? = null
) {
    val isDark = isAppDarkTheme()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val warningColor = if (isDark) AppGlassTokens.DarkWarningRed else AppGlassTokens.LightWarningRed

    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var holdGeneration by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                warningColor.copy(alpha = if (isHolding) 0.16f else 0.08f)
            )
            .border(
                width = 0.85.dp,
                color = warningColor.copy(alpha = if (isHolding) 0.65f else 0.28f),
                shape = RoundedCornerShape(14.dp)
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "Hold to delete $itemLabel"
                role = Role.Button
                onLongClick(label = "Delete $itemLabel") {
                    onConfirmHoldDelete()
                    true
                }
            }
            .pointerInput(itemLabel, holdDurationMs) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val generation = ++holdGeneration
                    isHolding = true
                    holdProgress = 0f

                    var completed = false
                    val progressJob = scope.launch {
                        val startNs = withFrameNanos { it }
                        while (isHolding && generation == holdGeneration) {
                            val nowNs = withFrameNanos { it }
                            val elapsedMs = (nowNs - startNs) / 1_000_000L
                            holdProgress = OpticInteractionPolicy.computeHoldProgressFraction(
                                elapsedMs = elapsedMs,
                                targetDurationMs = holdDurationMs
                            )
                            if (OpticInteractionPolicy.isHoldActionTriggered(elapsedMs, holdDurationMs)) {
                                completed = true
                                isHolding = false
                                holdProgress = 1f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onConfirmHoldDelete()
                                break
                            }
                        }
                    }

                    waitForUpOrCancellation()
                    if (!completed && isHolding && generation == holdGeneration) {
                        val wasQuickRelease = holdProgress < 0.85f
                        isHolding = false
                        holdProgress = 0f
                        progressJob.cancel()
                        if (wasQuickRelease) {
                            onEarlyReleaseHint?.invoke()
                        }
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            if (holdProgress > 0f) {
                val fillW = size.width * holdProgress
                drawRoundRect(
                    color = warningColor.copy(alpha = 0.24f),
                    size = Size(fillW, size.height),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = warningColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isHolding) "Hold..." else "Hold",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = warningColor
            )
        }
    }
}

/**
 * Reusable Animated Save/Saved label transition helper for **Magnetic Save**.
 */
@Composable
fun MagneticSaveStatusLabel(
    isSaved: Boolean,
    defaultLabel: String = "Save Session",
    savedLabel: String = "Saved"
) {
    AnimatedContent(
        targetState = isSaved,
        transitionSpec = {
            (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.92f)) togetherWith
                (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.92f))
        },
        label = "magneticSaveLabel"
    ) { saved ->
        Text(
            text = if (saved) savedLabel else defaultLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Coordinates **D. Liquid Copy** clipboard writes and transient confirmation banner state.
 */
@Stable
class LiquidCopyController internal constructor(
    private val clipboardManager: ClipboardManager,
    private val haptics: HapticFeedback,
    private val onFeedback: (String?) -> Unit
) {
    fun copyDbValue(valueDb: Float, hasValidMeasurement: Boolean, label: String? = null): Boolean {
        val formatted = OpticInteractionPolicy.formatCopyableDbValue(
            valueDb = valueDb,
            hasValidMeasurement = hasValidMeasurement,
            prefix = label
        ) ?: return false
        clipboardManager.setText(AnnotatedString(formatted))
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onFeedback("Copied $formatted")
        return true
    }

    fun copyDisplayText(rawValue: String, label: String? = null): Boolean {
        if (!OpticInteractionPolicy.isCopyableDisplayText(rawValue)) return false
        val clean = rawValue.trim()
        val payload = if (label.isNullOrBlank()) clean else "${label.trim()}: $clean"
        clipboardManager.setText(AnnotatedString(payload))
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onFeedback(if (label.isNullOrBlank()) "Copied $clean" else "Copied $label ($clean)")
        return true
    }

    fun copyFormattedSummary(summary: String?, label: String = "session summary"): Boolean {
        val clean = summary?.trim().orEmpty()
        if (clean.isEmpty()) return false
        clipboardManager.setText(AnnotatedString(clean))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onFeedback("Copied $label")
        return true
    }
}

@Composable
fun rememberLiquidCopyFeedback(): Pair<LiquidCopyController, String?> {
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackSeq by remember { mutableIntStateOf(0) }

    LaunchedEffect(feedbackSeq) {
        if (feedbackMessage != null) {
            delay(AppGlassTokens.CopyFeedbackDurationMs)
            feedbackMessage = null
        }
    }

    val controller = remember(clipboard, haptics) {
        LiquidCopyController(clipboard, haptics) { message ->
            feedbackMessage = message
            feedbackSeq++
        }
    }
    return controller to feedbackMessage
}
