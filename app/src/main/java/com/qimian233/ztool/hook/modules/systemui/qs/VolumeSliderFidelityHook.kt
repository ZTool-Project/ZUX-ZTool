package com.qimian233.ztool.hook.modules.systemui.qs

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewParent
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field

/**
 * Cancels `SeekBarNps`'s no-op settle animator after `onTouchEvent` so rejected volume writes
 * snap back cleanly to the real stream level. Scoped to volume bars only.
 */
// See docs/research/systemui_hook_internals.md
@SuppressLint("PrivateApi")
class VolumeSliderFidelityHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.VOLUME_SLIDER_FIDELITY.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        try {
            val seekBarClass = classLoader.loadClass(SEEK_BAR_NPS_CLASS)
            val settleAnimator = seekBarClass.getDeclaredField(SETTLE_ANIMATOR_FIELD)
            settleAnimator.isAccessible = true

            val onTouchEvent = findMethod(seekBarClass, "onTouchEvent", MotionEvent::class.java)
            hookWithId(onTouchEvent, HOOK_ID) { chain ->
                val event = chain.args[0] as? MotionEvent
                val handled = chain.proceed()
                when (event?.action) {
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        try {
                            cancelSettleAnimation(chain.thisObject, settleAnimator)
                        } catch (t: Throwable) {
                            logger.warn("volume slider fidelity: cancel failed: ${t.message}")
                        }
                    }
                }
                handled
            }
            logger.info("Volume slider fidelity hook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook $SEEK_BAR_NPS_CLASS.onTouchEvent", t)
        }
    }

    /** Drops the pending settle animation so the caller's correction survives. */
    private fun cancelSettleAnimation(bar: Any?, field: Field) {
        if (!isVolumeSlider(bar)) return
        val animator = field.get(bar) as? ValueAnimator ?: return
        if (animator.isRunning) {
            animator.cancel()
        }
    }

    private fun isVolumeSlider(bar: Any?): Boolean {
        val view = bar as? View ?: return false
        if (view.tag == ControlCenterLongPressHook.VOLUME_PANEL_SLIDER_TAG) return true
        val host = toggleSliderHost(view) ?: return false
        return try {
            findField(host.javaClass, VOLUME_SLIDER_FIELD).get(host) === view
        } catch (_: Throwable) {
            false
        }
    }

    private fun toggleSliderHost(view: View): View? {
        var parent: ViewParent? = view.parent
        while (parent != null) {
            if (parent.javaClass.name == TOGGLE_SLIDER_VIEW_CLASS) return parent as? View
            parent = parent.parent
        }
        return null
    }

    private companion object {
        const val HOOK_ID = "volume_slider_fidelity_settle_anim"

        const val SEEK_BAR_NPS_CLASS = ControlCenterLongPressHook.SEEK_BAR_NPS_CLASS
        const val TOGGLE_SLIDER_VIEW_CLASS = ControlCenterLongPressHook.TOGGLE_SLIDER_VIEW_CLASS
        const val VOLUME_SLIDER_FIELD = ControlCenterLongPressHook.VOLUME_SLIDER_FIELD

        /**
         * `zui.widget.SeekBarNps` keeps its settle `ValueAnimator` in this
         * (obfuscated) field. If a future ZUI build renames it the hook fails to
         * install and is logged instead of breaking the slider.
         */
        const val SETTLE_ANIMATOR_FIELD = "h"
    }
}
