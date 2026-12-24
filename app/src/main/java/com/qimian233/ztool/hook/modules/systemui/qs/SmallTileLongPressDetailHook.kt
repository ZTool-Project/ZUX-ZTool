package com.qimian233.ztool.hook.modules.systemui.qs

import android.annotation.SuppressLint
import android.graphics.Rect
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.WeakHashMap

/** Routes long-press on a small QS tile's icon frame to its native detail panel. */
@SuppressLint("DiscouragedPrivateApi", "PrivateApi")
class SmallTileLongPressDetailHook : AppHookModule(
    PreferenceKeys.SMALL_TILE_LONG_PRESS_DETAIL,
    ScopeKeys.SYSTEM_UI
) {
    private val tileStates = WeakHashMap<View, TileState>()
    private val hitRect = Rect()

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val customTileClass = try {
            classLoader.loadClass(CUSTOM_QS_TILE_VIEW_CLASS)
        } catch (t: Throwable) {
            logger.error("Failed to load $CUSTOM_QS_TILE_VIEW_CLASS", t)
            return
        }
        val qsTileViewClass = try {
            classLoader.loadClass(QS_TILE_VIEW_CLASS)
        } catch (t: Throwable) {
            logger.error("Failed to load $QS_TILE_VIEW_CLASS", t)
            return
        }
        val stateClass = try {
            classLoader.loadClass(QS_TILE_STATE_CLASS)
        } catch (t: Throwable) {
            logger.error("Failed to load $QS_TILE_STATE_CLASS", t)
            return
        }
        val customizeTileClass = runCatching {
            classLoader.loadClass(CUSTOMIZE_TILE_VIEW_CLASS)
        }.getOrNull()

        val iconFrameField = runCatching {
            findField(customTileClass, ICON_FRAME_FIELD)
        }.getOrNull()
        val labelContainerField = runCatching {
            findField(customTileClass, LABEL_CONTAINER_FIELD)
        }.getOrNull()

        hookTileInit(customTileClass, customizeTileClass, labelContainerField)
        hookHandleStateChanged(customTileClass, customizeTileClass, stateClass)
        hookTileTouchEvent(qsTileViewClass, customTileClass, customizeTileClass, iconFrameField)
        logger.info("SmallTileLongPressDetailHook installed")
    }

    private fun hookTileInit(
        customTileClass: Class<*>,
        customizeTileClass: Class<*>?,
        labelContainerField: Field?
    ) {
        try {
            val initMethod: Method = customTileClass.getDeclaredMethod(
                "init",
                View.OnClickListener::class.java,
                View.OnLongClickListener::class.java,
                View.OnClickListener::class.java
            )
            // Run before ControlCenterLongPressHook (PRIORITY_DEFAULT) so its wrapper
            // captures our routed listener instead of overwriting it.
            hookWithId(
                initMethod,
                HOOK_ID_INIT,
                XposedInterface.PRIORITY_HIGHEST
            ) { chain ->
                val view = chain.thisObject as? View
                    ?: return@hookWithId chain.proceed()
                if (!isTargetSmallTile(view, customTileClass, customizeTileClass)) {
                    return@hookWithId chain.proceed()
                }
                val originalLongClick = chain.args[1] as? View.OnLongClickListener
                val secondaryClick = chain.args[2] as? View.OnClickListener
                    ?: return@hookWithId chain.proceed()
                val wrappedLongClick = View.OnLongClickListener { v ->
                    val state = tileStates[v]
                    if (state != null && state.downOnIconFrame && state.isDualTarget) {
                        logger.debug("small tile: iconFrame long press -> opening detail panel")
                        // CustomQSTileViewImpl disables view-level haptics; ignore only the view flag.
                        v.performHapticFeedback(
                            HapticFeedbackConstants.LONG_PRESS,
                            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                        )
                        val target = runCatching {
                            labelContainerField?.get(v) as? View
                        }.getOrNull() ?: v
                        secondaryClick.onClick(target)
                        true
                    } else {
                        originalLongClick?.onLongClick(v) ?: false
                    }
                }
                chain.proceed(arrayOf(chain.args[0], wrappedLongClick, chain.args[2]))
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook $CUSTOM_QS_TILE_VIEW_CLASS.init", t)
        }
    }

    private fun hookHandleStateChanged(
        customTileClass: Class<*>,
        customizeTileClass: Class<*>?,
        stateClass: Class<*>
    ) {
        try {
            val dualTargetField = findField(stateClass, STATE_DUAL_TARGET_FIELD)
            val tileStateField = findField(stateClass, STATE_VALUE_FIELD)
            val handleStateChanged = findMethod(customTileClass, "handleStateChanged", stateClass)
            hookWithId(handleStateChanged, HOOK_ID_STATE_CHANGED) { chain ->
                val result = chain.proceed()
                val view = chain.thisObject as? View ?: return@hookWithId result
                if (!isTargetSmallTile(view, customTileClass, customizeTileClass)) {
                    return@hookWithId result
                }
                val qsState = chain.args[0] ?: return@hookWithId result
                try {
                    val dualTarget = dualTargetField.getBoolean(qsState)
                    val tileStateVal = tileStateField.getInt(qsState)
                    val eligible = dualTarget && tileStateVal != 0
                    obtainState(view).isDualTarget = eligible
                    if (eligible && !view.isLongClickable) {
                        view.isLongClickable = true
                    }
                } catch (t: Throwable) {
                    logger.warn("small tile: failed to read QSTile.State: ${t.message}")
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook handleStateChanged on $CUSTOM_QS_TILE_VIEW_CLASS", t)
        }
    }

    private fun hookTileTouchEvent(
        qsTileViewClass: Class<*>,
        customTileClass: Class<*>,
        customizeTileClass: Class<*>?,
        iconFrameField: Field?
    ) {
        try {
            val onTouchEvent = qsTileViewClass.getDeclaredMethod(
                "onTouchEvent",
                MotionEvent::class.java
            )
            hookWithId(onTouchEvent, HOOK_ID_TOUCH_EVENT) { chain ->
                val view = chain.thisObject as? View
                    ?: return@hookWithId chain.proceed()
                if (!isTargetSmallTile(view, customTileClass, customizeTileClass)) {
                    return@hookWithId chain.proceed()
                }
                val event = chain.args[0] as? MotionEvent
                    ?: return@hookWithId chain.proceed()
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    val iconFrame = resolveIconFrame(view, iconFrameField)
                    obtainState(view).downOnIconFrame =
                        iconFrame != null && isPointInsideChild(iconFrame, event.x, event.y)
                }
                val result = chain.proceed()
                if (event.actionMasked == MotionEvent.ACTION_UP ||
                    event.actionMasked == MotionEvent.ACTION_CANCEL
                ) {
                    tileStates[view]?.downOnIconFrame = false
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook $QS_TILE_VIEW_CLASS.onTouchEvent", t)
        }
    }

    private fun isTargetSmallTile(
        view: View,
        customTileClass: Class<*>,
        customizeTileClass: Class<*>?
    ): Boolean {
        if (!customTileClass.isInstance(view)) return false
        if (customizeTileClass != null && customizeTileClass.isInstance(view)) return false
        return true
    }

    private fun resolveIconFrame(tileView: View, iconFrameField: Field?): View? {
        val fromField = runCatching { iconFrameField?.get(tileView) as? View }.getOrNull()
        if (fromField != null) return fromField
        val group = tileView as? ViewGroup ?: return null
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is FrameLayout) return child
        }
        return null
    }

    private fun isPointInsideChild(child: View, x: Float, y: Float): Boolean {
        if (child.visibility != View.VISIBLE || child.width <= 0 || child.height <= 0) {
            return false
        }
        child.getHitRect(hitRect)
        return hitRect.contains(x.toInt(), y.toInt())
    }

    private fun obtainState(view: View): TileState =
        tileStates[view] ?: TileState().also { tileStates[view] = it }

    private class TileState {
        var isDualTarget: Boolean = false
        var downOnIconFrame: Boolean = false
    }

    private companion object {
        const val QS_TILE_VIEW_CLASS = "com.android.systemui.qs.tileimpl.QSTileViewImpl"
        const val CUSTOM_QS_TILE_VIEW_CLASS =
            "com.android.systemui.qs.tileimpl.CustomQSTileViewImpl"
        const val CUSTOMIZE_TILE_VIEW_CLASS =
            "com.android.systemui.qs.customize.CustomizeTileView"
        const val QS_TILE_STATE_CLASS = $$"com.android.systemui.plugins.qs.QSTile$State"
        const val ICON_FRAME_FIELD = "iconFrame"
        const val LABEL_CONTAINER_FIELD = "labelContainer"
        const val STATE_DUAL_TARGET_FIELD = "dualTarget"
        const val STATE_VALUE_FIELD = "state"
        const val HOOK_ID_INIT = "small_tile_long_press_detail_init"
        const val HOOK_ID_STATE_CHANGED = "small_tile_long_press_detail_state"
        const val HOOK_ID_TOUCH_EVENT = "small_tile_long_press_detail_touch"
    }
}
