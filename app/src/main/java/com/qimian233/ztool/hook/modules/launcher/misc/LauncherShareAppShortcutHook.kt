package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.TextView
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.io.File
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Collections
import java.util.Locale
import java.util.WeakHashMap

/**
 * Test hook that adds an APK share shortcut to app icon long-press menus on
 * the launcher workspace, drawer, and taskbar.
 */
@SuppressLint("PrivateApi", "DiscouragedApi", "UseCompatLoadingForDrawables")
class LauncherShareAppShortcutHook : AppHookModule() {

    private data class ShareTarget(
        val packageName: String,
        val apkFile: File,
        val displayName: String
    )

    private data class FileProviderHandle(
        val method: Method,
        val contextIdx: Int,
        val authorityIdx: Int,
        val fileIdx: Int
    )

    private val shareTargets = Collections.synchronizedMap(WeakHashMap<Any, ShareTarget>())

    override fun getModuleName(): String = PreferenceKeys.TEST_HOOK.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val popupClass = classLoader.loadClass("com.android.launcher3.popup.PopupContainerWithArrow")
        val addAllShortcutsMethod = findMethod(
            popupClass,
            "addAllShortcuts",
            Int::class.javaPrimitiveType,
            List::class.java
        )
        val getItemInfoMethod = findMethod(popupClass, "getItemInfo")
        val getOriginalViewMethod = runCatching {
            findMethod(popupClass, "getOriginalView")
        }.getOrElse {
            findMethod(popupClass, "getOriginalIcon")
        }
        val activityContextField = findField(popupClass, "mActivityContext")

        val activityContextClass = classLoader.loadClass("com.android.launcher3.views.ActivityContext")
        val itemInfoClass = classLoader.loadClass("com.android.launcher3.model.data.ItemInfo")
        val itemInfoWithIconClass = classLoader.loadClass("com.android.launcher3.model.data.ItemInfoWithIcon")
        val itemTypeField = findField(itemInfoClass, "itemType")
        val userField = findField(itemInfoClass, "user")
        val titleField = findField(itemInfoClass, "title")
        val getTargetPackageMethod = findMethod(itemInfoClass, "getTargetPackage")

        val appPairIconClass = runCatching {
            classLoader.loadClass("com.android.launcher3.apppairs.AppPairIcon")
        }.getOrNull()
        val folderIconClass = runCatching {
            classLoader.loadClass("com.android.launcher3.folder.FolderIcon")
        }.getOrNull()

        val systemShortcutClass = classLoader.loadClass("com.android.launcher3.popup.SystemShortcut")
        val appInfoShortcutClass = classLoader.loadClass($$"com.android.launcher3.popup.SystemShortcut$AppInfo")
        val appInfoShortcutCtor = appInfoShortcutClass
            .getDeclaredConstructor(activityContextClass, itemInfoClass, View::class.java)
            .apply { isAccessible = true }
        val dismissTaskMenuViewMethod = findMethod(systemShortcutClass, "dismissTaskMenuView")
        val setIconAndContentDescMethod = findMethod(
            systemShortcutClass,
            "setIconAndContentDescriptionFor",
            ImageView::class.java
        )
        val setIconAndLabelMethod = findMethod(
            systemShortcutClass,
            "setIconAndLabelFor",
            View::class.java,
            TextView::class.java
        )
        val createA11yActionMethod = findMethod(
            appInfoShortcutClass,
            "createAccessibilityAction",
            Context::class.java
        )
        val onClickMethod = findMethod(appInfoShortcutClass, "onClick", View::class.java)
        val fileProviderHandle = resolveFileProviderHandle(classLoader)

        hookWithId(addAllShortcutsMethod, "launcher_share_app_add_all_shortcuts") { chain ->
            val popup = chain.thisObject as? View
            val rawList = chain.args[1] as? List<*>
            val deepShortcutCount = chain.args[0] as? Int ?: 0
            if (popup == null || rawList == null) {
                return@hookWithId chain.proceed()
            }

            val updatedArgs = try {
                val itemInfo = getItemInfoMethod.invoke(popup)
                val originalView = getOriginalViewMethod.invoke(popup) as? View
                val activityContext = activityContextField.get(popup)
                val alreadyInjected = rawList.any { it != null && shareTargets.containsKey(it) }
                val eligible = itemInfo != null &&
                    originalView != null &&
                    activityContext != null &&
                    !alreadyInjected &&
                    itemInfoWithIconClass.isInstance(itemInfo) &&
                    appPairIconClass?.isInstance(originalView) != true &&
                    folderIconClass?.isInstance(originalView) != true &&
                    run {
                        val itemType = itemTypeField.getInt(itemInfo)
                        itemType == ITEM_TYPE_APPLICATION || itemType == ITEM_TYPE_TASK
                    }

                if (!eligible) {
                    null
                } else {
                    val packageName = (getTargetPackageMethod.invoke(itemInfo) as? String)
                        ?.takeIf { it.isNotEmpty() }
                    val user = userField.get(itemInfo) as? UserHandle ?: Process.myUserHandle()
                    val shareTarget = packageName?.let {
                        resolveShareTarget(popup.context, itemInfo, it, user, titleField)
                    }
                    if (shareTarget == null) {
                        null
                    } else {
                        val shortcut = appInfoShortcutCtor.newInstance(
                            activityContext,
                            itemInfo,
                            originalView
                        )
                        shareTargets[shortcut] = shareTarget
                        val updatedList = ArrayList<Any?>(rawList.size + 1).apply {
                            addAll(rawList)
                            add(shortcut)
                        }
                        arrayOf(deepShortcutCount, updatedList)
                    }
                }
            } catch (t: Throwable) {
                logger.error("Failed to inject share shortcut", t)
                null
            }

            if (updatedArgs != null) {
                chain.proceed(updatedArgs)
            } else {
                chain.proceed()
            }
        }

        hookWithId(setIconAndContentDescMethod, "launcher_share_app_set_icon_desc") { chain ->
            val instance = chain.thisObject
            if (instance == null || !shareTargets.containsKey(instance)) {
                return@hookWithId chain.proceed()
            }
            val imageView = chain.args[0] as? ImageView ?: return@hookWithId null
            val ctx = imageView.context
            loadShareIcon(ctx)?.let { imageView.setImageDrawable(it) }
            imageView.contentDescription = resolveShareLabel(ctx)
            null
        }

        hookWithId(setIconAndLabelMethod, "launcher_share_app_set_icon_label") { chain ->
            val instance = chain.thisObject
            if (instance == null || !shareTargets.containsKey(instance)) {
                return@hookWithId chain.proceed()
            }
            val iconView = chain.args[0] as? View
            val labelView = chain.args[1] as? TextView
            val ctx = labelView?.context ?: iconView?.context ?: return@hookWithId null
            loadShareIcon(ctx)?.let { iconView?.background = it }
            labelView?.text = resolveShareLabel(ctx)
            null
        }

        hookWithId(createA11yActionMethod, "launcher_share_app_a11y_action") { chain ->
            val instance = chain.thisObject
            if (instance == null || !shareTargets.containsKey(instance)) {
                return@hookWithId chain.proceed()
            }
            val ctx = chain.args[0] as? Context ?: return@hookWithId chain.proceed()
            AccessibilityNodeInfo.AccessibilityAction(ACCESSIBILITY_ACTION_ID, resolveShareLabel(ctx))
        }

        hookWithId(onClickMethod, "launcher_share_app_on_click") { chain ->
            val instance = chain.thisObject
            val target = instance?.let { shareTargets[it] } ?: return@hookWithId chain.proceed()
            runCatching { dismissTaskMenuViewMethod.invoke(instance) }
            val ctx = (chain.args[0] as? View)?.context ?: return@hookWithId null
            launchApkShare(ctx, target, fileProviderHandle)
            null
        }

        logger.info("LauncherShareAppShortcutHook installed")
    }

    private fun resolveFileProviderHandle(classLoader: ClassLoader): FileProviderHandle? {
        return runCatching {
            val providerClass = classLoader.loadClass("androidx.core.content.FileProvider")
            for (method in providerClass.declaredMethods) {
                if (method.name != "getUriForFile" ||
                    !Modifier.isStatic(method.modifiers) ||
                    method.parameterCount != 3
                ) {
                    continue
                }
                val params = method.parameterTypes
                val contextIdx = params.indexOfFirst { it == Context::class.java }
                val authorityIdx = params.indexOfFirst { it == String::class.java }
                val fileIdx = params.indexOfFirst { it == File::class.java }
                if (contextIdx >= 0 && authorityIdx >= 0 && fileIdx >= 0) {
                    method.isAccessible = true
                    return@runCatching FileProviderHandle(method, contextIdx, authorityIdx, fileIdx)
                }
            }
            null
        }.onFailure { t ->
            logger.warn("Failed to resolve FileProvider.getUriForFile: ${t.message}")
        }.getOrNull()
    }

    private fun resolveShareTarget(
        context: Context,
        itemInfo: Any,
        packageName: String,
        user: UserHandle,
        titleField: java.lang.reflect.Field
    ): ShareTarget? {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val appInfo: ApplicationInfo = runCatching {
            launcherApps?.getApplicationInfo(packageName, 0, user)
        }.getOrNull() ?: runCatching {
            context.packageManager.getApplicationInfo(packageName, 0)
        }.getOrNull() ?: return null

        val sourceDir = appInfo.sourceDir?.takeIf { it.isNotEmpty() } ?: return null
        val apkFile = File(sourceDir)
        if (!apkFile.isFile || !apkFile.canRead()) {
            return null
        }

        val rawLabel = runCatching { appInfo.loadLabel(context.packageManager).toString() }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: (titleField.get(itemInfo) as? CharSequence)?.toString()?.takeIf { it.isNotBlank() }
            ?: packageName
        val sanitized = rawLabel.trim().replace(Regex("""[\\/:*?"<>|\r\n]+"""), "_")
            .ifBlank { packageName }
        val displayName = if (sanitized.endsWith(".apk", ignoreCase = true)) {
            sanitized
        } else {
            "$sanitized.apk"
        }
        return ShareTarget(packageName, apkFile, displayName)
    }

    private fun launchApkShare(
        context: Context,
        target: ShareTarget,
        fileProviderHandle: FileProviderHandle?
    ) {
        try {
            val contentUri = buildShareUri(context, target, fileProviderHandle)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = APK_MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, contentUri)
                clipData = ClipData.newRawUri(target.displayName, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooserIntent = Intent.createChooser(sendIntent, null).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooserIntent)
            logger.info("Shared APK ${target.packageName} as ${target.displayName}")
        } catch (t: Throwable) {
            logger.error("Failed to share APK for ${target.packageName}", t)
        }
    }

    private fun buildShareUri(
        context: Context,
        target: ShareTarget,
        fileProviderHandle: FileProviderHandle?
    ): Uri {
        val baseUri = if (fileProviderHandle != null) {
            runCatching {
                val args = arrayOfNulls<Any>(3)
                args[fileProviderHandle.contextIdx] = context
                args[fileProviderHandle.authorityIdx] = FILE_PROVIDER_AUTHORITY
                args[fileProviderHandle.fileIdx] = target.apkFile
                fileProviderHandle.method.invoke(null, *args) as? Uri
            }.onFailure { t ->
                logger.warn("FileProvider.getUriForFile failed, using fallback URI: ${t.message}")
            }.getOrNull()
        } else {
            null
        }

        if (baseUri != null) {
            return baseUri.buildUpon()
                .appendQueryParameter("displayName", target.displayName)
                .build()
        }

        val encodedPath = Uri.encode(target.apkFile.canonicalPath.removePrefix("/"), "/")
        return Uri.Builder()
            .scheme("content")
            .authority(FILE_PROVIDER_AUTHORITY)
            .encodedPath("apps/$encodedPath")
            .appendQueryParameter("displayName", target.displayName)
            .build()
    }

    private fun resolveShareLabel(context: Context): String {
        val resId = context.resources.getIdentifier("action_share", "string", context.packageName)
        if (resId != 0) {
            runCatching { context.getString(resId) }.getOrNull()?.let { return it }
        }
        val lang = context.resources.configuration.locales[0]?.language ?: Locale.getDefault().language
        return if (lang == Locale.CHINESE.language) "分享" else "Share"
    }

    private fun loadShareIcon(context: Context): Drawable? {
        val resources = context.resources
        val colorId = resources.getIdentifier("ic_system_shortcut_solid", "color", context.packageName)
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val fallbackTint = if (isNight) 0xCCFAFAFA.toInt() else 0xFF333333.toInt()
        val tintColor = if (colorId != 0) {
            runCatching { context.getColor(colorId) }.getOrDefault(fallbackTint)
        } else {
            fallbackTint
        }

        val drawableId = resources.getIdentifier("ic_share", "drawable", context.packageName)
            .takeIf { it != 0 } ?: android.R.drawable.ic_menu_share
        return runCatching {
            resources.getDrawable(drawableId, context.theme)?.mutate()?.apply {
                setTint(tintColor)
            }
        }.getOrNull()
    }

    private companion object {
        const val FILE_PROVIDER_AUTHORITY = "com.zui.launcher.fileprovider"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val ITEM_TYPE_APPLICATION = 0
        const val ITEM_TYPE_TASK = 11
        const val ACCESSIBILITY_ACTION_ID = 0x5A540001
    }
}
