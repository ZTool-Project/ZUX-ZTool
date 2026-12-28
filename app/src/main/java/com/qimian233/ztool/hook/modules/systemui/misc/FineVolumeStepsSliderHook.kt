package com.qimian233.ztool.hook.modules.systemui.misc

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.util.AttributeSet
import android.widget.SeekBar
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * SystemUI companion of `FineVolumeSteps`: updates `mMediaVolumeSlider` max to
 * `getStreamMaxVolume(STREAM_MUSIC) * 10000` so the slider maps 1:1 to raised steps.
 */
// See docs/research/fine_volume_steps_and_hbm.md
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
class FineVolumeStepsSliderHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.FINE_VOLUME_STEPS.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.SYSTEM_UI.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        try {
            val sliderClass = classLoader.loadClass("com.android.systemui.settings.ToggleSliderView")
            val ctor = sliderClass.getDeclaredConstructor(
                Context::class.java, AttributeSet::class.java, Int::class.javaPrimitiveType
            )
            hookWithId(ctor, "fine_volume_steps_slider_ctor") { chain ->
                chain.proceed()
                try {
                    realignSliderMax(chain.thisObject)
                } catch (t: Throwable) {
                    logger.error("Failed to realign volume slider max", t)
                }
                null
            }
            logger.info("Fine volume steps slider hook installed")
        } catch (t: Throwable) {
            logger.error("Failed to hook ToggleSliderView constructor", t)
        }
    }

    /**
     * Sets max = streamMax * 10000 and re-applies the current volume, so the
     * slider spans the full fine-grained range instead of topping out at the
     * stock 15-step maximum.
     */
    private fun realignSliderMax(sliderView: Any) {
        val sliderField = findField(sliderView.javaClass, "mMediaVolumeSlider")
        sliderField.isAccessible = true
        val slider = sliderField.get(sliderView) as? SeekBar ?: return
        val context = (sliderView as? android.view.View)?.context ?: return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return

        val streamMax = try {
            am.getStreamMaxVolume(STREAM_MUSIC)
        } catch (_: Throwable) {
            -1
        }
        // A binder failure must not leave the slider at 0 max; skip instead.
        if (streamMax <= 0) {
            logger.warn("fine volume steps: stream max unavailable, slider left stock")
            return
        }
        val rawMax = streamMax * RAW_UNITS_PER_STEP
        if (slider.max == rawMax) return
        slider.max = rawMax
        slider.progress = am.getStreamVolume(STREAM_MUSIC) * RAW_UNITS_PER_STEP
        logger.info(
            "fine volume steps: slider max ${slider.max} -> $rawMax (streamMax=$streamMax)"
        )
    }

    companion object {

        /** android.media.AudioManager.STREAM_MUSIC */
        private const val STREAM_MUSIC = 3

        /** Stock ToggleSliderView raw units per volume step (progress = level * 10000). */
        private const val RAW_UNITS_PER_STEP = 10_000
    }
}
