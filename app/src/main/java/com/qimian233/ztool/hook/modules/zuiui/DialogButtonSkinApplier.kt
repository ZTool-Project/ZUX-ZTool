package com.qimian233.ztool.hook.modules.zuiui

import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.LinearLayout
import com.qimian233.ztool.data.keys.PreferenceKeys

/** Shared Android view/drawable applier for ZUI dialog and button pill restyling. */
@SuppressLint("DiscouragedApi")
internal object DialogButtonSkinApplier {

    /** Reads dialog button skin options from [prefs], falling back to key defaults. */
    fun readOptions(prefs: SharedPreferences): DialogButtonSkinOptions = DialogButtonSkinOptions(
        hideDivider = prefs.getBoolean(
            PreferenceKeys.ZUI_DIALOG_HIDE_DIVIDER.name,
            PreferenceKeys.ZUI_DIALOG_HIDE_DIVIDER.default
        ),
        filledButtons = prefs.getBoolean(
            PreferenceKeys.ZUI_DIALOG_SKIN.name,
            PreferenceKeys.ZUI_DIALOG_SKIN.default
        ),
        radiusDp = prefs.getInt(
            PreferenceKeys.ZUI_DIALOG_BUTTON_RADIUS.name,
            PreferenceKeys.ZUI_DIALOG_BUTTON_RADIUS.default
        ),
        followSystemColors = prefs.getBoolean(
            PreferenceKeys.ZUI_DIALOG_FOLLOW_SYSTEM_COLORS.name,
            PreferenceKeys.ZUI_DIALOG_FOLLOW_SYSTEM_COLORS.default
        ),
        positiveColor = prefs.getInt(
            PreferenceKeys.ZUI_DIALOG_POSITIVE_COLOR.name,
            PreferenceKeys.ZUI_DIALOG_POSITIVE_COLOR.default
        ),
        negativeColor = prefs.getInt(
            PreferenceKeys.ZUI_DIALOG_NEGATIVE_COLOR.name,
            PreferenceKeys.ZUI_DIALOG_NEGATIVE_COLOR.default
        )
    )

    /** Applies [options] to a standard ZUI dialog window anchored by `android.R.id.button1`. */
    fun skinStandardDialogWindow(window: Window, options: DialogButtonSkinOptions) {
        val primary = window.findViewById<View>(android.R.id.button1) as? Button ?: return
        val panel = primary.parent as? ViewGroup ?: return
        if (options.hideDivider) hidePrecedingSeparator(panel)
        if (options.filledButtons) {
            applyContainer(panel, options, DialogButtonSkinPolicy.DIALOG_BAR_SPEC) { button ->
                if (button.id == android.R.id.button1) {
                    DialogButtonRole.POSITIVE
                } else {
                    DialogButtonRole.NEGATIVE
                }
            }
        }
    }

    /** Hides a bare horizontal separator View immediately preceding [panel] in its parent. */
    fun hidePrecedingSeparator(panel: ViewGroup) {
        val parent = panel.parent as? ViewGroup ?: return
        val index = parent.indexOfChild(panel)
        if (index <= 0) return
        val separator = parent.getChildAt(index - 1)
        if (separator.javaClass === View::class.java) {
            separator.visibility = View.GONE
        }
    }

    /** Hides thin match-parent horizontal separator Views among siblings of [panel]. */
    fun hideHorizontalDividerInParent(panel: ViewGroup, statusBarId: Int = View.NO_ID) {
        val parent = panel.parent as? ViewGroup ?: return
        val maxDividerPx = (2f * panel.resources.displayMetrics.density).toInt().coerceAtLeast(4)
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child === panel || child.javaClass !== View::class.java || child.id == statusBarId) {
                continue
            }
            val lp = child.layoutParams ?: continue
            if (lp.width == ViewGroup.LayoutParams.MATCH_PARENT && lp.height in 1..maxDividerPx) {
                child.visibility = View.GONE
            }
        }
    }

    /** Styles buttons inside [panel] according to [options], [spec], and [roleResolver]. */
    fun applyContainer(
        panel: ViewGroup,
        options: DialogButtonSkinOptions,
        spec: DialogButtonContainerSpec,
        outerHeightContainer: ViewGroup? = null,
        roleResolver: (Button) -> DialogButtonRole?
    ) {
        val resources = panel.resources
        val theme = panel.context.theme
        val packageName = panel.context.packageName
        val density = resources.displayMetrics.density

        if (spec.expandFixedHeight) {
            expandHeightToWrapContent(panel)
            outerHeightContainer?.let(::expandHeightToWrapContent)
        }

        if (spec.applyContainerPadding) {
            val sidePx = (spec.sidePaddingDp * density).toInt()
            val verticalPx = (spec.verticalPaddingDp * density).toInt()
            panel.setPadding(sidePx, verticalPx, sidePx, verticalPx)
        }

        if (spec.applyPanelBackground) {
            panelBackground(resources, theme, packageName)?.let { panel.background = it }
        }

        val hostColors = DialogButtonHostColors(
            positiveSystemColor = themedColor(
                resources,
                theme,
                packageName,
                DialogButtonSkinPolicy.SYSTEM_POSITIVE_COLOR,
                accentColor(theme)
            ),
            negativeSystemColor = themedColor(
                resources,
                theme,
                packageName,
                DialogButtonSkinPolicy.SYSTEM_NEGATIVE_COLOR,
                DialogButtonSkinPolicy.resolveFallbackNeutralColor(isNight(resources))
            )
        )
        val palette = DialogButtonSkinPolicy.resolvePalette(options, hostColors)
        val radiusPx = options.clampedRadiusDp * density
        val textPaddingPx = (spec.textHorizontalPaddingDp * density).toInt()
        val minHeight = if (spec.overrideMinHeight) {
            dimension(
                resources,
                packageName,
                DialogButtonSkinPolicy.DIMEN_BUTTON_MIN_HEIGHT,
                DialogButtonSkinPolicy.BUTTON_MIN_HEIGHT_DP
            ).toInt()
        } else {
            0
        }

        val styledButtons = ArrayList<Button>()
        for (index in 0 until panel.childCount) {
            val child = panel.getChildAt(index)
            if (child !is Button) {
                if (spec.hideNonButtonChildren) {
                    child.visibility = View.GONE
                }
                continue
            }
            val role = roleResolver(child) ?: continue
            styledButtons += child
            val pillColors = when (role) {
                DialogButtonRole.POSITIVE -> palette.positive
                DialogButtonRole.NEGATIVE -> palette.negative
            }
            child.background = pillBackground(pillColors, radiusPx)
            child.setTextColor(pillTextColors(pillColors))
            child.setPadding(textPaddingPx, child.paddingTop, textPaddingPx, child.paddingBottom)
            if (spec.overrideMinHeight) {
                child.minimumHeight = minHeight
            }
            if (spec.expandFixedHeight) {
                expandHeightToWrapContent(child)
            }
        }

        if (spec.applyButtonGaps) {
            applyGaps(panel, styledButtons.filter { it.visibility != View.GONE }, spec.gapDp)
        }
    }

    private fun expandHeightToWrapContent(view: View) {
        val lp = view.layoutParams ?: return
        if (lp.height > 0) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            view.layoutParams = lp
        }
    }

    private fun panelBackground(
        resources: Resources,
        theme: Resources.Theme,
        packageName: String
    ): Drawable? {
        val id = resources.getIdentifier(DialogButtonSkinPolicy.BODY_COLOR, "color", packageName)
        if (id == 0) return null
        val body = runCatching { resources.getColor(id, theme) }.getOrNull() ?: return null
        val radius = dimension(
            resources,
            packageName,
            DialogButtonSkinPolicy.DIMEN_DIALOG_RADIUS,
            DialogButtonSkinPolicy.RADIUS_FALLBACK_DP
        )
        return GradientDrawable().apply {
            setColor(body)
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, radius, radius, radius, radius)
        }
    }

    private fun pillBackground(colors: ResolvedPillColors, radius: Float): Drawable =
        StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), pill(colors.disabledFill, radius))
            addState(
                intArrayOf(android.R.attr.state_enabled, android.R.attr.state_pressed),
                pill(colors.pressedFill, radius)
            )
            addState(
                intArrayOf(android.R.attr.state_enabled, android.R.attr.state_focused),
                pill(colors.focusedFill, radius)
            )
            addState(intArrayOf(), pill(colors.fill, radius))
        }

    private fun pill(fill: Int, radius: Float): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(fill)
        cornerRadius = radius
    }

    private fun pillTextColors(colors: ResolvedPillColors): ColorStateList = ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(colors.disabledText, colors.text)
    )

    private fun applyGaps(panel: ViewGroup, buttons: List<Button>, gapDp: Float) {
        if (buttons.isEmpty()) return
        val gap = (gapDp * panel.resources.displayMetrics.density).toInt()
        val vertical = panel is LinearLayout && panel.orientation == LinearLayout.VERTICAL
        for ((index, button) in buttons.withIndex()) {
            val params = button.layoutParams as? ViewGroup.MarginLayoutParams ?: continue
            val before = if (index == 0) 0 else gap / 2
            val after = if (index == buttons.lastIndex) 0 else gap / 2
            if (vertical) {
                params.topMargin = before
                params.bottomMargin = after
            } else {
                params.leftMargin = before
                params.rightMargin = after
            }
            button.layoutParams = params
        }
    }

    private fun themedColor(
        resources: Resources,
        theme: Resources.Theme,
        packageName: String,
        name: String,
        fallback: Int
    ): Int {
        val id = resources.getIdentifier(name, "color", packageName)
        if (id == 0) return fallback
        return runCatching { resources.getColor(id, theme) }.getOrDefault(fallback)
    }

    private fun accentColor(theme: Resources.Theme): Int {
        val value = TypedValue()
        return if (theme.resolveAttribute(android.R.attr.colorAccent, value, true)) {
            value.data
        } else {
            DialogButtonSkinPolicy.ACCENT_FALLBACK
        }
    }

    private fun dimension(
        resources: Resources,
        packageName: String,
        name: String,
        fallbackDp: Float
    ): Float {
        val fallback = fallbackDp * resources.displayMetrics.density
        val id = resources.getIdentifier(name, "dimen", packageName)
        if (id == 0) return fallback
        return runCatching { resources.getDimensionPixelSize(id).toFloat() }.getOrDefault(fallback)
    }

    private fun isNight(resources: Resources): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
}
