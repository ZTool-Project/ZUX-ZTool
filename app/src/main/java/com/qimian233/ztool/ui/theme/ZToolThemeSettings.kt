package com.qimian233.ztool.ui.theme

import kotlin.math.roundToInt

enum class MaterialColorSpec {
    Spec2021,
    Spec2025
}

enum class MaterialPalette {
    TonalSpot,
    Neutral,
    Vibrant,
    Expressive,
    Rainbow,
    FruitSalad,
    MonoChrome,
    Fidelity,
    Content
}

data class ZToolThemeSettings(
    val frontendStyle: FrontendStyle = FrontendStyle.Material3Expressive,
    val themeMode: ThemeMode = ThemeMode.FollowSystem,
    val materialColorSpec: MaterialColorSpec = MaterialColorSpec.Spec2025,
    val materialPalette: MaterialPalette = MaterialPalette.TonalSpot,
    val dynamicColorEnabled: Boolean = false,
    val amoledBlackEnabled: Boolean = false,
    /** Use the alternative brand artwork for the launcher icon and the in-app logo. */
    val useAlternativeIcon: Boolean = false,
    val predictiveBackGestureEnabled: Boolean = true,
    val manualColorEnabled: Boolean = false,
    val manualSeedColor: Long = DEFAULT_MANUAL_SEED_COLOR,
    val enableFloatingBottomBar: Boolean = false,
    val enableFloatingBottomBarBlur: Boolean = false,
    /** In-app LocalDensity scale percentage (80..120, default 100); preserves system fontScale. */
    val uiScalePercent: Int = DEFAULT_UI_SCALE_PERCENT
) {
    companion object {
        const val DEFAULT_MANUAL_SEED_COLOR: Long = 0xFF1D5FA8
        const val DEFAULT_UI_SCALE_PERCENT: Int = 100
        const val MIN_UI_SCALE_PERCENT: Int = 80
        const val MAX_UI_SCALE_PERCENT: Int = 120
        const val UI_SCALE_STEP_PERCENT: Int = 5

        /** Clamps [percent] to the supported UI scale range. */
        fun clampUiScalePercent(percent: Int): Int =
            percent.coerceIn(MIN_UI_SCALE_PERCENT, MAX_UI_SCALE_PERCENT)

        /** Snaps a slider [raw] value to the nearest [UI_SCALE_STEP_PERCENT] stop. */
        fun snapUiScalePercent(raw: Float): Int {
            val steps = ((raw - MIN_UI_SCALE_PERCENT) / UI_SCALE_STEP_PERCENT).roundToInt()
            return clampUiScalePercent(MIN_UI_SCALE_PERCENT + steps * UI_SCALE_STEP_PERCENT)
        }
    }
}
