package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.content.res.Configuration
import android.content.res.Resources
import android.view.ViewGroup
import android.widget.ProgressBar
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface

/** Forces SystemUI split-shade in portrait and optionally overrides portrait QS tile columns. */
class PortraitSplitShadeHook : AppHookModule() {

    companion object {
        private const val RES_NAME_SPLIT_SHADE = "config_use_split_notification_shade"
        private const val RES_NAME_NUM_COLUMNS = "quick_settings_num_columns"
        private const val RES_NAME_MAX_TILES = "quick_qs_panel_max_tiles"
        private const val HOOK_ID_SPLIT_SHADE = "portrait_split_shade_res_bool"
        private const val HOOK_ID_TILE_COLUMNS = "portrait_split_shade_res_int"
        private const val HOOK_ID_SLIDER_WIDTH = "portrait_split_shade_slider_width"
        private const val TOGGLE_SLIDER_VIEW_CLASS = "com.android.systemui.settings.ToggleSliderView"
        private const val HORIZONTAL_SLIDER_TYPE = 2
        private const val MIN_TILE_COLUMNS = 2
        private const val MAX_TILE_COLUMNS = 8
    }

    @Volatile
    private var cachedSplitShadeResId = 0

    @Volatile
    private var cachedNumColumnsResId = 0

    @Volatile
    private var cachedMaxTilesResId = 0

    @Volatile
    private var cachedNativeNumColumns = 0

    private val isReadingNative = ThreadLocal.withInitial { false }

    override fun getModuleName(): String = PreferenceKeys.PORTRAIT_SPLIT_SHADE.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    @SuppressLint("DiscouragedApi")
    override fun handleLoadPackage(param: XposedModuleInterface.PackageLoadedParam) {
        if (remotePreferences.getBoolean(
                PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT.name,
                PreferenceKeys.EXPAND_QS_PANEL_PORTRAIT.default
            )
        ) {
            logger.warn("PortraitSplitShadeHook takes precedence over expand_qs_panel_portrait")
        }

        val getBooleanMethod = findMethod(
            Resources::class.java,
            "getBoolean",
            Int::class.javaPrimitiveType
        )

        hookWithId(getBooleanMethod, HOOK_ID_SPLIT_SHADE) { chain ->
            val id = chain.args[0] as Int
            var targetId = cachedSplitShadeResId
            val res = chain.thisObject as? Resources
            if (targetId == 0 && (id ushr 24) != 0x01 && res != null) {
                val resolved = res.getIdentifier(
                    RES_NAME_SPLIT_SHADE,
                    "bool",
                    ScopeKeys.SYSTEM_UI.packageName
                )
                if (resolved != 0) {
                    cachedSplitShadeResId = resolved
                    targetId = resolved
                    logger.info("Resolved $RES_NAME_SPLIT_SHADE = 0x${resolved.toString(16)}")
                }
            }

            if (targetId != 0 && id == targetId && res != null) {
                val matchesPackage = runCatching {
                    res.getResourcePackageName(id) == ScopeKeys.SYSTEM_UI.packageName
                }.getOrDefault(false)
                if (matchesPackage) {
                    logger.trace("Overriding $RES_NAME_SPLIT_SHADE -> true")
                    return@hookWithId true
                }
            }

            chain.proceed()
        }

        logger.info("PortraitSplitShadeHook installed")

        hookHorizontalSliderWidth(param.defaultClassLoader)

        val customColumnsEnabled = remotePreferences.getBoolean(
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS.name,
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_CUSTOM_COLUMNS.default
        )
        if (!customColumnsEnabled) return

        val customColumns = remotePreferences.getInt(
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS.name,
            PreferenceKeys.PORTRAIT_SPLIT_SHADE_TILE_COLUMNS.default
        ).coerceIn(MIN_TILE_COLUMNS, MAX_TILE_COLUMNS)

        val getIntegerMethod = findMethod(
            Resources::class.java,
            "getInteger",
            Int::class.javaPrimitiveType
        )

        hookWithId(getIntegerMethod, HOOK_ID_TILE_COLUMNS) { chain ->
            val id = chain.args[0] as Int
            var numColsId = cachedNumColumnsResId
            var maxTilesId = cachedMaxTilesResId
            val res = chain.thisObject as? Resources
            if ((numColsId == 0 || maxTilesId == 0) && (id ushr 24) != 0x01 && res != null) {
                if (numColsId == 0) {
                    val resolved = res.getIdentifier(
                        RES_NAME_NUM_COLUMNS,
                        "integer",
                        ScopeKeys.SYSTEM_UI.packageName
                    )
                    if (resolved != 0) {
                        cachedNumColumnsResId = resolved
                        numColsId = resolved
                    }
                }
                if (maxTilesId == 0) {
                    val resolved = res.getIdentifier(
                        RES_NAME_MAX_TILES,
                        "integer",
                        ScopeKeys.SYSTEM_UI.packageName
                    )
                    if (resolved != 0) {
                        cachedMaxTilesResId = resolved
                        maxTilesId = resolved
                    }
                }
            }

            if (id != numColsId && id != maxTilesId) {
                return@hookWithId chain.proceed()
            }
            if (isReadingNative.get() == true || res == null) {
                return@hookWithId chain.proceed()
            }
            val matchesPackage = runCatching {
                res.getResourcePackageName(id) == ScopeKeys.SYSTEM_UI.packageName
            }.getOrDefault(false)
            if (!matchesPackage || res.configuration.orientation != Configuration.ORIENTATION_PORTRAIT) {
                return@hookWithId chain.proceed()
            }

            if (id == numColsId) {
                if (cachedNativeNumColumns == 0) {
                    cachedNativeNumColumns = chain.proceed() as Int
                }
                return@hookWithId customColumns
            }

            // Scale quick_qs_panel_max_tiles proportionally to keep the native row count in portrait.
            val nativeMaxTiles = chain.proceed() as Int
            if (cachedNativeNumColumns == 0 && numColsId != 0) {
                isReadingNative.set(true)
                try {
                    cachedNativeNumColumns = res.getInteger(numColsId)
                } finally {
                    isReadingNative.set(false)
                }
            }
            val nativeRows = if (cachedNativeNumColumns > 0) {
                (nativeMaxTiles / cachedNativeNumColumns).coerceAtLeast(1)
            } else {
                2
            }
            customColumns * nativeRows
        }

        logger.info("PortraitSplitShadeHook: portrait custom columns enabled ($customColumns)")
    }

    private fun hookHorizontalSliderWidth(classLoader: ClassLoader) {
        runCatching {
            val toggleSliderClass = classLoader.loadClass(TOGGLE_SLIDER_VIEW_CLASS)
            val fromTypeField = findField(toggleSliderClass, "mFromType")
            val refreshSeekBarMethod = findMethod(
                toggleSliderClass,
                "refreshSeekBar",
                ProgressBar::class.java
            )
            hookWithId(refreshSeekBarMethod, HOOK_ID_SLIDER_WIDTH) { chain ->
                val result = chain.proceed()
                val sliderView = chain.thisObject
                val progressBar = chain.args[0] as? ProgressBar ?: return@hookWithId result
                if (fromTypeField.getInt(sliderView) == HORIZONTAL_SLIDER_TYPE) {
                    val lp = progressBar.layoutParams
                    if (lp != null && lp.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                        lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                        progressBar.layoutParams = lp
                    }
                }
                result
            }
            logger.info("PortraitSplitShadeHook: hooked ToggleSliderView.refreshSeekBar for MATCH_PARENT width")
        }.onFailure {
            logger.warn("PortraitSplitShadeHook: failed to hook ToggleSliderView.refreshSeekBar: ${it.message}")
        }
    }
}
