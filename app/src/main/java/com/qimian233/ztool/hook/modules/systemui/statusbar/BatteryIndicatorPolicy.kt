package com.qimian233.ztool.hook.modules.systemui.statusbar

// See docs/research/systemui_battery_indicator.md

/** Container geometry category governing frame/fill alpha and health-frame eligibility. */
enum class BatteryContainerKind {
    FRAMED,
    FILLED_CONTAINER,
    HOLLOW_RING
}

/** Visual elements toggled during a low-battery blink cycle. */
enum class BatteryBlinkTarget {
    FRAME,
    FILL
}

/** Style-declared low-battery blink behavior. */
data class BatteryBlinkSpec(
    val defaultThresholdPercent: Int = DEFAULT_THRESHOLD_PERCENT,
    val targets: Set<BatteryBlinkTarget> = setOf(BatteryBlinkTarget.FRAME, BatteryBlinkTarget.FILL),
    val periodMs: Long = DEFAULT_PERIOD_MS,
    val allowUserThresholdOverride: Boolean = true
) {
    init {
        require(defaultThresholdPercent in 0..100) {
            "defaultThresholdPercent must be in 0..100"
        }
        require(targets.isNotEmpty()) { "targets must not be empty" }
        require(periodMs > 0L) { "periodMs must be positive" }
    }

    /** Duration of one visible or hidden half-cycle in milliseconds. */
    val toggleIntervalMs: Long
        get() = (periodMs / 2L).coerceAtLeast(1L)

    companion object {
        const val DEFAULT_THRESHOLD_PERCENT = 15
        const val DEFAULT_PERIOD_MS = 1000L
    }
}

/** Level representation mode declared by a battery indicator style. */
sealed class BatteryLevelMode {
    /** Continuous proportional fill from 0% to 100%. */
    data object Continuous : BatteryLevelMode()

    /**
     * Discrete segments lit when level reaches each strictly ascending lower bound.
     * Total segment count is inferred from [segmentMinLevels.size].
     */
    data class Segmented(
        val segmentMinLevels: List<Int>,
        val supportsClassicColor: Boolean = false,
        val supportsChargingAnimation: Boolean = true,
        val chargingTickIntervalMs: Long = DEFAULT_CHARGING_TICK_INTERVAL_MS
    ) : BatteryLevelMode() {
        init {
            require(segmentMinLevels.isNotEmpty()) { "segmentMinLevels must not be empty" }
            require(segmentMinLevels.all { it in 0..100 }) { "segmentMinLevels must be in 0..100" }
            require(segmentMinLevels.zipWithNext().all { (prev, next) -> prev < next }) {
                "segmentMinLevels must be strictly ascending"
            }
            require(chargingTickIntervalMs > 0L) { "chargingTickIntervalMs must be positive" }
        }

        val segmentCount: Int
            get() = segmentMinLevels.size

        companion object {
            const val DEFAULT_CHARGING_TICK_INTERVAL_MS = 500L
        }
    }
}

/** Inner percentage TextView sizing and alignment contract for a battery style. */
data class InnerPercentLayoutSpec(
    val symmetricPadding: Boolean,
    val includeFontPadding: Boolean,
    val baseSizeScale: Float,
    val maxWidthDp: Float?,
    val centerOffsetYDp: Float
) {
    companion object {
        val STOCK = InnerPercentLayoutSpec(
            symmetricPadding = false,
            includeFontPadding = true,
            baseSizeScale = 1f,
            maxWidthDp = null,
            centerOffsetYDp = 0f
        )

        // Vertical body spans x=5.5..28.5 (9.2dp wide) and y=19.5..52 (center y=35.75 vs viewport 33.5 -> +0.9dp).
        val VERTICAL = InnerPercentLayoutSpec(
            symmetricPadding = true,
            includeFontPadding = false,
            baseSizeScale = 0.68f,
            maxWidthDp = 7.2f,
            centerOffsetYDp = 0.9f
        )

        // Ring diameter is 36u and hollow inner diameter is 24.92u (9.97dp); cap width inside inscribed box.
        val RING = InnerPercentLayoutSpec(
            symmetricPadding = true,
            includeFontPadding = false,
            baseSizeScale = 0.68f,
            maxWidthDp = 7.2f,
            centerOffsetYDp = 0f
        )

        val PIE = InnerPercentLayoutSpec(
            symmetricPadding = true,
            includeFontPadding = false,
            baseSizeScale = 0.84f,
            maxWidthDp = 10.4f,
            centerOffsetYDp = 0f
        )
    }
}

/** Declarative non-user-configurable specification for a [BatteryIndicatorStyle]. */
data class BatteryStyleSpec(
    val containerKind: BatteryContainerKind,
    val supportsInnerPercent: Boolean = true,
    val innerPercentLayout: InnerPercentLayoutSpec = InnerPercentLayoutSpec.STOCK,
    val tintFrameOnLowBattery: Boolean = false,
    val levelMode: BatteryLevelMode = BatteryLevelMode.Continuous,
    val blinkSpec: BatteryBlinkSpec? = null
) {
    val isFilledContainer: Boolean
        get() = containerKind == BatteryContainerKind.FILLED_CONTAINER

    val isHollowRing: Boolean
        get() = containerKind == BatteryContainerKind.HOLLOW_RING

    val supportsHealthFrame: Boolean
        get() = containerKind == BatteryContainerKind.FRAMED

    val isSegmented: Boolean
        get() = levelMode is BatteryLevelMode.Segmented

    val segmentedMode: BatteryLevelMode.Segmented?
        get() = levelMode as? BatteryLevelMode.Segmented

    val supportsBlink: Boolean
        get() = blinkSpec != null

    val supportsClassicSegmentedColor: Boolean
        get() = segmentedMode?.supportsClassicColor == true

    val supportsSegmentedChargingAnimation: Boolean
        get() = segmentedMode?.supportsChargingAnimation == true
}

/** Visual style of the status bar battery indicator. */
enum class BatteryIndicatorStyle(
    val prefValue: String,
    val spec: BatteryStyleSpec
) {
    DEFAULT_FRAMED(
        prefValue = "default_framed",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FRAMED
        )
    ),
    FRAMELESS(
        prefValue = "frameless",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FILLED_CONTAINER
        )
    ),
    IOS_STYLE(
        prefValue = "ios_style",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FILLED_CONTAINER
        )
    ),
    VERTICAL(
        prefValue = "vertical",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FILLED_CONTAINER,
            innerPercentLayout = InnerPercentLayoutSpec.VERTICAL
        )
    ),
    RING(
        prefValue = "ring",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.HOLLOW_RING,
            innerPercentLayout = InnerPercentLayoutSpec.RING
        )
    ),
    PIE(
        prefValue = "pie",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FILLED_CONTAINER,
            innerPercentLayout = InnerPercentLayoutSpec.PIE
        )
    ),
    SEGMENTED(
        prefValue = "segmented",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FRAMED,
            supportsInnerPercent = false,
            levelMode = BatteryLevelMode.Segmented(
                segmentMinLevels = listOf(1, 26, 51, 76),
                supportsClassicColor = true,
                supportsChargingAnimation = true
            )
        )
    ),
    CAMERA_SEGMENTED(
        prefValue = "camera_segmented",
        spec = BatteryStyleSpec(
            containerKind = BatteryContainerKind.FRAMED,
            supportsInnerPercent = false,
            tintFrameOnLowBattery = true,
            levelMode = BatteryLevelMode.Segmented(
                segmentMinLevels = listOf(1, 26, 51, 76),
                supportsClassicColor = true,
                supportsChargingAnimation = true
            ),
            blinkSpec = BatteryBlinkSpec(
                defaultThresholdPercent = BatteryBlinkSpec.DEFAULT_THRESHOLD_PERCENT,
                targets = setOf(BatteryBlinkTarget.FRAME, BatteryBlinkTarget.FILL),
                periodMs = BatteryBlinkSpec.DEFAULT_PERIOD_MS,
                allowUserThresholdOverride = true
            )
        )
    );

    val isFilledContainer: Boolean
        get() = spec.isFilledContainer

    val supportsInnerPercent: Boolean
        get() = spec.supportsInnerPercent

    companion object {
        /** Parses a persisted [prefValue], falling back to [DEFAULT_FRAMED]. */
        fun fromPref(value: String?): BatteryIndicatorStyle =
            value?.let { stored -> entries.firstOrNull { it.prefValue == stored } } ?: DEFAULT_FRAMED
    }
}

/** Charging animation style for segmented battery indicators. */
enum class SegmentedChargingStyle(val prefValue: String) {
    FILL_FROM_EMPTY("fill_from_empty"),
    BLINK_CURRENT("blink_current");

    companion object {
        /** Parses a persisted [prefValue], falling back to [FILL_FROM_EMPTY]. */
        fun fromPref(value: String?): SegmentedChargingStyle =
            value?.let { stored -> entries.firstOrNull { it.prefValue == stored } }
                ?: FILL_FROM_EMPTY
    }
}

/** Kind of periodic animation currently active on a battery indicator. */
enum class BatteryAnimationKind {
    SEGMENTED_CHARGING,
    LOW_BATTERY_BLINK
}

/** Scheduling contract for an active battery indicator animation. */
data class BatteryAnimationSpec(
    val kind: BatteryAnimationKind,
    val tickIntervalMs: Long,
    val stepModulus: Int
)

/** Per-layer visibility resolved for a given blink animation step. */
data class BatteryBlinkVisibility(
    val showFrame: Boolean = true,
    val showFill: Boolean = true
)

/** User-configured options for the status bar battery indicator hook. */
data class BatteryIndicatorOptions(
    val enabled: Boolean = false,
    val externalPercent: Boolean = false,
    val chargingColor: Boolean = false,
    val performanceModeColor: Boolean = false,
    val percentBold: Boolean = false,
    val style: BatteryIndicatorStyle = BatteryIndicatorStyle.DEFAULT_FRAMED,
    val segmentedClassicColor: Boolean = true,
    val segmentedChargingStyle: SegmentedChargingStyle = SegmentedChargingStyle.FILL_FROM_EMPTY,
    val lowBatteryBlinkEnabled: Boolean = true,
    val lowBatteryBlinkThreshold: Int? = null,
    val normalChargingColorValue: Int = BatteryIndicatorPolicy.COLOR_NORMAL_CHARGING_FILL,
    val fastChargingColorValue: Int = BatteryIndicatorPolicy.COLOR_FAST_CHARGING_FILL,
    val performanceModeColorValue: Int = BatteryIndicatorPolicy.COLOR_HIGH_PERFORMANCE_FILL,
    val customLowBatteryColor: Boolean = false,
    val lowBatteryColorValue: Int = BatteryIndicatorPolicy.COLOR_LOW_BATTERY_FILL,
    val customPowerSaveColor: Boolean = false,
    val powerSaveColorValue: Int = BatteryIndicatorPolicy.COLOR_POWER_SAVE_FILL,
    val customHealthFrameColor: Boolean = false,
    val healthFrameColorValue: Int = BatteryIndicatorPolicy.COLOR_HEALTH_FRAME
)

/** Snapshot of host battery state used to render the battery indicator. */
data class BatteryIndicatorState(
    val level: Int = 100,
    val isCharging: Boolean = false,
    val chargeRate: Int = 0,
    val isPowerSave: Boolean = false,
    val isHighPerformance: Boolean = false,
    val isBlackTheme: Boolean = false,
    val isHealthFrameActive: Boolean = false,
    val systemShowPercent: Boolean = false
) {
    val clampedLevel: Int
        get() = level.coerceIn(0, 100)

    val isFastCharging: Boolean
        get() = chargeRate >= BatteryIndicatorPolicy.FAST_CHARGE_RATE_THRESHOLD
}

/** Resolved ARGB base colors (opaque) and 0..255 alphas for battery frame and level fill. */
data class BatteryResolvedColors(
    val frameColor: Int,
    val frameAlpha: Int,
    val fillColor: Int,
    val fillAlpha: Int
)

/** Pure policy rules for status bar battery indicator colors, animation, and fallback conditions. */
object BatteryIndicatorPolicy {
    // ZuiBatteryManager chargerRate >= 3 indicates fast/turbo charging across SystemUI.
    const val FAST_CHARGE_RATE_THRESHOLD = 3
    const val LOW_BATTERY_MAX_LEVEL = 15
    const val LOW_BATTERY_BLINK_MIN_THRESHOLD = 5
    const val LOW_BATTERY_BLINK_MAX_THRESHOLD = 50

    // Game Assistant Item$Mode values in Settings.Global["game_helper_game_mode"].
    const val GAME_MODE_RAMPAGE = 2
    const val GAME_MODE_PERFORMANCE = 8
    const val GAME_MODE_SUPER_GOD = 16

    const val COLOR_WHITE = 0xFFFFFFFF.toInt()
    const val COLOR_BLACK = 0xFF000000.toInt()
    const val COLOR_HEALTH_FRAME = 0xFF18AD74.toInt()
    const val COLOR_POWER_SAVE_FILL = 0xFFCC8E47.toInt()
    const val COLOR_LOW_BATTERY_FILL = 0xFFFF0000.toInt()
    const val COLOR_NORMAL_CHARGING_FILL = 0xFF34C759.toInt()
    const val COLOR_FAST_CHARGING_FILL = 0xFFBF5AF2.toInt()
    const val COLOR_HIGH_PERFORMANCE_FILL = 0xFF0A84FF.toInt()
    const val COLOR_SEGMENTED_CLASSIC_FILL = COLOR_NORMAL_CHARGING_FILL

    const val BLINK_STEP_MODULUS = 2

    const val ALPHA_OPAQUE = 255
    const val ALPHA_FRAME_LIGHT_BAR = 179 // 0.7f on light status bar (mIsBlackTheme = true)
    const val ALPHA_FRAME_DARK_BAR = 204 // 0.8f on dark status bar (mIsBlackTheme = false)
    const val ALPHA_FRAMELESS_CONTAINER_LIGHT_BAR = 64 // 0.25f dim container on light bar
    const val ALPHA_FRAMELESS_CONTAINER_DARK_BAR = 77 // 0.30f dim container on dark bar
    const val ALPHA_FRAMELESS_CONTAINER_INNER_PERCENT = 38 // 0.15f container behind inner text
    const val ALPHA_FRAMELESS_CONTAINER_LIGHT_INNER_PERCENT = 115 // 0.45f container on light bar for white text
    const val ALPHA_FILL_INNER_PERCENT = 51 // 0.2f when percentage text overlays the icon
    const val ALPHA_FRAMELESS_FILL_INNER_PERCENT = 64 // 0.25f fill over dim container behind text
    const val ALPHA_FRAMELESS_FILL_LIGHT_INNER_PERCENT = 217 // 0.85f dark fill on light bar for white text
    const val ALPHA_FILL_PURE_LIGHT_BAR = 204 // 0.8f pure fill on light status bar
    const val ALPHA_FILL_PURE_DARK_BAR = 230 // 0.9f pure fill on dark status bar
    const val ALPHA_FILL_CHARGING_INNER_PERCENT = 166 // 0.65f charging fill behind inner text
    private const val RGB_MASK = 0x00FFFFFF
    private const val OPAQUE_ALPHA_MASK = 0xFF000000.toInt()

    val STOCK_INNER_PERCENT_LAYOUT = InnerPercentLayoutSpec.STOCK

    /** Resolves frame and level-fill colors and alphas for [state] and [options]. */
    fun resolveColors(
        state: BatteryIndicatorState,
        options: BatteryIndicatorOptions
    ): BatteryResolvedColors = resolveColors(state, options, options.style.spec)

    /** Resolves frame and level-fill colors/alphas including low-battery blink at [animationStep]. */
    fun resolveColors(
        state: BatteryIndicatorState,
        options: BatteryIndicatorOptions,
        animationStep: Int
    ): BatteryResolvedColors = applyBlinkVisibility(
        colors = resolveColors(state, options),
        visibility = resolveBlinkVisibility(state, options, animationStep)
    )

    /** Resolves frame and level-fill colors and alphas for [state], [options], and [spec]. */
    fun resolveColors(
        state: BatteryIndicatorState,
        options: BatteryIndicatorOptions,
        spec: BatteryStyleSpec
    ): BatteryResolvedColors {
        val baseMonochrome = if (state.isBlackTheme) COLOR_BLACK else COLOR_WHITE
        val hasInnerPercent =
            state.systemShowPercent && !options.externalPercent && spec.supportsInnerPercent
        val isFilledContainer = spec.isFilledContainer
        val isHollowRing = spec.isHollowRing
        val lowBatteryThreshold = resolveLowBatteryThreshold(spec, options)
        val isLowBattery = !state.isCharging && lowBatteryThreshold > 0 &&
            state.clampedLevel in 1..lowBatteryThreshold

        val frameColor: Int
        val frameAlpha: Int
        if (isFilledContainer) {
            frameColor = baseMonochrome
            frameAlpha = when {
                hasInnerPercent && state.isBlackTheme -> ALPHA_FRAMELESS_CONTAINER_LIGHT_INNER_PERCENT
                hasInnerPercent -> ALPHA_FRAMELESS_CONTAINER_INNER_PERCENT
                state.isBlackTheme -> ALPHA_FRAMELESS_CONTAINER_LIGHT_BAR
                else -> ALPHA_FRAMELESS_CONTAINER_DARK_BAR
            }
        } else if (isHollowRing) {
            frameColor = baseMonochrome
            frameAlpha = if (state.isBlackTheme) {
                ALPHA_FRAMELESS_CONTAINER_LIGHT_BAR
            } else {
                ALPHA_FRAMELESS_CONTAINER_DARK_BAR
            }
        } else if (spec.supportsHealthFrame && state.isHealthFrameActive) {
            val healthArgb = if (options.customHealthFrameColor) {
                options.healthFrameColorValue
            } else {
                COLOR_HEALTH_FRAME
            }
            frameColor = opaqueColor(healthArgb)
            frameAlpha = scaleAlpha(ALPHA_OPAQUE, healthArgb)
        } else if (spec.tintFrameOnLowBattery && isLowBattery) {
            val lowBatteryArgb = if (options.customLowBatteryColor) {
                options.lowBatteryColorValue
            } else {
                COLOR_LOW_BATTERY_FILL
            }
            frameColor = opaqueColor(lowBatteryArgb)
            frameAlpha = scaleAlpha(ALPHA_OPAQUE, lowBatteryArgb)
        } else {
            frameColor = baseMonochrome
            frameAlpha = if (state.isBlackTheme) ALPHA_FRAME_LIGHT_BAR else ALPHA_FRAME_DARK_BAR
        }

        val fillColor: Int
        val fillAlpha: Int
        when {
            options.performanceModeColor && state.isHighPerformance -> {
                val baseAlpha = resolveAccentFillAlpha(
                    hasInnerPercent = hasInnerPercent,
                    isHollowRing = isHollowRing,
                    isFilledContainer = isFilledContainer,
                    isBlackTheme = state.isBlackTheme
                )
                fillColor = opaqueColor(options.performanceModeColorValue)
                fillAlpha = scaleAlpha(baseAlpha, options.performanceModeColorValue)
            }
            options.chargingColor && state.isCharging -> {
                val chargingArgb = if (state.isFastCharging) {
                    options.fastChargingColorValue
                } else {
                    options.normalChargingColorValue
                }
                val baseAlpha = resolveAccentFillAlpha(
                    hasInnerPercent = hasInnerPercent,
                    isHollowRing = isHollowRing,
                    isFilledContainer = isFilledContainer,
                    isBlackTheme = state.isBlackTheme
                )
                fillColor = opaqueColor(chargingArgb)
                fillAlpha = scaleAlpha(baseAlpha, chargingArgb)
            }
            state.isPowerSave -> {
                val powerSaveArgb = if (options.customPowerSaveColor) {
                    options.powerSaveColorValue
                } else {
                    COLOR_POWER_SAVE_FILL
                }
                fillColor = opaqueColor(powerSaveArgb)
                fillAlpha = scaleAlpha(ALPHA_OPAQUE, powerSaveArgb)
            }
            isLowBattery -> {
                val lowBatteryArgb = if (options.customLowBatteryColor) {
                    options.lowBatteryColorValue
                } else {
                    COLOR_LOW_BATTERY_FILL
                }
                fillColor = opaqueColor(lowBatteryArgb)
                fillAlpha = scaleAlpha(ALPHA_OPAQUE, lowBatteryArgb)
            }
            else -> if (spec.supportsClassicSegmentedColor && options.segmentedClassicColor) {
                fillColor = COLOR_SEGMENTED_CLASSIC_FILL
                fillAlpha = ALPHA_OPAQUE
            } else {
                fillColor = baseMonochrome
                fillAlpha = when {
                    isHollowRing && state.isBlackTheme -> ALPHA_FILL_PURE_LIGHT_BAR
                    isHollowRing -> ALPHA_FILL_PURE_DARK_BAR
                    hasInnerPercent && isFilledContainer && state.isBlackTheme ->
                        ALPHA_FRAMELESS_FILL_LIGHT_INNER_PERCENT
                    hasInnerPercent && isFilledContainer -> ALPHA_FRAMELESS_FILL_INNER_PERCENT
                    hasInnerPercent -> ALPHA_FILL_INNER_PERCENT
                    state.isBlackTheme -> ALPHA_FILL_PURE_LIGHT_BAR
                    else -> ALPHA_FILL_PURE_DARK_BAR
                }
            }
        }

        return BatteryResolvedColors(
            frameColor = frameColor,
            frameAlpha = frameAlpha,
            fillColor = fillColor,
            fillAlpha = fillAlpha
        )
    }

    private fun resolveAccentFillAlpha(
        hasInnerPercent: Boolean,
        isHollowRing: Boolean,
        isFilledContainer: Boolean,
        isBlackTheme: Boolean
    ): Int = if (hasInnerPercent && !isHollowRing && !(isFilledContainer && isBlackTheme)) {
        ALPHA_FILL_CHARGING_INNER_PERCENT
    } else {
        ALPHA_OPAQUE
    }

    private fun opaqueColor(argb: Int): Int = (argb and RGB_MASK) or OPAQUE_ALPHA_MASK

    private fun scaleAlpha(baseAlpha: Int, argb: Int): Int {
        val colorAlpha = (argb ushr 24) and 0xFF
        return if (colorAlpha == ALPHA_OPAQUE) baseAlpha else (baseAlpha * colorAlpha) / ALPHA_OPAQUE
    }

    /** Returns true when Game Assistant's [gameMode] represents a high-performance state. */
    fun isHighPerformanceGameMode(gameMode: Int): Boolean =
        gameMode == GAME_MODE_RAMPAGE ||
            gameMode == GAME_MODE_PERFORMANCE ||
            gameMode == GAME_MODE_SUPER_GOD

    /**
     * Resolves the master toggle state, honoring [explicitEnabled] when persisted and
     * falling back to active legacy sub-options for unmigrated configurations.
     */
    fun resolveMasterEnabled(
        explicitEnabled: Boolean?,
        externalPercent: Boolean,
        chargingColor: Boolean,
        percentBold: Boolean,
        style: BatteryIndicatorStyle,
        performanceModeColor: Boolean = false
    ): Boolean = explicitEnabled ?: (
        externalPercent ||
            chargingColor ||
            performanceModeColor ||
            percentBold ||
            style != BatteryIndicatorStyle.DEFAULT_FRAMED
    )

    /** Returns the override text color for inner percentage digits, or null to keep stock color. */
    fun resolveInnerPercentTextColor(options: BatteryIndicatorOptions): Int? {
        if (!options.enabled || options.externalPercent || !options.style.spec.isFilledContainer) {
            return null
        }
        return COLOR_WHITE
    }

    /** Resolves inner percentage text sizing and centering rules for [options]. */
    fun resolveInnerPercentLayoutSpec(options: BatteryIndicatorOptions): InnerPercentLayoutSpec {
        if (!options.enabled || options.externalPercent) return STOCK_INNER_PERCENT_LAYOUT
        return options.style.spec.innerPercentLayout
    }

    /** Returns the target lit segment count for [segmented] at [level] and [isCharging]. */
    fun resolveSegmentedTargetCount(
        segmented: BatteryLevelMode.Segmented,
        level: Int,
        isCharging: Boolean
    ): Int {
        val clamped = level.coerceIn(0, 100)
        val count = segmented.segmentMinLevels.count { clamped >= it }
        return if (isCharging) count.coerceAtLeast(1) else count
    }

    /** Returns the target lit segment count for [style], or 0 when [style] is continuous. */
    fun resolveSegmentedTargetCount(
        style: BatteryIndicatorStyle,
        level: Int,
        isCharging: Boolean
    ): Int {
        val segmented = style.spec.segmentedMode ?: return 0
        return resolveSegmentedTargetCount(segmented, level, isCharging)
    }

    /** Returns the target lit segment count for [BatteryIndicatorStyle.SEGMENTED]. */
    fun resolveSegmentedTargetCount(level: Int, isCharging: Boolean): Int =
        resolveSegmentedTargetCount(BatteryIndicatorStyle.SEGMENTED, level, isCharging)

    /** Returns the number of segments currently lit for [segmented] at animation [step]. */
    fun resolveSegmentedLitCount(
        segmented: BatteryLevelMode.Segmented,
        level: Int,
        isCharging: Boolean,
        chargingStyle: SegmentedChargingStyle,
        step: Int
    ): Int {
        val target = resolveSegmentedTargetCount(segmented, level, isCharging)
        if (!isCharging || !segmented.supportsChargingAnimation || target == 0) return target
        val normalizedStep = if (step >= 0) step else 0
        return when (chargingStyle) {
            SegmentedChargingStyle.FILL_FROM_EMPTY -> normalizedStep % (target + 1)
            SegmentedChargingStyle.BLINK_CURRENT ->
                if (normalizedStep % 2 == 0) target else (target - 1).coerceAtLeast(0)
        }
    }

    /** Returns the number of segments currently lit for [style] at animation [step]. */
    fun resolveSegmentedLitCount(
        style: BatteryIndicatorStyle,
        level: Int,
        isCharging: Boolean,
        chargingStyle: SegmentedChargingStyle,
        step: Int
    ): Int {
        val segmented = style.spec.segmentedMode ?: return 0
        return resolveSegmentedLitCount(segmented, level, isCharging, chargingStyle, step)
    }

    /** Returns the number of segments currently lit for [BatteryIndicatorStyle.SEGMENTED]. */
    fun resolveSegmentedLitCount(
        level: Int,
        isCharging: Boolean,
        chargingStyle: SegmentedChargingStyle,
        step: Int
    ): Int = resolveSegmentedLitCount(
        style = BatteryIndicatorStyle.SEGMENTED,
        level = level,
        isCharging = isCharging,
        chargingStyle = chargingStyle,
        step = step
    )

    /** Returns the active low-battery alert threshold (0..100) for [spec] and [options]. */
    fun resolveLowBatteryThreshold(
        spec: BatteryStyleSpec,
        options: BatteryIndicatorOptions
    ): Int {
        val blink = spec.blinkSpec ?: return LOW_BATTERY_MAX_LEVEL
        if (!options.lowBatteryBlinkEnabled) return blink.defaultThresholdPercent
        return resolveEffectiveBlinkThreshold(spec, options.lowBatteryBlinkThreshold)
            ?: LOW_BATTERY_MAX_LEVEL
    }

    /** Returns the effective low-battery blink threshold (0..100), or null if blink is unsupported. */
    fun resolveEffectiveBlinkThreshold(
        spec: BatteryStyleSpec,
        userThreshold: Int? = null
    ): Int? {
        val blink = spec.blinkSpec ?: return null
        val raw = if (blink.allowUserThresholdOverride && userThreshold != null) {
            userThreshold
        } else {
            blink.defaultThresholdPercent
        }
        return raw.coerceIn(0, 100)
    }

    /** Returns the effective low-battery blink threshold for [options], or null if unsupported. */
    fun resolveEffectiveBlinkThreshold(options: BatteryIndicatorOptions): Int? =
        resolveEffectiveBlinkThreshold(options.style.spec, options.lowBatteryBlinkThreshold)

    /** Returns true when low-battery blinking should be active for [state] and [spec]. */
    fun shouldBlinkLowBattery(
        state: BatteryIndicatorState,
        spec: BatteryStyleSpec,
        userThreshold: Int? = null,
        blinkEnabled: Boolean = true
    ): Boolean {
        if (!blinkEnabled || state.isCharging) return false
        val threshold = resolveEffectiveBlinkThreshold(spec, userThreshold) ?: return false
        return threshold > 0 && state.clampedLevel in 1..threshold
    }

    /** Returns true when low-battery blinking should be active for [state] and [options]. */
    fun shouldBlinkLowBattery(
        state: BatteryIndicatorState,
        options: BatteryIndicatorOptions
    ): Boolean = shouldBlinkLowBattery(
        state = state,
        spec = options.style.spec,
        userThreshold = options.lowBatteryBlinkThreshold,
        blinkEnabled = options.lowBatteryBlinkEnabled
    )

    /** Resolves frame/fill visibility for [animationStep] under [spec]'s blink configuration. */
    fun resolveBlinkVisibility(
        state: BatteryIndicatorState,
        spec: BatteryStyleSpec,
        animationStep: Int,
        userThreshold: Int? = null,
        blinkEnabled: Boolean = true
    ): BatteryBlinkVisibility {
        val blink = spec.blinkSpec ?: return BatteryBlinkVisibility()
        if (!shouldBlinkLowBattery(state, spec, userThreshold, blinkEnabled)) {
            return BatteryBlinkVisibility()
        }
        val normalizedStep = if (animationStep >= 0) animationStep else 0
        if (normalizedStep % BLINK_STEP_MODULUS == 0) return BatteryBlinkVisibility()
        return BatteryBlinkVisibility(
            showFrame = BatteryBlinkTarget.FRAME !in blink.targets,
            showFill = BatteryBlinkTarget.FILL !in blink.targets
        )
    }

    /** Resolves frame/fill visibility for [animationStep] under [options]. */
    fun resolveBlinkVisibility(
        state: BatteryIndicatorState,
        options: BatteryIndicatorOptions,
        animationStep: Int
    ): BatteryBlinkVisibility = resolveBlinkVisibility(
        state = state,
        spec = options.style.spec,
        animationStep = animationStep,
        userThreshold = options.lowBatteryBlinkThreshold,
        blinkEnabled = options.lowBatteryBlinkEnabled
    )

    /** Masks [colors] alphas to zero for layers hidden by [visibility]. */
    fun applyBlinkVisibility(
        colors: BatteryResolvedColors,
        visibility: BatteryBlinkVisibility
    ): BatteryResolvedColors = colors.copy(
        frameAlpha = if (visibility.showFrame) colors.frameAlpha else 0,
        fillAlpha = if (visibility.showFill) colors.fillAlpha else 0
    )

    /** Resolves the active periodic animation contract for [state] and [spec], or null if static. */
    fun resolveAnimationSpec(
        state: BatteryIndicatorState,
        spec: BatteryStyleSpec,
        userThreshold: Int? = null,
        blinkEnabled: Boolean = true
    ): BatteryAnimationSpec? {
        val segmented = spec.segmentedMode
        if (state.isCharging && segmented != null && segmented.supportsChargingAnimation) {
            return BatteryAnimationSpec(
                kind = BatteryAnimationKind.SEGMENTED_CHARGING,
                tickIntervalMs = segmented.chargingTickIntervalMs,
                stepModulus = computeChargingStepModulus(segmented.segmentCount)
            )
        }
        val blink = spec.blinkSpec
        if (blink != null && shouldBlinkLowBattery(state, spec, userThreshold, blinkEnabled)) {
            return BatteryAnimationSpec(
                kind = BatteryAnimationKind.LOW_BATTERY_BLINK,
                tickIntervalMs = blink.toggleIntervalMs,
                stepModulus = BLINK_STEP_MODULUS
            )
        }
        return null
    }

    /** Resolves the active periodic animation contract for [state] and [options], or null if static. */
    fun resolveAnimationSpec(
        state: BatteryIndicatorState,
        options: BatteryIndicatorOptions
    ): BatteryAnimationSpec? = resolveAnimationSpec(
        state = state,
        spec = options.style.spec,
        userThreshold = options.lowBatteryBlinkThreshold,
        blinkEnabled = options.lowBatteryBlinkEnabled
    )

    private fun computeChargingStepModulus(segmentCount: Int): Int {
        var acc = 2L
        for (cycle in 3..(segmentCount + 1)) {
            acc = lcm(acc, cycle.toLong())
        }
        return acc.toInt()
    }

    private fun lcm(a: Long, b: Long): Long = (a / gcd(a, b)) * b

    private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)

    /** Returns true when percentage digits belong to the right of the battery icon. */
    fun usesExternalPercentPlacement(options: BatteryIndicatorOptions): Boolean =
        options.enabled && (options.externalPercent || !options.style.supportsInnerPercent)

    /** Returns true when the external percentage TextView should be visible. */
    fun shouldShowExternalPercent(
        options: BatteryIndicatorOptions,
        systemShowPercent: Boolean,
        isVirtualBattery: Boolean = false
    ): Boolean {
        if (!usesExternalPercentPlacement(options) || isVirtualBattery) return false
        return options.externalPercent || systemShowPercent
    }

    /** Returns true when stock BatteryMeterView icon lookup must ignore inner-percent mode. */
    fun shouldForcePureStockIcon(options: BatteryIndicatorOptions): Boolean =
        usesExternalPercentPlacement(options)

    /** Returns true when stock VectorDrawable should be kept instead of custom rendering. */
    fun shouldUseStockDrawable(
        level: Int,
        isCharging: Boolean,
        isStateUnknown: Boolean,
        isVirtualBattery: Boolean
    ): Boolean {
        if (isStateUnknown || isVirtualBattery) return true
        return level <= 0 && !isCharging
    }
}
