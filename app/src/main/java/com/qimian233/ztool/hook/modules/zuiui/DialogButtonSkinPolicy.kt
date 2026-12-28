package com.qimian233.ztool.hook.modules.zuiui

import kotlin.math.pow

// See docs/research/zui_dialog_button_style.md

/** Semantic button role determining whether primary or neutral pill styling applies. */
enum class DialogButtonRole {
    POSITIVE,
    NEGATIVE
}

/** User-configured options for ZUI dialog and button pill styling. */
data class DialogButtonSkinOptions(
    val hideDivider: Boolean = false,
    val filledButtons: Boolean = false,
    val radiusDp: Int = DialogButtonSkinPolicy.DEFAULT_RADIUS_DP,
    val followSystemColors: Boolean = true,
    val positiveColor: Int = DialogButtonSkinPolicy.DEFAULT_POSITIVE_COLOR,
    val negativeColor: Int = DialogButtonSkinPolicy.DEFAULT_NEGATIVE_COLOR
) {
    val isActive: Boolean
        get() = hideDivider || filledButtons

    val clampedRadiusDp: Int
        get() = radiusDp.coerceIn(
            DialogButtonSkinPolicy.RADIUS_MIN_DP,
            DialogButtonSkinPolicy.RADIUS_MAX_DP
        )
}

/** System colors resolved from the host context theme/resources. */
data class DialogButtonHostColors(
    val positiveSystemColor: Int,
    val negativeSystemColor: Int
)

/** Resolved ARGB colors for each state of a single pill button. */
data class ResolvedPillColors(
    val fill: Int,
    val pressedFill: Int,
    val focusedFill: Int,
    val disabledFill: Int,
    val text: Int,
    val disabledText: Int
)

/** Resolved positive and negative pill color sets for a button container. */
data class ResolvedButtonPalette(
    val positive: ResolvedPillColors,
    val negative: ResolvedPillColors
)

/** Layout and container mutation specification for a host button group. */
data class DialogButtonContainerSpec(
    val sidePaddingDp: Float = DialogButtonSkinPolicy.PANEL_SIDE_DP,
    val verticalPaddingDp: Float = DialogButtonSkinPolicy.PANEL_VERTICAL_DP,
    val gapDp: Float = DialogButtonSkinPolicy.BUTTON_GAP_DP,
    val textHorizontalPaddingDp: Float = DialogButtonSkinPolicy.BUTTON_PADDING_DP,
    val applyContainerPadding: Boolean = true,
    val applyPanelBackground: Boolean = true,
    val applyButtonGaps: Boolean = true,
    val overrideMinHeight: Boolean = true,
    val expandFixedHeight: Boolean = false,
    val hideNonButtonChildren: Boolean = true
)

/** Pure policy rules for pill button colors, layout specs, and PackageInstaller roles. */
object DialogButtonSkinPolicy {

    const val SYSTEM_POSITIVE_COLOR = "system_primary_color_zui"
    const val SYSTEM_NEGATIVE_COLOR = "system_button_normal_zui"
    const val BODY_COLOR = "dialog_background_zui"
    const val DIMEN_BUTTON_MIN_HEIGHT = "button_big_min_height_zui"
    const val DIMEN_DIALOG_RADIUS = "dialog_radius_zui"

    const val RADIUS_MIN_DP = 0
    const val RADIUS_MAX_DP = 32
    const val DEFAULT_RADIUS_DP = 22
    const val DEFAULT_POSITIVE_COLOR = 0xFF3482FF.toInt()
    const val DEFAULT_NEGATIVE_COLOR = 0xFF454545.toInt()

    const val PANEL_SIDE_DP = 24f
    const val PANEL_VERTICAL_DP = 12f
    const val BUTTON_GAP_DP = 12f
    const val BUTTON_PADDING_DP = 12f

    const val BUTTON_MIN_HEIGHT_DP = 48f
    const val RADIUS_FALLBACK_DP = 20f

    const val NEUTRAL_OVERLAY_DARK = 0x1FFFFFFF
    const val NEUTRAL_OVERLAY_LIGHT = 0x14000000

    const val ACCENT_FALLBACK = 0xFF1979FF.toInt()
    const val DARK_TEXT_COLOR = 0xFF1F1F1F.toInt()
    const val WHITE_TEXT_COLOR = 0xFFFFFFFF.toInt()
    private const val BLACK_COLOR = 0xFF000000.toInt()

    const val LIGHT_FILL_LUMINANCE = 0.45
    const val PRESSED_FEEDBACK = 0.12f
    const val FOCUSED_FEEDBACK = 0.06f
    const val DISABLED_FILL_ALPHA = 0.4f
    const val DISABLED_TEXT_ALPHA = 0.45f

    val DIALOG_BAR_SPEC = DialogButtonContainerSpec()

    val UNINSTALL_DIALOG_BAR_SPEC = DialogButtonContainerSpec(
        expandFixedHeight = true
    )

    val ACTIVITY_BOTTOM_BAR_SPEC = DialogButtonContainerSpec(
        applyPanelBackground = false,
        expandFixedHeight = true
    )

    val CHOICE_STACK_SPEC = DialogButtonContainerSpec(
        applyContainerPadding = false,
        applyPanelBackground = false,
        applyButtonGaps = false,
        overrideMinHeight = false,
        expandFixedHeight = false,
        hideNonButtonChildren = false
    )

    /** Returns the neutral overlay fallback color when the host token is absent. */
    fun resolveFallbackNeutralColor(isNight: Boolean): Int =
        if (isNight) NEUTRAL_OVERLAY_DARK else NEUTRAL_OVERLAY_LIGHT

    /** Resolves positive and negative pill palettes from [options] and [hostColors]. */
    fun resolvePalette(
        options: DialogButtonSkinOptions,
        hostColors: DialogButtonHostColors
    ): ResolvedButtonPalette {
        val rawPositive = if (options.followSystemColors) {
            hostColors.positiveSystemColor
        } else {
            options.positiveColor
        }
        val rawNegative = if (options.followSystemColors) {
            hostColors.negativeSystemColor
        } else {
            options.negativeColor
        }
        return ResolvedButtonPalette(
            positive = resolvePillColors(rawPositive),
            negative = resolvePillColors(rawNegative)
        )
    }

    /** Computes enabled, feedback, disabled, and readable text colors for [rawFill]. */
    fun resolvePillColors(rawFill: Int): ResolvedPillColors {
        val fill = opaque(rawFill)
        val baseText = if (relativeLuminance(fill) > LIGHT_FILL_LUMINANCE) {
            DARK_TEXT_COLOR
        } else {
            WHITE_TEXT_COLOR
        }
        return ResolvedPillColors(
            fill = fill,
            pressedFill = feedbackColor(fill, PRESSED_FEEDBACK),
            focusedFill = feedbackColor(fill, FOCUSED_FEEDBACK),
            disabledFill = withAlpha(fill, DISABLED_FILL_ALPHA),
            text = baseText,
            disabledText = withAlpha(baseText, DISABLED_TEXT_ALPHA)
        )
    }

    /** Moves feedback color away from [fill]'s own lightness so state changes remain visible. */
    fun feedbackColor(fill: Int, amount: Float): Int {
        val target = if (relativeLuminance(fill) > LIGHT_FILL_LUMINANCE) {
            BLACK_COLOR
        } else {
            WHITE_TEXT_COLOR
        }
        return blend(fill, target, amount)
    }

    /** Linearly blends ARGB channels from [from] toward [to] by [amount], keeping [from]'s alpha. */
    fun blend(from: Int, to: Int, amount: Float): Int {
        fun mix(a: Int, b: Int): Int = (a + (b - a) * amount).toInt().coerceIn(0, 255)
        return packArgb(
            alpha(from),
            mix(red(from), red(to)),
            mix(green(from), green(to)),
            mix(blue(from), blue(to))
        )
    }

    /** Computes WCAG relative luminance of [color] in 0.0..1.0. */
    fun relativeLuminance(color: Int): Double {
        fun channel(value: Int): Double {
            val ratio = value / 255.0
            return if (ratio <= 0.03928) ratio / 12.92 else ((ratio + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(red(color)) +
            0.7152 * channel(green(color)) +
            0.0722 * channel(blue(color))
    }

    /** Forces full opacity (0xFF alpha) on [color]. */
    fun opaque(color: Int): Int = color or 0xFF000000.toInt()

    /** Scales [color]'s existing alpha channel by [alpha]. */
    fun withAlpha(color: Int, alpha: Float): Int = packArgb(
        (alpha(color) * alpha).toInt().coerceIn(0, 255),
        red(color),
        green(color),
        blue(color)
    )

    /** Maps a Lenovo OEM PackageInstaller button resource entry name to its pill role. */
    fun resolvePackageInstallerButtonRole(
        entryName: String,
        hasVisibleSafeInstallSibling: Boolean = false
    ): DialogButtonRole? = when (entryName) {
        "safe_install",
        "btn_safe_install",
        "btn_sample_app",
        "launch_success_button",
        "uninsall_comfirm_btn",
        "open_safe_center" -> DialogButtonRole.POSITIVE
        "ok_button",
        "unsafe_clean_btn" -> if (hasVisibleSafeInstallSibling) {
            DialogButtonRole.NEGATIVE
        } else {
            DialogButtonRole.POSITIVE
        }
        "cancel_button",
        "done_success_button",
        "done_fail_button",
        "btn_install",
        "btn_cancel",
        "uninsall_cancel_btn",
        "got_it" -> DialogButtonRole.NEGATIVE
        else -> null
    }

    private fun alpha(color: Int): Int = (color ushr 24) and 0xFF
    private fun red(color: Int): Int = (color ushr 16) and 0xFF
    private fun green(color: Int): Int = (color ushr 8) and 0xFF
    private fun blue(color: Int): Int = color and 0xFF

    private fun packArgb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}
