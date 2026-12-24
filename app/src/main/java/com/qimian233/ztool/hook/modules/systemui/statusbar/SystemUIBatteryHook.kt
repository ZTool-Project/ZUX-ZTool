package com.qimian233.ztool.hook.modules.systemui.statusbar

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.ArrayList
import java.util.Collections
import java.util.Locale
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Hooks SystemUI status bar battery indicator rendering and percentage layout. */
// See docs/research/systemui_battery_indicator.md
@SuppressLint("PrivateApi", "DiscouragedApi")
class SystemUIBatteryHook : AppHookModule() {

    private data class Host(
        val containerField: Field,
        val iconViewField: Field,
        val percentViewField: Field,
        val levelField: Field,
        val chargingField: Field,
        val chargeRateField: Field?,
        val pluggedInField: Field?,
        val isPowerSaveField: Field?,
        val isBlackThemeField: Field?,
        val batteryStateUnknownField: Field?,
        val batteryHealthField: Field?,
        val globalBypassField: Field?,
        val protectedMinLevelField: Field?,
        val textColorField: Field?,
        val isShowPercentMethod: Method?,
        val isPowerSaveMethod: Method?,
        val bypassChargingMethod: Method?,
        val virtualBatteryMethod: Method?,
        val updateBatteryIconMethod: Method
    )

    private val customDrawables =
        Collections.synchronizedMap(WeakHashMap<ImageView, ZToolBatteryDrawable>())
    private val stockDrawables =
        Collections.synchronizedMap(WeakHashMap<ImageView, Drawable>())
    private val trackedViews =
        Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap<LinearLayout, Boolean>()))
    private val gameModeObservers =
        Collections.synchronizedMap(WeakHashMap<LinearLayout, ContentObserver>())
    private var remotePrefsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private val forcePureStockIconDepth = object : ThreadLocal<Int>() {
        override fun initialValue(): Int = 0
    }

    private inline fun <T> withForcedPureStockIcon(enabled: Boolean, block: () -> T): T {
        if (!enabled) return block()
        forcePureStockIconDepth.set((forcePureStockIconDepth.get() ?: 0) + 1)
        return try {
            block()
        } finally {
            val next = (forcePureStockIconDepth.get() ?: 1) - 1
            forcePureStockIconDepth.set(next.coerceAtLeast(0))
        }
    }

    override fun getModuleName(): String = PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun isEnabled(): Boolean = readOptions().enabled

    override fun handleLoadPackage(param: PackageLoadedParam) {
        if (param.packageName != ScopeKeys.SYSTEM_UI.packageName) return
        hookSystemUIBattery(param.defaultClassLoader)
    }

    private fun readOptions(): BatteryIndicatorOptions = try {
        val prefs = xposed.getRemotePreferences(PREFS_NAME)
        val externalPercent = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENTAGE.name,
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENTAGE.default
        )
        val chargingColor = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_CHARGING_COLOR.name,
            PreferenceKeys.SYSTEMUI_BATTERY_CHARGING_COLOR.default
        )
        val performanceModeColor = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR.name,
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR.default
        )
        val percentBold = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENT_BOLD.name,
            PreferenceKeys.SYSTEMUI_BATTERY_PERCENT_BOLD.default
        )
        val style = BatteryIndicatorStyle.fromPref(
            prefs.getString(
                PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE.name,
                PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR_STYLE.default
            )
        )
        val segmentedClassicColor = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR.name,
            PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CLASSIC_COLOR.default
        )
        val segmentedChargingStyle = SegmentedChargingStyle.fromPref(
            prefs.getString(
                PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE.name,
                PreferenceKeys.SYSTEMUI_BATTERY_SEGMENTED_CHARGING_STYLE.default
            )
        )
        val lowBatteryBlinkEnabled = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK.name,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK.default
        )
        val lowBatteryBlinkThreshold = prefs.getInt(
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK_THRESHOLD.name,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_BLINK_THRESHOLD.default
        )
        val normalChargingColorValue = prefs.getInt(
            PreferenceKeys.SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE.name,
            PreferenceKeys.SYSTEMUI_BATTERY_NORMAL_CHARGING_COLOR_VALUE.default
        )
        val fastChargingColorValue = prefs.getInt(
            PreferenceKeys.SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE.name,
            PreferenceKeys.SYSTEMUI_BATTERY_FAST_CHARGING_COLOR_VALUE.default
        )
        val performanceModeColorValue = prefs.getInt(
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE.name,
            PreferenceKeys.SYSTEMUI_BATTERY_PERFORMANCE_COLOR_VALUE.default
        )
        val customLowBatteryColor = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR.name,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR.default
        )
        val lowBatteryColorValue = prefs.getInt(
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR_VALUE.name,
            PreferenceKeys.SYSTEMUI_BATTERY_LOW_COLOR_VALUE.default
        )
        val customPowerSaveColor = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR.name,
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR.default
        )
        val powerSaveColorValue = prefs.getInt(
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE.name,
            PreferenceKeys.SYSTEMUI_BATTERY_POWER_SAVE_COLOR_VALUE.default
        )
        val customHealthFrameColor = prefs.getBoolean(
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR.name,
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR.default
        )
        val healthFrameColorValue = prefs.getInt(
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE.name,
            PreferenceKeys.SYSTEMUI_BATTERY_HEALTH_FRAME_COLOR_VALUE.default
        )
        val explicitEnabled = if (prefs.contains(PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.name)) {
            prefs.getBoolean(
                PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.name,
                PreferenceKeys.SYSTEMUI_BATTERY_INDICATOR.default
            )
        } else {
            null
        }
        BatteryIndicatorOptions(
            enabled = BatteryIndicatorPolicy.resolveMasterEnabled(
                explicitEnabled = explicitEnabled,
                externalPercent = externalPercent,
                chargingColor = chargingColor,
                percentBold = percentBold,
                style = style,
                performanceModeColor = performanceModeColor
            ),
            externalPercent = externalPercent,
            chargingColor = chargingColor,
            performanceModeColor = performanceModeColor,
            percentBold = percentBold,
            style = style,
            segmentedClassicColor = segmentedClassicColor,
            segmentedChargingStyle = segmentedChargingStyle,
            lowBatteryBlinkEnabled = lowBatteryBlinkEnabled,
            lowBatteryBlinkThreshold = lowBatteryBlinkThreshold,
            normalChargingColorValue = normalChargingColorValue,
            fastChargingColorValue = fastChargingColorValue,
            performanceModeColorValue = performanceModeColorValue,
            customLowBatteryColor = customLowBatteryColor,
            lowBatteryColorValue = lowBatteryColorValue,
            customPowerSaveColor = customPowerSaveColor,
            powerSaveColorValue = powerSaveColorValue,
            customHealthFrameColor = customHealthFrameColor,
            healthFrameColorValue = healthFrameColorValue
        )
    } catch (_: Throwable) {
        logger.warn("Failed to read battery indicator preferences, using defaults")
        BatteryIndicatorOptions()
    }

    private fun hookSystemUIBattery(classLoader: ClassLoader) {
        try {
            val viewClass = classLoader.loadClass(BATTERY_METER_VIEW_CLASS)
            val host = resolveHost(viewClass)

            val ctor = viewClass.getDeclaredConstructor(
                Context::class.java,
                AttributeSet::class.java,
                Int::class.javaPrimitiveType
            )
            hookWithId(ctor, "battery_ctor") { chain ->
                chain.proceed()
                (chain.thisObject as? LinearLayout)?.let { syncBatteryView(host, it) }
                null
            }

            host.isShowPercentMethod?.let { method ->
                hookWithId(method, "battery_is_show_percent") { chain ->
                    if ((forcePureStockIconDepth.get() ?: 0) > 0) {
                        false
                    } else {
                        chain.proceed()
                    }
                }
            }

            hookWithId(
                host.updateBatteryIconMethod,
                "battery_update_icon"
            ) { chain ->
                val options = readOptions()
                val result = withForcedPureStockIcon(
                    BatteryIndicatorPolicy.shouldForcePureStockIcon(options)
                ) {
                    chain.proceed()
                }
                (chain.thisObject as? LinearLayout)?.let { syncBatteryDrawable(host, it, options) }
                result
            }

            runCatching {
                findMethod(viewClass, "updateBatteryIconOTG", Boolean::class.javaPrimitiveType!!)
            }.getOrNull()?.let { method ->
                hookWithId(method, "battery_update_icon_otg") { chain ->
                    val options = readOptions()
                    val result = withForcedPureStockIcon(
                        BatteryIndicatorPolicy.shouldForcePureStockIcon(options)
                    ) {
                        chain.proceed()
                    }
                    (chain.thisObject as? LinearLayout)?.let { syncBatteryDrawable(host, it, options) }
                    result
                }
            }

            runCatching {
                findMethod(
                    viewClass,
                    "onBatteryLevelDualChanged",
                    Int::class.javaPrimitiveType!!,
                    Int::class.javaPrimitiveType!!,
                    Int::class.javaPrimitiveType!!,
                    Int::class.javaPrimitiveType!!,
                    Int::class.javaPrimitiveType!!,
                    Boolean::class.javaPrimitiveType!!
                )
            }.getOrNull()?.let { method ->
                hookWithId(method, "battery_level_dual") { chain ->
                    val result = chain.proceed()
                    (chain.thisObject as? LinearLayout)?.let { syncBatteryView(host, it) }
                    result
                }
            }

            runCatching {
                findMethod(
                    viewClass,
                    "onDarkChanged",
                    ArrayList::class.java,
                    Float::class.javaPrimitiveType!!,
                    Int::class.javaPrimitiveType!!
                )
            }.getOrNull()?.let { method ->
                hookWithId(method, "battery_dark_changed") { chain ->
                    val result = chain.proceed()
                    (chain.thisObject as? LinearLayout)?.let { view ->
                        val options = readOptions()
                        if (options.enabled) {
                            syncPercentTypeface(host, view, options)
                            syncBatteryDrawable(host, view, options)
                            if (!BatteryIndicatorPolicy.usesExternalPercentPlacement(options)) {
                                syncInnerPercentStyle(host, view, options)
                                syncInnerPercentTextColor(host, view, options)
                            }
                        } else {
                            restoreStockDrawable(host, view)
                        }
                    }
                    result
                }
            }

            runCatching {
                findMethod(viewClass, "onPowerSaveChanged", Boolean::class.javaPrimitiveType!!)
            }.getOrNull()?.let { method ->
                hookWithId(method, "battery_power_save") { chain ->
                    val result = chain.proceed()
                    (chain.thisObject as? LinearLayout)?.let { syncBatteryDrawable(host, it, readOptions()) }
                    result
                }
            }

            runCatching {
                findMethod(viewClass, "onAttachedToWindow")
            }.getOrNull()?.let { method ->
                hookWithId(method, "battery_attached") { chain ->
                    val result = chain.proceed()
                    (chain.thisObject as? LinearLayout)?.let { view ->
                        trackedViews.add(view)
                        val options = readOptions()
                        if (options.enabled) {
                            syncGameModeObserver(host, view, options)
                            syncBatteryDrawable(host, view, options)
                        } else {
                            unregisterGameModeObserver(view)
                        }
                    }
                    result
                }
            }

            runCatching {
                findMethod(viewClass, "onDetachedFromWindow")
            }.getOrNull()?.let { method ->
                hookWithId(method, "battery_detached") { chain ->
                    (chain.thisObject as? LinearLayout)?.let { view ->
                        trackedViews.remove(view)
                        unregisterGameModeObserver(view)
                    }
                    chain.proceed()
                }
            }

            hookWithId(
                findMethod(viewClass, "updateShowPercent"),
                "battery_update_show_percent"
            ) { chain ->
                val result = chain.proceed()
                (chain.thisObject as? LinearLayout)?.let { syncBatteryView(host, it) }
                result
            }

            hookWithId(
                findMethod(viewClass, "updatePercentText"),
                "battery_update_percent_text"
            ) { chain ->
                val result = chain.proceed()
                (chain.thisObject as? LinearLayout)?.let { view ->
                    val options = readOptions()
                    if (options.enabled) {
                        syncPercentTypeface(host, view, options)
                        if (BatteryIndicatorPolicy.usesExternalPercentPlacement(options)) {
                            ensureExternalPercentLayout(host, view)
                            syncExternalPercentage(host, view, options)
                        } else {
                            ensureInnerPercentLayout(host, view)
                            syncInnerPercentStyle(host, view, options)
                            syncInnerPercentTextColor(host, view, options)
                        }
                    }
                }
                result
            }

            hookWithId(
                findMethod(viewClass, "scaleBatteryMeterViews"),
                "battery_scale_views"
            ) { chain ->
                val result = chain.proceed()
                (chain.thisObject as? LinearLayout)?.let { view ->
                    val options = readOptions()
                    if (options.enabled) {
                        syncPercentTypeface(host, view, options)
                        if (BatteryIndicatorPolicy.usesExternalPercentPlacement(options)) {
                            ensureExternalPercentLayout(host, view)
                        } else {
                            ensureInnerPercentLayout(host, view)
                            syncInnerPercentStyle(host, view, options)
                        }
                    }
                }
                result
            }

            registerRemotePreferenceRefresh(host)
            logger.info("SystemUI battery indicator hook loaded")
        } catch (t: Throwable) {
            logger.error("Failed to load SystemUI battery indicator hook", t)
        }
    }

    private fun resolveHost(viewClass: Class<*>): Host = Host(
        containerField = findField(viewClass, "mBatteryPercentViewContainer"),
        iconViewField = findField(viewClass, "mBatteryIconView"),
        percentViewField = findField(viewClass, "mBatteryPercentView"),
        levelField = findField(viewClass, "mLevel"),
        chargingField = findField(viewClass, "mCharging"),
        chargeRateField = runCatching { findField(viewClass, "mChargeRate") }.getOrNull(),
        pluggedInField = runCatching { findField(viewClass, "mPluggedIn") }.getOrNull(),
        isPowerSaveField = runCatching { findField(viewClass, "mIsPowerSave") }.getOrNull(),
        isBlackThemeField = runCatching { findField(viewClass, "mIsBlackTheme") }.getOrNull(),
        batteryStateUnknownField = runCatching { findField(viewClass, "mBatteryStateUnknown") }.getOrNull(),
        batteryHealthField = runCatching { findField(viewClass, "batteryHealth") }.getOrNull(),
        globalBypassField = runCatching { findField(viewClass, "mGlobalBypassChargingStatus") }.getOrNull(),
        protectedMinLevelField = runCatching { findField(viewClass, "BATTERY_PROTECTED_MIN_LEVEL") }.getOrNull(),
        textColorField = runCatching { findField(viewClass, "mTextColor") }.getOrNull(),
        isShowPercentMethod = runCatching { findMethod(viewClass, "isShowPercent") }.getOrNull(),
        isPowerSaveMethod = runCatching { findMethod(viewClass, "isPowerSave") }.getOrNull(),
        bypassChargingMethod = runCatching { findMethod(viewClass, "getBypassChargingStatus") }.getOrNull(),
        virtualBatteryMethod = runCatching { findMethod(viewClass, "getVirtualBatteryStatus") }.getOrNull(),
        updateBatteryIconMethod = findMethod(viewClass, "updateBatteryIcon", Boolean::class.javaPrimitiveType!!)
    )

    private fun syncBatteryView(host: Host, view: LinearLayout) {
        val options = readOptions()
        if (!options.enabled) {
            unregisterGameModeObserver(view)
            restoreStockDrawable(host, view)
            return
        }
        val externalPlacement = BatteryIndicatorPolicy.usesExternalPercentPlacement(options)
        if (externalPlacement) {
            ensureExternalPercentLayout(host, view)
            syncExternalPercentage(host, view, options)
        } else {
            ensureInnerPercentLayout(host, view)
        }
        syncPercentTypeface(host, view, options)
        syncBatteryDrawable(host, view, options)
        if (!externalPlacement) {
            syncInnerPercentStyle(host, view, options)
            syncInnerPercentTextColor(host, view, options)
        }
    }

    private fun syncPercentTypeface(
        host: Host,
        view: LinearLayout,
        options: BatteryIndicatorOptions
    ) {
        try {
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            val targetStyle = if (options.percentBold) Typeface.BOLD else Typeface.NORMAL
            val current = percentView.typeface
            val isCurrentlyBold = (current?.isBold == true) || percentView.paint.isFakeBoldText
            if (isCurrentlyBold != options.percentBold) {
                val targetTypeface = if (current != null) {
                    Typeface.create(current, targetStyle)
                } else {
                    Typeface.defaultFromStyle(targetStyle)
                }
                percentView.setTypeface(targetTypeface, targetStyle)
            }
        } catch (t: Throwable) {
            logger.error("Failed to sync battery percentage typeface", t)
        }
    }

    private fun syncInnerPercentStyle(
        host: Host,
        view: LinearLayout,
        options: BatteryIndicatorOptions
    ) {
        try {
            val container = host.containerField.get(view) as? FrameLayout ?: return
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            if (percentView.parent !== container) return
            val spec = if (isUsingStockFallback(host, view)) {
                BatteryIndicatorPolicy.STOCK_INNER_PERCENT_LAYOUT
            } else {
                BatteryIndicatorPolicy.resolveInnerPercentLayoutSpec(options)
            }
            applyInnerPercentLayoutSpec(percentView, view.context, spec)
        } catch (t: Throwable) {
            logger.error("Failed to sync inner battery percentage layout", t)
        }
    }

    private fun applyInnerPercentLayoutSpec(
        percentView: TextView,
        context: Context,
        spec: InnerPercentLayoutSpec
    ) {
        val targetPaddingEnd = if (spec.symmetricPadding) {
            0
        } else {
            dpToPx(context, STOCK_INNER_PADDING_END_DP)
        }
        if (percentView.paddingStart != 0 ||
            percentView.paddingTop != 0 ||
            percentView.paddingEnd != targetPaddingEnd ||
            percentView.paddingBottom != 0
        ) {
            percentView.setPaddingRelative(0, 0, targetPaddingEnd, 0)
        }
        if (percentView.includeFontPadding != spec.includeFontPadding) {
            percentView.includeFontPadding = spec.includeFontPadding
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            percentView.isFallbackLineSpacing != spec.includeFontPadding
        ) {
            percentView.isFallbackLineSpacing = spec.includeFontPadding
        }

        val density = context.resources.displayMetrics.density
        var targetPx = getOriginalTextSizePx(context) * spec.baseSizeScale
        val maxWidthDp = spec.maxWidthDp
        if (maxWidthDp != null) {
            val sampleText = percentView.text?.takeIf { it.isNotEmpty() }?.toString() ?: "100"
            val measurePaint = TextPaint(percentView.paint).apply {
                textSize = targetPx
            }
            val measuredWidth = measurePaint.measureText(sampleText)
            val maxWidthPx = maxWidthDp * density
            if (measuredWidth > maxWidthPx && measuredWidth > 0f) {
                targetPx = max(MIN_INNER_TEXT_SIZE_DP * density, targetPx * (maxWidthPx / measuredWidth))
            }
        }
        if (abs(percentView.textSize - targetPx) > TEXT_SIZE_EPSILON_PX) {
            percentView.setTextSize(TypedValue.COMPLEX_UNIT_PX, targetPx)
        }

        val targetTranslationY = if (!spec.includeFontPadding) {
            val metricsPaint = TextPaint(percentView.paint).apply {
                textSize = targetPx
            }
            val fm = metricsPaint.fontMetrics
            val lineCenter = (fm.ascent + fm.descent) * 0.5f
            val bounds = Rect()
            metricsPaint.getTextBounds(VERTICAL_METRICS_SAMPLE, 0, VERTICAL_METRICS_SAMPLE.length, bounds)
            val visualCenter = if (!bounds.isEmpty) {
                (bounds.top + bounds.bottom) * 0.5f
            } else {
                lineCenter
            }
            spec.centerOffsetYDp * density + (lineCenter - visualCenter)
        } else {
            spec.centerOffsetYDp * density
        }
        if (abs(percentView.translationY - targetTranslationY) > TRANSLATION_EPSILON_PX) {
            percentView.translationY = targetTranslationY
        }
    }

    private fun syncInnerPercentTextColor(
        host: Host,
        view: LinearLayout,
        options: BatteryIndicatorOptions
    ) {
        val overrideColor = BatteryIndicatorPolicy.resolveInnerPercentTextColor(options) ?: return
        try {
            if (isUsingStockFallback(host, view)) return
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            if (percentView.currentTextColor != overrideColor) {
                percentView.setTextColor(overrideColor)
            }
        } catch (t: Throwable) {
            logger.error("Failed to sync inner battery percentage text color", t)
        }
    }

    private fun isUsingStockFallback(host: Host, view: LinearLayout): Boolean {
        val level = host.levelField.getInt(view)
        val rawCharging = host.chargingField.getBoolean(view)
        val bypassCharging = (host.bypassChargingMethod?.invoke(view) as? Boolean) ?: false
        val virtualBattery = (host.virtualBatteryMethod?.invoke(view) as? Boolean) ?: false
        val stateUnknown = host.batteryStateUnknownField?.getBoolean(view) ?: false
        val effectiveCharging = rawCharging && !bypassCharging && !virtualBattery
        return BatteryIndicatorPolicy.shouldUseStockDrawable(
            level = level,
            isCharging = effectiveCharging,
            isStateUnknown = stateUnknown,
            isVirtualBattery = virtualBattery
        )
    }

    private fun ensureExternalPercentLayout(host: Host, view: LinearLayout) {
        try {
            val container = host.containerField.get(view) as? FrameLayout ?: return
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            if (percentView.parent === container) {
                container.removeView(percentView)
                val layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = getQsBatteryPadding(view.context)
                }
                view.addView(percentView, layoutParams)
            }
            applyExternalPercentStyle(host, view)
        } catch (t: Throwable) {
            logger.error("Failed to move battery percentage view outside icon", t)
        }
    }

    private fun applyExternalPercentStyle(host: Host, view: LinearLayout) {
        try {
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            percentView.layoutParams?.let { lp ->
                if (lp.width != ViewGroup.LayoutParams.WRAP_CONTENT ||
                    lp.height != ViewGroup.LayoutParams.WRAP_CONTENT
                ) {
                    lp.width = ViewGroup.LayoutParams.WRAP_CONTENT
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    percentView.layoutParams = lp
                }
            }
            percentView.setPaddingRelative(0, 0, 0, 0)
            if (!percentView.includeFontPadding) {
                percentView.includeFontPadding = true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !percentView.isFallbackLineSpacing) {
                percentView.isFallbackLineSpacing = true
            }
            if (percentView.translationY != 0f) {
                percentView.translationY = 0f
            }
            val originalSp = getOriginalTextSizeSp(view.context)
            percentView.setTextSize(TypedValue.COMPLEX_UNIT_SP, originalSp + EXTERNAL_TEXT_SIZE_BONUS_SP)
            restoreHostPercentTextColor(host, view)
        } catch (t: Throwable) {
            logger.error("Failed to adjust external battery percentage text style", t)
        }
    }

    private fun isSystemShowPercent(host: Host, view: LinearLayout): Boolean =
        (host.isShowPercentMethod?.invoke(view) as? Boolean) ?: false

    private fun isVirtualBattery(host: Host, view: LinearLayout): Boolean =
        (host.virtualBatteryMethod?.invoke(view) as? Boolean) ?: false

    private fun restoreHostPercentTextColor(host: Host, view: LinearLayout) {
        try {
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            val textColor = host.textColorField?.getInt(view) ?: 0
            if (textColor != 0 && percentView.currentTextColor != textColor) {
                percentView.setTextColor(textColor)
            }
        } catch (t: Throwable) {
            logger.error("Failed to restore host battery percentage text color", t)
        }
    }

    private fun ensureInnerPercentLayout(host: Host, view: LinearLayout) {
        try {
            val container = host.containerField.get(view) as? FrameLayout ?: return
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            if (percentView.parent !== container) {
                (percentView.parent as? ViewGroup)?.removeView(percentView)
                container.addView(
                    percentView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                )
                percentView.gravity = Gravity.CENTER
                restoreHostPercentTextColor(host, view)
                val shouldShow = isSystemShowPercent(host, view) && !isVirtualBattery(host, view)
                percentView.visibility = if (shouldShow) View.VISIBLE else View.GONE
                if (shouldShow) {
                    percentView.text = host.levelField.getInt(view).toString()
                }
            }
        } catch (t: Throwable) {
            logger.error("Failed to restore battery percentage view inside icon", t)
        }
    }

    private fun syncExternalPercentage(
        host: Host,
        view: LinearLayout,
        options: BatteryIndicatorOptions
    ) {
        try {
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            val shouldShow = BatteryIndicatorPolicy.shouldShowExternalPercent(
                options = options,
                systemShowPercent = isSystemShowPercent(host, view),
                isVirtualBattery = isVirtualBattery(host, view)
            )
            val targetVisibility = if (shouldShow) View.VISIBLE else View.GONE
            if (percentView.visibility != targetVisibility) {
                percentView.visibility = targetVisibility
            }
            if (shouldShow) {
                updateExternalPercentText(host, view)
            }
        } catch (t: Throwable) {
            logger.error("Failed to sync external battery percentage", t)
        }
    }

    private fun updateExternalPercentText(host: Host, view: LinearLayout) {
        try {
            val percentView = host.percentViewField.get(view) as? TextView ?: return
            val level = host.levelField.getInt(view)
            percentView.text = String.format(Locale.US, "%d%%", level)
        } catch (t: Throwable) {
            logger.error("Failed to update external battery percentage text", t)
        }
    }

    private fun syncBatteryDrawable(
        host: Host,
        view: LinearLayout,
        options: BatteryIndicatorOptions
    ) {
        trackedViews.add(view)
        if (!options.enabled) {
            unregisterGameModeObserver(view)
            restoreStockDrawable(host, view)
            return
        }
        syncGameModeObserver(host, view, options)
        try {
            val iconView = host.iconViewField.get(view) as? ImageView ?: return
            val currentDrawable = iconView.drawable
            if (currentDrawable != null && currentDrawable !is ZToolBatteryDrawable) {
                stockDrawables[iconView] = currentDrawable
            }

            val level = host.levelField.getInt(view)
            val rawCharging = host.chargingField.getBoolean(view)
            val bypassCharging = (host.bypassChargingMethod?.invoke(view) as? Boolean) ?: false
            val virtualBattery = (host.virtualBatteryMethod?.invoke(view) as? Boolean) ?: false
            val stateUnknown = host.batteryStateUnknownField?.getBoolean(view) ?: false
            val effectiveCharging = rawCharging && !bypassCharging && !virtualBattery

            if (BatteryIndicatorPolicy.shouldUseStockDrawable(
                    level = level,
                    isCharging = effectiveCharging,
                    isStateUnknown = stateUnknown,
                    isVirtualBattery = virtualBattery
                )
            ) {
                if (currentDrawable is ZToolBatteryDrawable) {
                    stockDrawables[iconView]?.let { iconView.setImageDrawable(it) }
                }
                return
            }

            val chargeRate = host.chargeRateField?.getInt(view) ?: 0
            val pluggedIn = host.pluggedInField?.getBoolean(view) ?: rawCharging
            val isPowerSave = (host.isPowerSaveMethod?.invoke(view) as? Boolean)
                ?: (host.isPowerSaveField?.getBoolean(view) ?: false)
            val isBlackTheme = host.isBlackThemeField?.getBoolean(view) ?: false
            val batteryHealth = host.batteryHealthField?.getInt(view) ?: 0
            val globalBypass = host.globalBypassField?.getBoolean(view) ?: false
            val protectedMinLevel =
                host.protectedMinLevelField?.getInt(view) ?: DEFAULT_PROTECTED_MIN_LEVEL
            val isHealthFrameActive = (batteryHealth == 1 || globalBypass) &&
                pluggedIn &&
                !bypassCharging &&
                level >= protectedMinLevel &&
                !isPowerSave
            val systemShowPercent = (host.isShowPercentMethod?.invoke(view) as? Boolean) ?: false
            val isHighPerformance = options.performanceModeColor &&
                isHighPerformanceModeActive(view.context)

            val state = BatteryIndicatorState(
                level = level,
                isCharging = effectiveCharging,
                chargeRate = chargeRate,
                isPowerSave = isPowerSave,
                isBlackTheme = isBlackTheme,
                isHealthFrameActive = isHealthFrameActive,
                systemShowPercent = systemShowPercent,
                isHighPerformance = isHighPerformance
            )

            val density = view.resources.displayMetrics.density
            val ztoolDrawable = customDrawables.getOrPut(iconView) {
                ZToolBatteryDrawable(density = density, state = state, options = options)
            }
            val oldWidth = ztoolDrawable.intrinsicWidth
            ztoolDrawable.update(state, options)
            if (iconView.drawable !== ztoolDrawable) {
                iconView.setImageDrawable(ztoolDrawable)
            } else if (ztoolDrawable.intrinsicWidth != oldWidth) {
                // ImageView caches mDrawableWidth until setImageDrawable re-binds a new/null drawable.
                iconView.setImageDrawable(null)
                iconView.setImageDrawable(ztoolDrawable)
                iconView.parent?.requestLayout()
                view.requestLayout()
            }
        } catch (t: Throwable) {
            logger.error("Failed to sync custom battery drawable", t)
        }
    }

    private fun restoreStockDrawable(host: Host, view: LinearLayout) {
        try {
            ensureInnerPercentLayout(host, view)
            val container = host.containerField.get(view) as? FrameLayout
            val percentView = host.percentViewField.get(view) as? TextView
            if (container != null && percentView != null && percentView.parent === container) {
                applyInnerPercentLayoutSpec(
                    percentView,
                    view.context,
                    BatteryIndicatorPolicy.STOCK_INNER_PERCENT_LAYOUT
                )
                percentView.setTypeface(Typeface.defaultFromStyle(Typeface.BOLD))
                restoreHostPercentTextColor(host, view)
            }
            val iconView = host.iconViewField.get(view) as? ImageView ?: return
            if (iconView.drawable is ZToolBatteryDrawable) {
                stockDrawables[iconView]?.let { iconView.setImageDrawable(it) }
                iconView.tag = -1
                runCatching { host.updateBatteryIconMethod.invoke(view, true) }
                iconView.parent?.requestLayout()
                view.requestLayout()
            }
        } catch (t: Throwable) {
            logger.error("Failed to restore stock battery drawable", t)
        }
    }

    private fun getOriginalTextSizePx(context: Context): Float {
        return try {
            val resId = context.resources.getIdentifier(
                "status_bar_battery_text_size",
                "dimen",
                ScopeKeys.SYSTEM_UI.packageName
            )
            if (resId != 0) {
                context.resources.getDimension(resId)
            } else {
                TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP,
                    DEFAULT_TEXT_SIZE_SP,
                    context.resources.displayMetrics
                )
            }
        } catch (_: Throwable) {
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                DEFAULT_TEXT_SIZE_SP,
                context.resources.displayMetrics
            )
        }
    }

    private fun getOriginalTextSizeSp(context: Context): Float {
        val px = getOriginalTextSizePx(context)
        val oneSpPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            1f,
            context.resources.displayMetrics
        )
        return px / oneSpPx
    }

    private fun getQsBatteryPadding(context: Context): Int {
        return try {
            val resId = context.resources.getIdentifier(
                "qs_battery_padding",
                "dimen",
                ScopeKeys.SYSTEM_UI.packageName
            )
            if (resId != 0) context.resources.getDimensionPixelOffset(resId) else DEFAULT_PADDING_PX
        } catch (_: Throwable) {
            DEFAULT_PADDING_PX
        }
    }

    private fun isHighPerformanceModeActive(context: Context): Boolean {
        val gameMode = runCatching {
            Settings.Global.getInt(
                appContentResolver(context),
                KEY_GAME_HELPER_GAME_MODE,
                GAME_MODE_INACTIVE
            )
        }.getOrDefault(GAME_MODE_INACTIVE)
        return BatteryIndicatorPolicy.isHighPerformanceGameMode(gameMode)
    }

    private fun syncGameModeObserver(
        host: Host,
        view: LinearLayout,
        options: BatteryIndicatorOptions
    ) {
        if (!options.enabled || !view.isAttachedToWindow) {
            if (!options.enabled) {
                unregisterGameModeObserver(view)
            }
            return
        }
        if (gameModeObservers.containsKey(view)) return
        val uri = Settings.Global.getUriFor(KEY_GAME_HELPER_GAME_MODE) ?: return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                val latestOptions = readOptions()
                logger.debug(
                    "Game mode changed: perfColor=${latestOptions.performanceModeColor}, " +
                        "active=${isHighPerformanceModeActive(view.context)}"
                )
                syncBatteryDrawable(host, view, latestOptions)
            }
        }
        runCatching {
            appContentResolver(view.context).registerContentObserver(uri, false, observer)
            gameModeObservers[view] = observer
        }
    }

    private fun unregisterGameModeObserver(view: LinearLayout) {
        val observer = gameModeObservers.remove(view) ?: return
        runCatching {
            appContentResolver(view.context).unregisterContentObserver(observer)
        }
    }

    private fun registerRemotePreferenceRefresh(host: Host) {
        runCatching {
            val prefs = xposed.getRemotePreferences(PREFS_NAME)
            remotePrefsListener?.let { prefs.unregisterOnSharedPreferenceChangeListener(it) }
            val mainHandler = Handler(Looper.getMainLooper())
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                mainHandler.post {
                    val snapshot = synchronized(trackedViews) { trackedViews.toList() }
                    for (view in snapshot) {
                        if (view.isAttachedToWindow) {
                            syncBatteryView(host, view)
                        }
                    }
                }
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            remotePrefsListener = listener
        }
    }

    private fun appContentResolver(context: Context): ContentResolver =
        (context.applicationContext ?: context).contentResolver

    companion object {
        private const val PREFS_NAME = "xposed_module_config"
        private const val BATTERY_METER_VIEW_CLASS = "com.android.systemui.battery.BatteryMeterView"
        private const val KEY_GAME_HELPER_GAME_MODE = "game_helper_game_mode"
        private const val GAME_MODE_INACTIVE = -1
        private const val DEFAULT_PROTECTED_MIN_LEVEL = 40
        private const val DEFAULT_TEXT_SIZE_SP = 12f
        private const val EXTERNAL_TEXT_SIZE_BONUS_SP = 3f
        private const val DEFAULT_PADDING_PX = 8
        private const val STOCK_INNER_PADDING_END_DP = 2f
        private const val MIN_INNER_TEXT_SIZE_DP = 5f
        private const val TEXT_SIZE_EPSILON_PX = 0.25f
        private const val TRANSLATION_EPSILON_PX = 0.25f
        private const val VERTICAL_METRICS_SAMPLE = "80"
    }
}

private fun dpToPx(context: Context, dp: Float): Int =
    (dp * context.resources.displayMetrics.density).roundToInt()
