package com.qimian233.ztool.ui.components

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import kotlin.math.roundToInt

/** Key disposition while an input field is in active keyboard edit mode. */
internal enum class TextEditKeyDisposition {
    PassThrough,
    ExitEditMode,
    MoveDownFromEdit
}

/** Returns true when Compose input mode is driven by hardware keyboard or D-pad keys. */
@Composable
internal fun isKeyboardInputMode(): Boolean =
    LocalInputModeManager.current.inputMode == InputMode.Keyboard

/** Returns true when a focused element should display a focus highlight for [style]. */
internal fun shouldShowKeyboardFocusHighlight(
    hasFocus: Boolean,
    isKeyboardMode: Boolean,
    style: FrontendStyle
): Boolean = hasFocus && (isKeyboardMode || style == FrontendStyle.Bios)

/** Returns true when Material3 or Miuix should draw an inset focus ring in keyboard mode. */
internal fun shouldShowModernFocusRing(
    hasFocus: Boolean,
    isKeyboardMode: Boolean,
    style: FrontendStyle
): Boolean = hasFocus && isKeyboardMode && style != FrontendStyle.Bios

/** Returns true when [key] activates a focused row, button, or menu option. */
internal fun isKeyboardActivateKey(key: Key): Boolean =
    key == Key.Enter ||
        key == Key.NumPadEnter ||
        key == Key.DirectionCenter ||
        key == Key.Spacebar

/** Resolves whether a key press inside an active text editor should exit or move focus down. */
internal fun resolveTextEditKeyDisposition(
    key: Key,
    singleLine: Boolean,
    isCtrlPressed: Boolean,
    moveDownExitsEdit: Boolean = false
): TextEditKeyDisposition = when {
    key == Key.Escape -> TextEditKeyDisposition.ExitEditMode
    key == Key.Enter || key == Key.NumPadEnter -> {
        if (singleLine || isCtrlPressed) {
            TextEditKeyDisposition.ExitEditMode
        } else {
            TextEditKeyDisposition.PassThrough
        }
    }
    key == Key.DirectionDown && moveDownExitsEdit && singleLine -> {
        TextEditKeyDisposition.MoveDownFromEdit
    }
    else -> TextEditKeyDisposition.PassThrough
}

/** Maps horizontal arrow and minus/plus keys to `-1`, `+1`, or `0` for slider stepping. */
internal fun resolveSliderKeyStepDirection(key: Key): Int = when (key) {
    Key.DirectionLeft, Key.Minus, Key.NumPadSubtract -> -1
    Key.DirectionRight, Key.Plus, Key.Equals, Key.NumPadAdd -> 1
    else -> 0
}

/** Computes the next snapped slider value for a `-1` or `+1` keyboard step. */
internal fun computeSteppedSliderValue(
    current: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    direction: Int
): Float {
    val clampedCurrent = current.coerceIn(valueRange.start, valueRange.endInclusive)
    if (direction == 0) return clampedCurrent
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0f)
    if (span == 0f) return valueRange.start
    val delta = if (steps > 0) span / (steps + 1).toFloat() else span / 20f
    val raw = (clampedCurrent + direction * delta).coerceIn(valueRange.start, valueRange.endInclusive)
    if (steps <= 0) return raw
    val stepSize = span / (steps + 1).toFloat()
    val index = ((raw - valueRange.start) / stepSize).roundToInt().coerceIn(0, steps + 1)
    return (valueRange.start + index * stepSize).coerceIn(valueRange.start, valueRange.endInclusive)
}

/** Wraps menu highlight index across `[0, itemCount)` for `↑` (`-1`) and `↓` (`+1`) keys. */
internal fun cycleMenuHighlightIndex(
    currentIndex: Int,
    itemCount: Int,
    delta: Int
): Int {
    if (itemCount <= 0) return 0
    if (currentIndex !in 0 until itemCount) {
        return if (delta < 0) itemCount - 1 else 0
    }
    return (currentIndex + delta).mod(itemCount)
}

/** Excludes nested child controls from keyboard focus traversal while keeping touch intact. */
internal fun Modifier.ztoolDisableChildFocus(disabled: Boolean = true): Modifier =
    if (disabled) this.focusProperties { canFocus = false } else this

/** Draws a zero-layout-shift inset focus border when [visible] is true. */
@Composable
internal fun Modifier.ztoolExplicitFocusRing(
    visible: Boolean,
    shape: Shape = RectangleShape,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 2.dp
): Modifier {
    val resolvedColor = if (color != Color.Unspecified) {
        color
    } else {
        LocalZToolColorScheme.current.primary
    }
    return this.drawWithContent {
        drawContent()
        if (visible) {
            val strokePx = strokeWidth.toPx()
            val half = strokePx / 2f
            if (size.width > strokePx && size.height > strokePx) {
                inset(half) {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        color = resolvedColor,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
    }
}

/** Tracks descendant/self focus, draws a modern keyboard focus ring, and handles fallback activation. */
@Composable
internal fun Modifier.ztoolFocusIndicator(
    shape: Shape = RectangleShape,
    enabled: Boolean = true,
    onFocused: (() -> Unit)? = null,
    onFocusStateChanged: ((Boolean) -> Unit)? = null,
    onActivate: (() -> Unit)? = null
): Modifier {
    var hasFocus by remember { mutableStateOf(false) }
    val style = LocalZToolThemeSpec.current.style
    val isKeyboardMode = isKeyboardInputMode()
    val showRing = enabled && shouldShowModernFocusRing(hasFocus, isKeyboardMode, style)

    return this
        .onFocusChanged { state ->
            val nowFocused = state.hasFocus
            if (nowFocused != hasFocus) {
                hasFocus = nowFocused
                onFocusStateChanged?.invoke(nowFocused)
                if (nowFocused) onFocused?.invoke()
            }
        }
        .let { base ->
            if (onActivate != null && enabled) {
                base.onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        !event.isCtrlPressed &&
                        !event.isAltPressed &&
                        !event.isMetaPressed &&
                        isKeyboardActivateKey(event.key)
                    ) {
                        onActivate()
                        true
                    } else {
                        false
                    }
                }
            } else {
                base
            }
        }
        .ztoolExplicitFocusRing(visible = showRing, shape = shape)
}

/** Consolidates slider keyboard focus on the outer row and steps value with `←`/`→`/`-`/`+`. */
@Composable
internal fun Modifier.ztoolKeyboardSliderRow(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(16.dp),
    interactionSource: MutableInteractionSource? = null,
    onFocused: (() -> Unit)? = null,
    onFocusStateChanged: ((Boolean) -> Unit)? = null
): Modifier {
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }

    return this
        .ztoolFocusIndicator(
            shape = shape,
            enabled = enabled,
            onFocused = onFocused,
            onFocusStateChanged = onFocusStateChanged
        )
        .onPreviewKeyEvent { event ->
            if (!enabled || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
                return@onPreviewKeyEvent false
            }
            val dir = resolveSliderKeyStepDirection(event.key)
            if (dir == 0) return@onPreviewKeyEvent false
            val next = computeSteppedSliderValue(currentValue, valueRange, steps, dir)
            if (next != currentValue) {
                currentOnValueChange(next)
                currentOnFinished?.invoke()
            }
            true
        }
        .focusable(enabled = enabled, interactionSource = resolvedInteractionSource)
}

/** Routes unhandled root `Key.Escape` presses to the host [LocalOnBackPressedDispatcherOwner]. */
@Composable
internal fun Modifier.ztoolEscapeToBack(enabled: Boolean = true): Modifier {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    if (!enabled || backDispatcher == null) return this
    return this.onKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
            backDispatcher.onBackPressed()
            true
        } else {
            false
        }
    }
}

/** Exposes current browse vs. active-editing state inside [ZToolTwoStageTextEditBox]. */
internal class ZToolTwoStageTextEditScope(
    val isEditing: Boolean,
    val isBrowseFocused: Boolean
)

/**
 * Wraps a text input so touch taps edit immediately while keyboard navigation skips past in
 * browse mode until `Enter` enters edit mode and `Esc` (or single-line `Enter`) exits it.
 */
@Composable
internal fun ZToolTwoStageTextEditBox(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    twoStageEnabled: Boolean = true,
    moveDownExitsEdit: Boolean = false,
    showBrowseRing: Boolean = true,
    browseRingShape: Shape = RoundedCornerShape(12.dp),
    onBrowseFocused: (() -> Unit)? = null,
    onEnterEditMode: (() -> Unit)? = null,
    onExitEditMode: (() -> Unit)? = null,
    onStateChanged: ((isEditing: Boolean, isBrowseFocused: Boolean) -> Unit)? = null,
    content: @Composable ZToolTwoStageTextEditScope.() -> Unit
) {
    if (!twoStageEnabled) {
        Box(modifier = modifier) {
            ZToolTwoStageTextEditScope(isEditing = true, isBrowseFocused = false).content()
        }
        return
    }

    val isKeyboardMode = isKeyboardInputMode()
    val style = LocalZToolThemeSpec.current.style
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val browseFocusRequester = remember { FocusRequester() }
    val fieldFocusRequester = remember { FocusRequester() }

    var isEditing by remember { mutableStateOf(false) }
    var isBrowseFocused by remember { mutableStateOf(false) }
    var wasFieldFocused by remember { mutableStateOf(false) }
    var pendingFocusField by remember { mutableStateOf(false) }
    var pendingReturnToBrowse by remember { mutableStateOf(false) }

    val canBrowseWrapperFocus = enabled && isKeyboardMode && !isEditing
    val canInnerFieldFocus = enabled && (!isKeyboardMode || isEditing)

    LaunchedEffect(isEditing, isBrowseFocused) {
        onStateChanged?.invoke(isEditing, isBrowseFocused)
    }

    LaunchedEffect(isEditing, pendingFocusField) {
        if (isEditing && pendingFocusField) {
            pendingFocusField = false
            try { fieldFocusRequester.requestFocus() } catch (_: Throwable) {}
            if (!readOnly) keyboardController?.show()
        }
    }

    LaunchedEffect(isEditing, pendingReturnToBrowse) {
        if (!isEditing && pendingReturnToBrowse) {
            pendingReturnToBrowse = false
            try { browseFocusRequester.requestFocus() } catch (_: Throwable) {}
        }
    }

    Box(
        modifier = modifier
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!isEditing) {
                        isEditing = true
                    }
                }
            }
            .focusRequester(browseFocusRequester)
            .focusProperties { canFocus = canBrowseWrapperFocus }
            .onFocusChanged { state ->
                val selfFocused = state.isFocused
                if (selfFocused && !isBrowseFocused) {
                    onBrowseFocused?.invoke()
                }
                isBrowseFocused = selfFocused
            }
            .focusable(enabled = enabled)
            .onPreviewKeyEvent { event ->
                if (!enabled || isEditing || !isBrowseFocused) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown &&
                    !event.isCtrlPressed &&
                    !event.isAltPressed &&
                    !event.isMetaPressed &&
                    isKeyboardActivateKey(event.key)
                ) {
                    onEnterEditMode?.invoke()
                    isEditing = true
                    pendingFocusField = true
                    true
                } else {
                    false
                }
            }
            .ztoolExplicitFocusRing(
                visible = showBrowseRing &&
                    shouldShowModernFocusRing(isBrowseFocused, isKeyboardMode, style),
                shape = browseRingShape
            )
    ) {
        Box(
            modifier = Modifier
                .focusRequester(fieldFocusRequester)
                .focusProperties { canFocus = canInnerFieldFocus }
                .onFocusChanged { state ->
                    val hasFieldFocus = state.hasFocus
                    if (wasFieldFocused && !hasFieldFocus) {
                        wasFieldFocused = false
                        if (isEditing) {
                            isEditing = false
                            onExitEditMode?.invoke()
                        }
                    } else if (hasFieldFocus) {
                        wasFieldFocused = true
                        if (!isEditing) isEditing = true
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (!isEditing || event.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    when (
                        resolveTextEditKeyDisposition(
                            key = event.key,
                            singleLine = singleLine,
                            isCtrlPressed = event.isCtrlPressed,
                            moveDownExitsEdit = moveDownExitsEdit
                        )
                    ) {
                        TextEditKeyDisposition.ExitEditMode -> {
                            keyboardController?.hide()
                            wasFieldFocused = false
                            isEditing = false
                            pendingReturnToBrowse = true
                            onExitEditMode?.invoke()
                            true
                        }
                        TextEditKeyDisposition.MoveDownFromEdit -> {
                            keyboardController?.hide()
                            val moved = focusManager.moveFocus(FocusDirection.Down)
                            if (!moved) {
                                wasFieldFocused = false
                                isEditing = false
                                pendingReturnToBrowse = true
                                onExitEditMode?.invoke()
                            }
                            true
                        }
                        TextEditKeyDisposition.PassThrough -> false
                    }
                }
        ) {
            ZToolTwoStageTextEditScope(
                isEditing = isEditing,
                isBrowseFocused = isBrowseFocused
            ).content()
        }
    }
}
