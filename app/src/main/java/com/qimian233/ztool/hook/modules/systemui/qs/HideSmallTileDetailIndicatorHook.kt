package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.view.View
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method

/** Hides the small-tile label detail indicator (`tile_label_custom_detail_indicator`). */
@SuppressLint("DiscouragedPrivateApi", "PrivateApi")
class HideSmallTileDetailIndicatorHook : AppHookModule(
    PreferenceKeys.HIDE_SMALL_TILE_DETAIL_INDICATOR,
    ScopeKeys.SYSTEM_UI
) {
    @Volatile
    private var cachedIndicatorResId: Int = RES_ID_UNRESOLVED

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val stateClass = try {
            classLoader.loadClass(QS_TILE_STATE_CLASS)
        } catch (_: Throwable) {
            logger.warn("QSTile.State not found; small-tile detail indicator hook skipped")
            return
        }

        try {
            val customTileClass = classLoader.loadClass(CUSTOM_QS_TILE_VIEW_CLASS)
            val indicatorField = runCatching {
                findField(customTileClass, LABEL_DETAIL_INDICATOR_FIELD)
            }.getOrNull()
            val method: Method = customTileClass.getDeclaredMethod(
                "loadSideViewDrawableIfNecessary",
                stateClass
            )
            // CustomQSTileViewImpl re-shows labelDetailIndicatorView on every dual-target bind;
            // forcing GONE afterwards keeps CustomQSTileLabelRelativeLayout at full label width.
            hookWithId(method, HOOK_ID_LOAD_SIDE_VIEW) { chain ->
                val result = chain.proceed()
                hideIndicator(chain.thisObject, indicatorField)
                result
            }
            logger.info("HideSmallTileDetailIndicatorHook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook loadSideViewDrawableIfNecessary on $CUSTOM_QS_TILE_VIEW_CLASS", t)
        }
    }

    private fun hideIndicator(tileView: Any, indicatorField: Field?) {
        try {
            val indicator = (indicatorField?.get(tileView) as? View)
                ?: (tileView as? View)?.let(::findIndicatorById)
                ?: return
            if (indicator.visibility != View.GONE) {
                indicator.visibility = View.GONE
            }
            indicator.isClickable = false
            indicator.isFocusable = false
        } catch (_: Throwable) {
        }
    }

    private fun findIndicatorById(tileView: View): View? {
        var resId = cachedIndicatorResId
        if (resId == RES_ID_UNRESOLVED) {
            resId = tileView.resources.getIdentifier(
                INDICATOR_ID_NAME,
                "id",
                ScopeKeys.SYSTEM_UI.packageName
            )
            cachedIndicatorResId = resId
        }
        return if (resId != 0) tileView.findViewById(resId) else null
    }

    private companion object {
        const val LABEL_DETAIL_INDICATOR_FIELD = "labelDetailIndicatorView"
        const val INDICATOR_ID_NAME = "tile_label_custom_detail_indicator"
        const val HOOK_ID_LOAD_SIDE_VIEW = "hide_small_tile_detail_indicator"
        const val RES_ID_UNRESOLVED = -1
    }
}
