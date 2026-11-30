package com.qimian233.ztool.hook.modules.ota

import android.app.Activity
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Adjusts changelog TextView line spacing in Lenovo OTA's new-version and update-log screens.
 */
class OtaChangelogLineSpacingHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.OTA_CHANGELOG_LINE_SPACING.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.OTA.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        hookLogActivity(classLoader)
        hookNewVersionFragment(classLoader)
    }

    private fun hookLogActivity(classLoader: ClassLoader) {
        try {
            val activityClass = classLoader.loadClass(LOG_ACTIVITY_CLASS)
            val onCreate = findMethod(activityClass, "onCreate", Bundle::class.java)
            hookWithId(onCreate, "ota_log_activity_line_spacing") { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                try {
                    val activity = chain.thisObject as? Activity ?: return@hookWithId result
                    val textView = resolveTextView(
                        target = activity,
                        hostClass = activityClass,
                        fieldName = "currentVersionContent"
                    ) ?: run {
                        val id = activity.resources.getIdentifier(
                            "current_version_content_log",
                            "id",
                            activity.packageName
                        )
                        if (id != 0) activity.findViewById<TextView>(id) else null
                    }
                    if (textView != null) {
                        applyLineSpacing(textView, readExtraDp())
                    }
                } catch (t: Throwable) {
                    logger.error("Failed to apply line spacing in LogActivity", t)
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook LogActivity.onCreate", t)
        }
    }

    private fun hookNewVersionFragment(classLoader: ClassLoader) {
        try {
            val fragmentClass = classLoader.loadClass(NEW_VERSION_FRAG_CLASS)
            val onCreateView = findMethod(
                fragmentClass,
                "onCreateView",
                LayoutInflater::class.java,
                ViewGroup::class.java,
                Bundle::class.java
            )
            hookWithId(onCreateView, "ota_new_version_frag_line_spacing") { chain ->
                val result = chain.proceed()
                if (!isEnabled()) return@hookWithId result
                try {
                    val rootView = result as? View
                    val textView = resolveTextView(
                        target = chain.thisObject,
                        hostClass = fragmentClass,
                        fieldName = "mNewVersionContent"
                    ) ?: rootView?.let { root ->
                        val id = root.resources.getIdentifier(
                            "text_new_version_content",
                            "id",
                            root.context.packageName
                        )
                        if (id != 0) root.findViewById<TextView>(id) else null
                    }
                    if (textView != null) {
                        applyLineSpacing(textView, readExtraDp())
                    }
                } catch (t: Throwable) {
                    logger.error("Failed to apply line spacing in FragNewVersionFound", t)
                }
                result
            }
        } catch (t: Throwable) {
            logger.error("Failed to hook FragNewVersionFound.onCreateView", t)
        }
    }

    private fun resolveTextView(
        target: Any?,
        hostClass: Class<*>,
        fieldName: String
    ): TextView? {
        if (target == null) return null
        return runCatching {
            findField(hostClass, fieldName).get(target) as? TextView
        }.getOrNull()
    }

    private fun readExtraDp(): Int = try {
        remotePreferences.getInt(
            PreferenceKeys.OTA_CHANGELOG_LINE_SPACING_DP.name,
            PreferenceKeys.OTA_CHANGELOG_LINE_SPACING_DP.default
        ).coerceIn(MIN_DP, MAX_DP)
    } catch (_: Throwable) {
        PreferenceKeys.OTA_CHANGELOG_LINE_SPACING_DP.default
    }

    private fun applyLineSpacing(textView: TextView, extraDp: Int) {
        val extraPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            extraDp.toFloat(),
            textView.resources.displayMetrics
        )
        // Keep multiplier at 1.0f so ImageSpan lines in rich-text logs do not explode vertically
        textView.setLineSpacing(extraPx, 1.0f)
    }

    companion object {
        private const val LOG_ACTIVITY_CLASS = "com.lenovo.row.ota.core.d.ui.LogActivity"
        private const val NEW_VERSION_FRAG_CLASS = "com.lenovo.row.ota.core.d.ui.FragNewVersionFound"
        private const val MIN_DP = -4
        private const val MAX_DP = 16
    }
}
