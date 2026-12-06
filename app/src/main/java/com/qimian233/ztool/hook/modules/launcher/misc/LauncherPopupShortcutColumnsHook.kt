package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

/** Overrides the column count of the launcher app long-press quick action icon bar. */
@SuppressLint("PrivateApi", "DiscouragedApi")
class LauncherPopupShortcutColumnsHook : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS.name

    override fun getTargetPackages(): Array<out String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    @Throws(Throwable::class)
    override fun handleLoadPackage(param: PackageLoadedParam) {
        val columns = remotePreferences.getInt(
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT.name,
            PreferenceKeys.LAUNCHER_POPUP_SHORTCUT_COLUMNS_COUNT.default
        ).coerceIn(MIN_COLUMNS, MAX_COLUMNS)

        val classLoader = param.defaultClassLoader
        val zuiPopupClass = classLoader.loadClass(
            "com.zui.launcher.syetemshortcut.ZuiPopupContainerWithArrow"
        )
        val popupClass = classLoader.loadClass("com.android.launcher3.popup.PopupContainerWithArrow")
        val systemShortcutClass = classLoader.loadClass("com.android.launcher3.popup.SystemShortcut")
        val folderIconClass = runCatching {
            classLoader.loadClass("com.android.launcher3.folder.FolderIcon")
        }.getOrNull()

        val addIconsOnlyMethod = findMethod(
            zuiPopupClass,
            "addSystemShortcutsIconsOnly",
            List::class.java
        )
        val inflateAndAddMethod = findMethod(
            zuiPopupClass,
            "inflateAndAdd",
            Int::class.javaPrimitiveType,
            ViewGroup::class.java,
            Int::class.javaPrimitiveType
        )
        val initShortcutMethod = findMethod(
            popupClass,
            "initializeSystemShortcut",
            Int::class.javaPrimitiveType,
            ViewGroup::class.java,
            systemShortcutClass,
            Boolean::class.javaPrimitiveType
        )
        val getOriginalIconMethod = runCatching {
            findMethod(popupClass, "getOriginalIcon")
        }.getOrElse {
            findMethod(popupClass, "getOriginalView")
        }
        val getContainerWidthMethod = runCatching {
            findMethod(popupClass, "getContainerWidth")
        }.getOrNull()
        val getCurrentHeightMethod = runCatching {
            findMethod(popupClass, "getCurrentHeight")
        }.getOrNull()
        val setCurrentHeightMethod = runCatching {
            findMethod(popupClass, "setCurrentHeight", Float::class.javaPrimitiveType)
        }.getOrNull()
        val getShortcutHeightMethod = runCatching {
            findMethod(popupClass, "getShortcutHeight")
        }.getOrNull()
        val iconContainerField = zuiPopupClass.declaredFields
            .singleOrNull { ViewGroup::class.java.isAssignableFrom(it.type) }
            ?.apply { isAccessible = true }
            ?: runCatching { findField(zuiPopupClass, "systemShortcutIconContainer") }.getOrNull()

        hookWithId(addIconsOnlyMethod, "launcher_popup_shortcut_columns_add_icons_only") { chain ->
            val popup = chain.thisObject as? ViewGroup
            val validShortcuts = (chain.args[0] as? List<*>)?.filterNotNull().orEmpty()
            if (popup == null || validShortcuts.isEmpty()) {
                return@hookWithId chain.proceed()
            }

            val originalIcon = runCatching { getOriginalIconMethod.invoke(popup) as? View }.getOrNull()
            if (folderIconClass?.isInstance(originalIcon) == true) {
                return@hookWithId chain.proceed()
            }

            val res = popup.resources
            val pkg = popup.context.packageName
            val singleContainerId = res.getIdentifier(LAYOUT_SINGLE_CONTAINER, "layout", pkg)
            val singleItemId = res.getIdentifier(LAYOUT_SINGLE_ITEM, "layout", pkg)
            val gridContainerId = res.getIdentifier(LAYOUT_GRID_CONTAINER, "layout", pkg)
            val gridItemId = res.getIdentifier(LAYOUT_GRID_ITEM, "layout", pkg)
            if (singleContainerId == 0 || singleItemId == 0 || gridContainerId == 0 || gridItemId == 0) {
                logger.warn("Missing ZUI shortcut layout resources, falling back to stock")
                return@hookWithId chain.proceed()
            }

            var addedContainer: ViewGroup? = null
            try {
                val useGrid = validShortcuts.size > columns
                val container = inflateAndAddMethod.invoke(
                    popup,
                    if (useGrid) gridContainerId else singleContainerId,
                    popup,
                    0
                ) as ViewGroup
                addedContainer = container
                iconContainerField?.set(popup, container)

                if (useGrid && container is GridLayout) {
                    container.columnCount = columns
                    // UNDEFINED lets GridLayout grow rows automatically; setting rowCount after
                    // adding children would throw IllegalArgumentException if indices exceed it.
                    container.rowCount = GridLayout.UNDEFINED
                }

                val effectiveCols = if (useGrid) columns else validShortcuts.size
                val containerWidthPx = container.layoutParams?.width?.takeIf { it > 0 }
                    ?: (getContainerWidthMethod?.invoke(popup) as? Int ?: 0)
                val innerWidthPx = containerWidthPx - container.paddingLeft - container.paddingRight
                val slotWidthPx = if (innerWidthPx > 0) innerWidthPx / effectiveCols else 0
                val density = res.displayMetrics.density
                val minHorizPaddingPx = (2f * density).toInt()
                val minIconBoxPx = (20f * density).toInt()

                val itemLayoutId = if (useGrid) gridItemId else singleItemId
                for (shortcut in validShortcuts) {
                    val itemView = initShortcutMethod.invoke(
                        popup,
                        itemLayoutId,
                        container,
                        shortcut,
                        false
                    ) as? View
                    if (itemView != null && effectiveCols > STOCK_SINGLE_ROW_MAX && slotWidthPx > 0) {
                        val heightPx = itemView.layoutParams?.height?.takeIf { it > 0 } ?: 0
                        val targetIconBox = (heightPx - itemView.paddingTop - itemView.paddingBottom)
                            .coerceAtLeast(minIconBoxPx)
                        if (slotWidthPx - itemView.paddingLeft - itemView.paddingRight < targetIconBox) {
                            val newHoriz = ((slotWidthPx - targetIconBox) / 2)
                                .coerceAtLeast(minHorizPaddingPx)
                            if (newHoriz < itemView.paddingLeft || newHoriz < itemView.paddingRight) {
                                itemView.setPadding(
                                    newHoriz,
                                    itemView.paddingTop,
                                    newHoriz,
                                    itemView.paddingBottom
                                )
                            }
                        }
                    }
                }

                if (useGrid) {
                    val extraRows = ((validShortcuts.size + columns - 1) / columns) - 1
                    if (extraRows > 0 &&
                        getCurrentHeightMethod != null &&
                        setCurrentHeightMethod != null &&
                        getShortcutHeightMethod != null
                    ) {
                        runCatching {
                            val currentHeight = getCurrentHeightMethod.invoke(popup) as Float
                            val shortcutHeight = getShortcutHeightMethod.invoke(popup) as Float
                            setCurrentHeightMethod.invoke(
                                popup,
                                currentHeight + shortcutHeight * extraRows
                            )
                        }
                    }
                }
                null
            } catch (t: Throwable) {
                addedContainer?.let { runCatching { popup.removeView(it) } }
                logger.error("Failed to apply custom popup shortcut columns", t)
                chain.proceed()
            }
        }

        logger.info("LauncherPopupShortcutColumnsHook installed (columns=$columns)")
    }

    private companion object {
        const val MIN_COLUMNS = 3
        const val MAX_COLUMNS = 10
        const val STOCK_SINGLE_ROW_MAX = 5
        const val LAYOUT_SINGLE_CONTAINER = "system_shortcut_icons_container_zui"
        const val LAYOUT_SINGLE_ITEM = "system_shortcut_icon_only_zui"
        const val LAYOUT_GRID_CONTAINER = "system_shortcut_icons_container_zui_grid"
        const val LAYOUT_GRID_ITEM = "system_shortcut_icon_only_zui_grid"
    }
}
