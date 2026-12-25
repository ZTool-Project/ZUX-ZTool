package com.qimian233.ztool.hook.modules.mobiledesktop

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Message
import android.os.SystemClock
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/**
 * Disables or customizes the auto-off countdown of nearby sharing in Super
 * Interconnect (FileUnion).
 */
@SuppressLint("PrivateApi")
class DisableNearbyShareAutoOffHook : AppHookModule(
    PreferenceKeys.DISABLE_NEARBY_SHARE_COUNTDOWN,
    ScopeKeys.MOBILE_DESKTOP
) {

    override fun handleLoadPackage(param: PackageLoadedParam) {
        try {
            val sendAtTimeMethod = Handler::class.java.getDeclaredMethod(
                "sendMessageAtTime",
                Message::class.java,
                Long::class.javaPrimitiveType
            )
            hookWithId(sendAtTimeMethod, "handler_send_message_at_time") { chain ->
                val msg = chain.args.getOrNull(0) as? Message
                val uptimeMillis = chain.args.getOrNull(1) as? Long
                if (msg != null && uptimeMillis != null && msg.what == MSG_AUTO_OFF && msg.callback == null) {
                    val handler = chain.thisObject as? Handler
                    if (handler?.looper?.thread?.name == HANDLER_THREAD_NAME) {
                        val now = SystemClock.uptimeMillis()
                        if (uptimeMillis - now > MIN_COUNTDOWN_DELAY_MS) {
                            val timeoutMinutes = readPref(PreferenceKeys.NEARBY_SHARE_AUTO_OFF_MINUTES)
                                .coerceAtLeast(0)
                            if (timeoutMinutes == 0) {
                                logger.debug("Blocked FileUnionSwitchManager auto-off message (what=$MSG_AUTO_OFF)")
                                return@hookWithId true
                            }
                            val newUptimeMillis = now + timeoutMinutes * MILLIS_PER_MINUTE
                            logger.debug("Rescheduled FileUnionSwitchManager auto-off to ${timeoutMinutes}min")
                            return@hookWithId chain.proceed(arrayOf<Any?>(msg, newUptimeMillis))
                        }
                    }
                }
                chain.proceed()
            }
            logger.info("Installed hook for $HANDLER_THREAD_NAME HandlerThread")
        } catch (t: Throwable) {
            logger.error("Failed to install FileUnionSwitchManager auto-off hook", t)
        }
    }

    private companion object {
        const val HANDLER_THREAD_NAME = "FileUnionSwitchManager"
        const val MSG_AUTO_OFF = 1
        // Skip immediate messages (delay == 0) so only delayed countdown scheduling is intercepted
        const val MIN_COUNTDOWN_DELAY_MS = 1_000L
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
