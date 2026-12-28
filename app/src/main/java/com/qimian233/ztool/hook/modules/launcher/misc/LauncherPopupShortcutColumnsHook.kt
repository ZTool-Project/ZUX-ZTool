package com.qimian233.ztool.hook.modules.launcher.misc

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.hook.base.AppHookModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Field
import java.lang.reflect.Modifier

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
        val popupClass = classLoader.loadClass("com.android.launcher3.popup.PopupContainerWithArrow")
        val systemShortcutClass = classLoader.loadClass("com.android.launcher3.popup.SystemShortcut")

        val addAllShortcutsMethod = findMethod(
            popupClass,
            "addAllShortcuts",
            Int::class.javaPrimitiveType,
            List::class.java
        )
        val initShortcutMethod = findMethod(
            popupClass,
            "initializeSystemShortcut",
            Int::class.javaPrimitiveType,
            ViewGroup::class.java,
            systemShortcutClass,
            Boolean::class.javaPrimitiveType
        )
        val getContainerWidthMethod = runCatching {
            findMethod(popupClass, "getContainerWidth")
        }.getOrNull()
        val inflaterField = runCatching { findField(popupClass, "mInflater") }.getOrNull()

        hookWithId(addAllShortcutsMethod, "launcher_popup_shortcut_columns_add_all_shortcuts") { chain ->
            val result = chain.proceed()
            try {
                val popup = chain.thisObject as? ViewGroup ?: return@hookWithId result
                val oldContainer = popup.takeIf { it.childCount > 0 }?.getChildAt(0) as? ViewGroup
                    ?: return@hookWithId result

                val isOldGrid = oldContainer is GridLayout
                val isOldHorizontalLinear =
                    oldContainer is LinearLayout && oldContainer.orientation == LinearLayout.HORIZONTAL
                if (!isOldGrid && !isOldHorizontalLinear) {
                    return@hookWithId result
                }

                val shortcuts = ArrayList<Any>(oldContainer.childCount)
                for (i in 0 until oldContainer.childCount) {
                    val tag = (oldContainer.getChildAt(i) as? ImageView)?.tag
                    if (tag == null || !systemShortcutClass.isInstance(tag)) {
                        return@hookWithId result
                    }
                    shortcuts.add(tag)
                }
                if (shortcuts.isEmpty()) {
                    return@hookWithId result
                }

                val useGrid = shortcuts.size > columns
                if (!useGrid && !isOldGrid) {
                    return@hookWithId result
                }

                val res = popup.resources
                val pkg = popup.context.packageName
                val singleContainerId = res.getIdentifier(LAYOUT_SINGLE_CONTAINER, "layout", pkg)
                val singleItemId = res.getIdentifier(LAYOUT_SINGLE_ITEM, "layout", pkg)
                val gridContainerId = res.getIdentifier(LAYOUT_GRID_CONTAINER, "layout", pkg)
                val gridItemId = res.getIdentifier(LAYOUT_GRID_ITEM, "layout", pkg)
                if (singleContainerId == 0 || singleItemId == 0 || gridContainerId == 0 || gridItemId == 0) {
                    logger.warn("Missing ZUI shortcut layout resources, keeping stock bar")
                    return@hookWithId result
                }

                val holderFields = findContainerHolderFields(popup, oldContainer)
                val inflater = (inflaterField?.get(popup) as? LayoutInflater)
                    ?: LayoutInflater.from(popup.context)
                val newContainer = inflater.inflate(
                    if (useGrid) gridContainerId else singleContainerId,
                    popup,
                    false
                ) as ViewGroup

                if (useGrid && newContainer is GridLayout) {
                    newContainer.columnCount = columns
                    // UNDEFINED lets GridLayout grow rows automatically; setting rowCount after
                    // adding children would throw IllegalArgumentException if indices exceed it.
                    newContainer.rowCount = GridLayout.UNDEFINED
                }

                val effectiveCols = if (useGrid) columns else shortcuts.size
                val containerWidthPx = newContainer.layoutParams?.width?.takeIf { it > 0 }
                    ?: (getContainerWidthMethod?.invoke(popup) as? Int ?: 0)
                val innerWidthPx = containerWidthPx - newContainer.paddingLeft - newContainer.paddingRight
                val slotWidthPx = if (innerWidthPx > 0) innerWidthPx / effectiveCols else 0
                val density = res.displayMetrics.density
                val minHorizPaddingPx = (2f * density).toInt()
                val minIconBoxPx = (20f * density).toInt()

                val itemLayoutId = if (useGrid) gridItemId else singleItemId
                for (shortcut in shortcuts) {
                    val itemView = initShortcutMethod.invoke(
                        popup,
                        itemLayoutId,
                        newContainer,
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

                val index = popup.indexOfChild(oldContainer).takeIf { it >= 0 } ?: 0
                popup.removeView(oldContainer)
                popup.addView(newContainer, index)
                holderFields.forEach { it.set(popup, newContainer) }
            } catch (t: Throwable) {
                logger.error("Failed to rebuild popup shortcut bar with custom columns", t)
            }
            result
        }

        logger.info("LauncherPopupShortcutColumnsHook installed (columns=$columns)")
    }

    private fun findContainerHolderFields(target: Any, container: ViewGroup): List<Field> {
        val fields = mutableListOf<Field>()
        var current: Class<*>? = target.javaClass
        while (current != null && current != ViewGroup::class.java) {
            for (field in current.declaredFields) {
                if (Modifier.isStatic(field.modifiers)) continue
                if (!View::class.java.isAssignableFrom(field.type)) continue
                try {
                    field.isAccessible = true
                    if (field.get(target) === container) {
                        fields.add(field)
                    }
                } catch (_: Throwable) {}
            }
            current = current.superclass
        }
        return fields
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
