package com.qimian233.ztool.hook.modules.systemframework.input

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.net.Uri
import android.os.Binder
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.hook.base.SystemHookModule
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import java.lang.reflect.Field
import java.lang.reflect.Method

// See docs/research/lenovo_keyboard_input_pipeline_audit.md.

/**
 * Prevents system policies from suppressing the on-screen soft keyboard when physical,
 * virtual HID, stylus Freewrite, or accessibility remote-control keyboards are active.
 */
@SuppressLint("PrivateApi")
class DisableSoftKeyboardSuppressionHook :
    SystemHookModule(PreferenceKeys.DISABLE_SOFT_KEYBOARD_SUPPRESSION) {

    @Volatile
    private var active: Boolean = true

    @Volatile
    private var systemContext: Context? = null

    @Volatile
    private var observerRegistered: Boolean = false

    @Volatile
    private var changedSettingByHook: Boolean = false

    private val observerLock = Any()
    private var immsContextField: Field? = null
    private var getSecureIntForUserMethod: Method? = null
    private var putSecureIntForUserMethod: Method? = null
    private var registerObserverAsUserMethod: Method? = null
    private var settingObserver: ContentObserver? = null
    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun handleSystemServerStarting(param: SystemServerStartingParam) {
        active = isEnabled()
        resolveSettingsMethods()
        registerPreferenceObserver()

        val classLoader = param.classLoader
        installImmsHooks(classLoader)
        installKeyboardPolicyHooks(classLoader)
        installAccessibilityHooks(classLoader)
        installImeVisibilityPolicyHooks(classLoader)
        installFreewriteBlockQwerHook(classLoader)
    }

    private fun resolveSettingsMethods() {
        getSecureIntForUserMethod = runCatching {
            findMethod(
                Settings.Secure::class.java,
                "getIntForUser",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
        }.getOrNull()

        putSecureIntForUserMethod = runCatching {
            findMethod(
                Settings.Secure::class.java,
                "putIntForUser",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
        }.getOrNull()

        registerObserverAsUserMethod = runCatching {
            findMethod(
                ContentResolver::class.java,
                "registerContentObserver",
                Uri::class.java,
                Boolean::class.javaPrimitiveType,
                ContentObserver::class.java,
                Int::class.javaPrimitiveType
            )
        }.getOrNull()
    }

    private fun registerPreferenceObserver() {
        try {
            val prefs = remotePreferences
            val keyName = PreferenceKeys.DISABLE_SOFT_KEYBOARD_SUPPRESSION.name
            val defaultVal = PreferenceKeys.DISABLE_SOFT_KEYBOARD_SUPPRESSION.default
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
                if (key == null || key == keyName) {
                    val nowActive = runCatching {
                        sharedPrefs.getBoolean(keyName, defaultVal)
                    }.getOrDefault(active)
                    val previous = active
                    active = nowActive
                    val ctx = systemContext ?: return@OnSharedPreferenceChangeListener
                    if (!previous && nowActive) {
                        ensureSettingObserverAndEnforce(ctx)
                    } else if (previous && !nowActive && changedSettingByHook) {
                        changedSettingByHook = false
                        writeShowImeWithHardKeyboard(ctx, 0)
                    }
                }
            }
            prefListener = listener
            prefs.registerOnSharedPreferenceChangeListener(listener)
        } catch (_: Throwable) {}
    }

    private fun installImmsHooks(classLoader: ClassLoader) {
        try {
            val immsClass = classLoader.loadClass(
                "com.android.server.inputmethod.InputMethodManagerService"
            )
            immsContextField = runCatching { findField(immsClass, "mContext") }.getOrNull()

            val systemRunningMethod = findMethod(immsClass, "systemRunning")
            hookWithId(systemRunningMethod, "disable_soft_kbd_suppression_imms_ready") { chain ->
                val result = chain.proceed()
                captureContextFromImms(chain.thisObject)?.let { ctx ->
                    if (active) {
                        ensureSettingObserverAndEnforce(ctx)
                    }
                }
                result
            }

            runCatching {
                findMethod(immsClass, "shouldForcedShowKeyboard")
            }.onSuccess { forcedShowMethod ->
                hookWithId(forcedShowMethod, "disable_soft_kbd_suppression_forced_show") { chain ->
                    if (!active) return@hookWithId chain.proceed()
                    if (!observerRegistered) {
                        captureContextFromImms(chain.thisObject)?.let { ctx ->
                            ensureSettingObserverAndEnforce(ctx)
                        }
                    }
                    true
                }
            }

            logger.info("Installed IMMS soft keyboard suppression guards")
        } catch (t: Throwable) {
            logger.error("Failed to install IMMS soft keyboard suppression guards", t)
        }
    }

    private fun installKeyboardPolicyHooks(classLoader: ClassLoader) {
        val policyClass = try {
            classLoader.loadClass(
                "com.zui.server.input.keyboard.key.policy.KeyboardZuiKeyInputPolicy"
            )
        } catch (_: ClassNotFoundException) {
            logger.warn("KeyboardZuiKeyInputPolicy absent on this firmware")
            return
        }

        try {
            val switchMethod = findMethod(
                policyClass,
                "switchShowImeWithKeyboard",
                Boolean::class.javaPrimitiveType
            )
            hookWithId(switchMethod, "disable_soft_kbd_suppression_zui_switch") { chain ->
                if (!active) return@hookWithId chain.proceed()
                val enableArg = chain.args.getOrNull(0) as? Boolean ?: false
                if (enableArg) chain.proceed() else null
            }
            logger.info("Installed KeyboardZuiKeyInputPolicy soft keyboard guard")
        } catch (t: Throwable) {
            logger.error("Failed to hook KeyboardZuiKeyInputPolicy.switchShowImeWithKeyboard", t)
        }
    }

    private fun installAccessibilityHooks(classLoader: ClassLoader) {
        try {
            val userStateClass = classLoader.loadClass(
                "com.android.server.accessibility.AccessibilityUserState"
            )
            val setModeMethod = findMethod(
                userStateClass,
                "setSoftKeyboardModeLocked",
                Int::class.javaPrimitiveType,
                ComponentName::class.java
            )
            hookWithId(setModeMethod, "disable_soft_kbd_suppression_a11y_mode") { chain ->
                val mode = chain.args.getOrNull(0) as? Int
                if (active && mode == AccessibilityService.SHOW_MODE_HIDDEN) {
                    false
                } else {
                    chain.proceed()
                }
            }
        } catch (t: Throwable) {
            logger.warn("AccessibilityUserState soft keyboard hook skipped: ${t.message}")
        }
    }

    private fun installImeVisibilityPolicyHooks(classLoader: ClassLoader) {
        try {
            val policyClass = classLoader.loadClass(
                "com.android.server.inputmethod.ImeVisibilityStateComputer\$ImeVisibilityPolicy"
            )
            val setA11yMethod = findMethod(
                policyClass,
                "setA11yRequestNoSoftKeyboard",
                Int::class.javaPrimitiveType
            )
            hookWithId(setA11yMethod, "disable_soft_kbd_suppression_ime_vis_a11y") { chain ->
                val mode = chain.args.getOrNull(0) as? Int ?: 0
                if (active && (mode and 3) == AccessibilityService.SHOW_MODE_HIDDEN) {
                    chain.proceed(arrayOf<Any?>(AccessibilityService.SHOW_MODE_AUTO))
                } else {
                    chain.proceed()
                }
            }
        } catch (t: Throwable) {
            logger.warn("ImeVisibilityPolicy soft keyboard hook skipped: ${t.message}")
        }
    }

    private fun installFreewriteBlockQwerHook(classLoader: ClassLoader) {
        val hwClass = try {
            classLoader.loadClass("com.zui.server.input.handwriting.ZuiHandWritingService")
        } catch (_: ClassNotFoundException) {
            return
        }

        runCatching {
            val isBlockQwerMethod = findMethod(hwClass, "isBlockQWER", String::class.java)
            hookWithId(isBlockQwerMethod, "disable_soft_kbd_suppression_block_qwer") { chain ->
                if (active) false else chain.proceed()
            }
        }.onFailure { t ->
            logger.warn("ZuiHandWritingService.isBlockQWER hook skipped: ${t.message}")
        }
    }

    private fun captureContextFromImms(imms: Any?): Context? {
        systemContext?.let { return it }
        if (imms == null) return null
        val ctx = runCatching { immsContextField?.get(imms) as? Context }.getOrNull() ?: return null
        systemContext = ctx
        return ctx
    }

    private fun ensureSettingObserverAndEnforce(context: Context) {
        if (!observerRegistered) {
            synchronized(observerLock) {
                if (!observerRegistered) {
                    registerSettingObserverLocked(context)
                }
            }
        }
        enforceShowImeWithHardKeyboard(context)
    }

    private fun registerSettingObserverLocked(context: Context) {
        val uri = Settings.Secure.getUriFor(SHOW_IME_WITH_HARD_KEYBOARD) ?: return
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean, changedUri: Uri?) {
                if (active) {
                    enforceShowImeWithHardKeyboard(context)
                }
            }
        }
        val token = Binder.clearCallingIdentity()
        try {
            val resolver = context.contentResolver
            val registerAsUser = registerObserverAsUserMethod
            if (registerAsUser != null) {
                // -1 is UserHandle.USER_ALL so profile and user switches stay covered.
                registerAsUser.invoke(resolver, uri, false, observer, -1)
            } else {
                resolver.registerContentObserver(uri, false, observer)
            }
            settingObserver = observer
            observerRegistered = true
        } catch (t: Throwable) {
            logger.warn("Failed to register show_ime_with_hard_keyboard observer: ${t.message}")
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    private fun enforceShowImeWithHardKeyboard(context: Context) {
        if (!active) return
        val current = readShowImeWithHardKeyboard(context)
        if (current != 1) {
            if (writeShowImeWithHardKeyboard(context, 1)) {
                changedSettingByHook = true
            }
        }
    }

    private fun readShowImeWithHardKeyboard(context: Context): Int {
        val token = Binder.clearCallingIdentity()
        return try {
            val resolver = context.contentResolver
            val getForUser = getSecureIntForUserMethod
            if (getForUser != null) {
                (getForUser.invoke(
                    null,
                    resolver,
                    SHOW_IME_WITH_HARD_KEYBOARD,
                    0,
                    USER_CURRENT
                ) as? Int) ?: 0
            } else {
                Settings.Secure.getInt(resolver, SHOW_IME_WITH_HARD_KEYBOARD, 0)
            }
        } catch (_: Throwable) {
            0
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    private fun writeShowImeWithHardKeyboard(context: Context, value: Int): Boolean {
        val token = Binder.clearCallingIdentity()
        return try {
            val resolver = context.contentResolver
            val putForUser = putSecureIntForUserMethod
            if (putForUser != null) {
                (putForUser.invoke(
                    null,
                    resolver,
                    SHOW_IME_WITH_HARD_KEYBOARD,
                    value,
                    USER_CURRENT
                ) as? Boolean) ?: false
            } else {
                Settings.Secure.putInt(resolver, SHOW_IME_WITH_HARD_KEYBOARD, value)
            }
        } catch (_: Throwable) {
            false
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    private companion object {
        const val SHOW_IME_WITH_HARD_KEYBOARD = "show_ime_with_hard_keyboard"
        // Hidden UserHandle.USER_CURRENT constant across Android versions.
        const val USER_CURRENT = -2
    }
}
