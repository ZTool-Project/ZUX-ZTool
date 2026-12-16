package com.qimian233.ztool.hook.modules.launcher.misc

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Process
import android.os.UserHandle
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import com.google.gson.JsonObject
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.dexindex.base.DexIndexConstants
import com.qimian233.ztool.hook.base.AppHookModule
import com.qimian233.ztool.hook.base.DexIndexStore
import com.qimian233.ztool.hook.base.ModuleResources
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.lang.reflect.Array as JvmArray
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Locale

/**
 * Home screen edit-mode (multi-select) batch uninstall.
 *
 * Injects an "uninstall" button into the edit-mode bottom bar; on click the selection
 * is split into root-uninstallable apps (sent to BatchUninstallActivity) and every
 * other selected icon (shortcuts, icons of removed apps), which the launcher removes
 * through its own edit-mode API. See docs/research/launcher_batch_uninstall_selection.md.
 */
@SuppressLint("PrivateApi", "DiscouragedApi", "UseCompatLoadingForDrawables")
class BatchUninstall : AppHookModule() {

    override fun getModuleName(): String = PreferenceKeys.LAUNCHER_BATCH_UNINSTALL.name

    override fun getTargetPackages(): Array<String> = arrayOf(ScopeKeys.LAUNCHER.packageName)

    override fun handleLoadPackage(param: PackageLoadedParam) {
        val classLoader = param.defaultClassLoader
        val module = DexIndexStore.lookup(xposed, ScopeKeys.LAUNCHER.packageName)
            ?.getAsJsonObject(DexIndexConstants.JSON_MODULES)
            ?.getAsJsonObject(DexIndexConstants.ModuleKeys.LAUNCHER_BATCH_UNINSTALL)

        val updateUiName = readString(module, DexIndexConstants.Keys.BATCH_UNINSTALL_UPDATE_UI_METHOD)
        val switchAnimName = readString(module, DexIndexConstants.Keys.BATCH_UNINSTALL_SWITCH_ANIM_METHOD)
        val switchAnimSetFieldName = readString(
            module,
            DexIndexConstants.Keys.BATCH_UNINSTALL_SWITCH_ANIM_SET_FIELD
        )
        val clearName = readString(module, DexIndexConstants.Keys.BATCH_UNINSTALL_CLEAR_METHOD)
        val selectedFieldName = readString(module, DexIndexConstants.Keys.BATCH_UNINSTALL_SELECTED_FIELD)
        val launcherFieldName = readString(module, DexIndexConstants.Keys.BATCH_UNINSTALL_LAUNCHER_FIELD)

        try {
            val panelClass = classLoader.loadClass(EDIT_MODE_PANEL_CLASS)
            val handles = PanelHandles(
                clearMethod = clearName?.let { tryDeclaredMethod(panelClass, it) }
                    ?: tryDeclaredMethod(panelClass, "clearSelectedItems"),
                selectedField = selectedFieldName?.let { runCatching { findField(panelClass, it) }.getOrNull() },
                launcherField = launcherFieldName?.let { runCatching { findField(panelClass, it) }.getOrNull() },
                getSelectedCountMethod = runCatching { panelClass.getMethod("getSelectedCount") }.getOrNull(),
                getSelectedViewsMethod = runCatching { panelClass.getMethod("getSelectedViews") }.getOrNull()
            )

            val onFinishInflate = panelClass.getDeclaredMethod("onFinishInflate")
            hookWithId(onFinishInflate, "batch_uninstall_on_finish_inflate") { chain ->
                try {
                    chain.proceed()
                    val panel = chain.thisObject as? ViewGroup
                    if (panel != null) {
                        installButton(panel, handles)
                    }
                } catch (t: Throwable) {
                    logger.error("BatchUninstall: failed to inject edit mode button", t)
                }
                null
            }

            val translateAnimViews = panelClass.getDeclaredMethod("getEditModeTranslateAnimViews")
            hookWithId(translateAnimViews, "batch_uninstall_translate_anim_views") { chain ->
                val original = chain.proceed()
                try {
                    val views = original as? Array<*> ?: return@hookWithId original
                    val panel = chain.thisObject as? View ?: return@hookWithId original
                    val button = panel.findViewWithTag<View>(BUTTON_TAG)
                        ?: return@hookWithId original
                    if (views.contains(button)) return@hookWithId original
                    val componentType = views.javaClass.componentType
                        ?: return@hookWithId original
                    val merged = JvmArray.newInstance(componentType, views.size + 1)
                    System.arraycopy(views, 0, merged, 0, views.size)
                    JvmArray.set(merged, views.size, button)
                    logger.debug("BatchUninstall: button joined edit mode translate anim views")
                    merged
                } catch (t: Throwable) {
                    logger.error("BatchUninstall: failed to attach button to edit mode anim views", t)
                    original
                }
            }

            tryDeclaredMethod(panelClass, "setTextColor", Int::class.javaPrimitiveType!!)?.let { m ->
                hookWithId(m, "batch_uninstall_set_text_color") { chain ->
                    val result = chain.proceed()
                    runCatching {
                        val panel = chain.thisObject as? View ?: return@runCatching
                        val color = chain.args.firstOrNull() as? Int ?: return@runCatching
                        panel.findViewWithTag<TextView>(BUTTON_TAG)?.setTextColor(color)
                    }.onFailure { logger.warn("BatchUninstall: failed to sync text color: " + it.message) }
                    result
                }
            }

            tryDeclaredMethod(panelClass, "onUiModeChange")?.let { m ->
                hookWithId(m, "batch_uninstall_on_ui_mode_change") { chain ->
                    val result = chain.proceed()
                    runCatching {
                        val panel = chain.thisObject as? View ?: return@runCatching
                        val button = panel.findViewWithTag<TextView>(BUTTON_TAG) ?: return@runCatching
                        val resources = panel.context.resources
                        val packageName = panel.context.packageName
                        val combineText = findViewByIdOrNull(
                            panel, resources, packageName, "drop_combine_folder"
                        ) as? TextView
                        val removeTarget = findViewByIdOrNull(
                            panel, resources, packageName, "drop_remove_icon"
                        )
                        val styleSource = combineText ?: (removeTarget as? TextView) ?: return@runCatching
                        styleSource.textColors?.let { button.setTextColor(it) }
                        applyIcon(button, styleSource, removeTarget, resources, packageName)
                    }.onFailure { logger.warn("BatchUninstall: failed to sync ui mode change: " + it.message) }
                    result
                }
            }

            val switchAnimMethod = switchAnimName?.let {
                tryDeclaredMethod(panelClass, it, Boolean::class.javaPrimitiveType!!)
            }
            val switchAnimSetField = switchAnimSetFieldName?.let {
                runCatching { findField(panelClass, it) }.getOrNull()
            }
            if (switchAnimMethod != null && switchAnimSetField != null) {
                hookWithId(switchAnimMethod, "batch_uninstall_switch_anim") { chain ->
                    val panel = chain.thisObject as? View
                    val prevAnimSet = if (panel != null) {
                        runCatching { switchAnimSetField.get(panel) }.getOrNull()
                    } else null
                    val result = chain.proceed()
                    try {
                        if (panel != null) {
                            val newAnimSet = switchAnimSetField.get(panel) as? AnimatorSet
                            val showActions = chain.args.firstOrNull() as? Boolean
                            if (newAnimSet != null && newAnimSet !== prevAnimSet && showActions != null) {
                                val button = panel.findViewWithTag<View>(BUTTON_TAG)
                                if (button != null) {
                                    attachButtonToSwitchAnimation(button, newAnimSet, showActions)
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        logger.error("BatchUninstall: failed to attach button to switch anim", t)
                    }
                    result
                }
            } else {
                val updateUiMethod = updateUiName?.let { tryDeclaredMethod(panelClass, it) }
                if (updateUiMethod != null) {
                    hookWithId(updateUiMethod, "batch_uninstall_update_ui") { chain ->
                        val result = chain.proceed()
                        try {
                            syncButtonVisibility(chain.thisObject as? View, handles)
                        } catch (t: Throwable) {
                            logger.error("BatchUninstall: failed to sync after updateUi", t)
                        }
                        result
                    }
                } else {
                    installLegacySelectionSyncHooks(panelClass, handles)
                }
            }

            logger.info("BatchUninstall hooks installed")
        } catch (t: Throwable) {
            logger.error("Failed to install batch uninstall hooks", t)
        }
    }

    private fun installLegacySelectionSyncHooks(panelClass: Class<*>, handles: PanelHandles) {
        tryDeclaredMethod(panelClass, "switchSelectedState", View::class.java)?.let { m ->
            hookWithId(m, "batch_uninstall_switch_selected") { chain ->
                val result = chain.proceed()
                runCatching { syncButtonVisibility(chain.thisObject as? View, handles) }
                    .onFailure { logger.error("BatchUninstall: failed to sync after switchSelectedState", it) }
                result
            }
        }
        tryDeclaredMethod(panelClass, "clearSelectedItems")?.let { m ->
            hookWithId(m, "batch_uninstall_clear_selected") { chain ->
                val result = chain.proceed()
                runCatching { syncButtonVisibility(chain.thisObject as? View, handles) }
                    .onFailure { logger.error("BatchUninstall: failed to sync after clearSelectedItems", it) }
                result
            }
        }
        tryDeclaredMethod(panelClass, "initSelectedItemByIds", ArrayList::class.java)?.let { m ->
            hookWithId(m, "batch_uninstall_init_selected") { chain ->
                val result = chain.proceed()
                runCatching { syncButtonVisibility(chain.thisObject as? View, handles) }
                    .onFailure { logger.error("BatchUninstall: failed to sync after initSelectedItemByIds", it) }
                result
            }
        }
    }

    private fun installButton(panel: ViewGroup, handles: PanelHandles) {
        if (panel.findViewWithTag<View>(BUTTON_TAG) != null) return
        val context = panel.context
        val resources = context.resources
        val packageName = context.packageName

        val combineContainer = findViewByIdOrNull(panel, resources, packageName, "drop_combine_folder_container")
        val combineText = findViewByIdOrNull(panel, resources, packageName, "drop_combine_folder") as? TextView
        val removeTarget = findViewByIdOrNull(panel, resources, packageName, "drop_remove_icon")
        val removeContainer = findViewByIdOrNull(panel, resources, packageName, "drop_remove_icon_container")
            ?: (removeTarget?.parent as? View)

        val styleSource = combineText ?: (removeTarget as? TextView)
        val anchor = removeContainer ?: removeTarget
        if (styleSource == null || anchor == null) {
            logger.warn("BatchUninstall: edit mode bottom anchors not found, button skipped")
            return
        }

        val button = TextView(context).apply {
            tag = BUTTON_TAG
            id = View.generateViewId()
            text = moduleString(context, STRING_BUTTON, FALLBACK_BUTTON)
            isAllCaps = false
            isClickable = true
            isFocusable = true
            visibility = View.INVISIBLE
        }
        copyStyle(button, styleSource)
        applyIcon(button, styleSource, removeTarget, resources, packageName)
        button.setOnClickListener { handleClicked(panel, handles) }

        val host = combineContainer?.parent as? ViewGroup
            ?: anchor.parent as? ViewGroup
            ?: panel

        val attached = if (
            combineContainer != null &&
            combineContainer.layoutParams?.javaClass?.name == CONSTRAINT_LAYOUT_LP
        ) {
            val uninstallContainer = RelativeLayout(context).apply {
                id = View.generateViewId()
                clipChildren = false
                clipToPadding = false
            }
            val buttonLp = RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                addRule(RelativeLayout.CENTER_IN_PARENT, RelativeLayout.TRUE)
            }
            uninstallContainer.addView(button, buttonLp)
            attachContainerToConstraintChain(
                host,
                uninstallContainer,
                combineContainer,
                removeContainer,
                resources,
                packageName
            )
        } else {
            val fallbackLp = cloneLayoutParams(anchor.layoutParams)
            if (fallbackLp != null) {
                host.addView(button, fallbackLp)
                true
            } else {
                false
            }
        }

        if (!attached) {
            logger.warn("BatchUninstall: cannot build layout params, button skipped")
            return
        }
        syncButtonVisibility(panel, handles)
        logger.info("BatchUninstall: edit mode button injected into ${host.javaClass.name}")
    }

    private fun copyStyle(button: TextView, styleSource: TextView) {
        runCatching {
            button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, styleSource.textSize)
            styleSource.textColors?.let { button.setTextColor(it) }
            button.gravity = styleSource.gravity
            button.setPadding(
                styleSource.paddingLeft,
                styleSource.paddingTop,
                styleSource.paddingRight,
                styleSource.paddingBottom
            )
            styleSource.background?.constantState?.newDrawable()?.let { button.background = it }
            button.compoundDrawablePadding = styleSource.compoundDrawablePadding
            button.typeface = styleSource.typeface
            button.includeFontPadding = styleSource.includeFontPadding
        }.onFailure { logger.warn("BatchUninstall: failed to copy button style: " + it.message) }
    }

    /** Places the button icon using drop_remove_icon, composite scrim, or ic_delete_zui fallback. */
    private fun applyIcon(
        button: TextView,
        styleSource: TextView,
        removeTarget: View?,
        resources: Resources,
        packageName: String
    ) {
        val templates = styleSource.compoundDrawablesRelative
        var index = templates.indexOfFirst { it != null }
        if (index < 0) index = 1 // No template icon: default to top, matching bottom bar icon buttons

        var icon: Drawable? = null
        var source = "none"
        val removeDrawable = (removeTarget as? TextView)
            ?.compoundDrawablesRelative
            ?.getOrNull(index)
        if (removeDrawable != null) {
            icon = removeDrawable.constantState?.newDrawable()
            source = "remove_target"
        }
        if (icon == null) {
            icon = buildCompositeIcon(button.context, templates.getOrNull(index), resources, packageName)
            if (icon != null) source = "composite"
        }
        if (icon == null) {
            val deleteId = resources.getIdentifier("ic_delete_zui", "drawable", packageName)
            if (deleteId != 0) {
                icon = runCatching { resources.getDrawable(deleteId, button.context.theme) }.getOrNull()
                source = "ic_delete_zui"
            }
        }
        if (icon == null) {
            logger.warn("BatchUninstall: no icon drawable available")
            return
        }
        val arranged = arrayOfNulls<Drawable>(4)
        arranged[index] = icon
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(
            arranged[0], arranged[1], arranged[2], arranged[3]
        )
        logger.info(
            "BatchUninstall: icon from $source " +
                "intrinsic=${icon.intrinsicWidth}x${icon.intrinsicHeight} " +
                "(template=${templates.getOrNull(index)?.intrinsicWidth}x" +
                "${templates.getOrNull(index)?.intrinsicHeight})"
        )
    }

    /** Fallback: translucent circular scrim + centered scaled delete glyph, sized after the template icon's intrinsic. */
    private fun buildCompositeIcon(
        context: Context,
        sizeReference: Drawable?,
        resources: Resources,
        packageName: String
    ): Drawable? {
        val deleteId = resources.getIdentifier("ic_delete_zui", "drawable", packageName)
        val glyph = if (deleteId != 0) {
            runCatching { resources.getDrawable(deleteId, context.theme) }.getOrNull()
        } else null
        val scrim = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x66000000)
        }
        val size = sizeReference?.intrinsicWidth?.takeIf { it > 0 }
            ?: android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_DIP,
                60f,
                resources.displayMetrics
            ).toInt()
        val inset = (size * 0.28f).toInt()
        return if (glyph != null) {
            object : LayerDrawable(arrayOf(scrim, glyph)) {
                override fun getIntrinsicWidth(): Int = size
                override fun getIntrinsicHeight(): Int = size
            }.apply { setLayerInset(1, inset, inset, inset, inset) }
        } else {
            object : LayerDrawable(arrayOf(scrim)) {
                override fun getIntrinsicWidth(): Int = size
                override fun getIntrinsicHeight(): Int = size
            }
        }
    }

    private fun findViewByIdOrNull(panel: View, resources: Resources, packageName: String, name: String): View? {
        val id = resources.getIdentifier(name, "id", packageName)
        return if (id != 0) panel.findViewById(id) else null
    }

    /** Joins the host's two-stage selection-mode switch AnimatorSet on ZuiEditModePanel. */
    private fun attachButtonToSwitchAnimation(
        button: View,
        animSet: AnimatorSet,
        showActions: Boolean
    ) {
        val targetAnim = animSet.childAnimations.getOrNull(if (showActions) 1 else 0) as? ValueAnimator
        if (targetAnim == null || (!animSet.isStarted && !animSet.isRunning)) {
            // Animator duration scale = 0 finishes AnimatorSet.start() synchronously before returning
            applySwitchEndState(button, showActions)
            return
        }
        if (showActions) {
            targetAnim.addUpdateListener { anim ->
                val v = anim.animatedValue as? Float ?: return@addUpdateListener
                val scale = 0.8f + 0.2f * v
                button.scaleX = scale
                button.scaleY = scale
                if (button.isEnabled) button.alpha = v
            }
            targetAnim.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    button.scaleX = 0.8f
                    button.scaleY = 0.8f
                    if (button.isEnabled) button.alpha = 0f
                    button.visibility = View.VISIBLE
                }

                override fun onAnimationCancel(animation: Animator) {
                    onAnimationEnd(animation)
                }

                override fun onAnimationEnd(animation: Animator) {
                    applySwitchEndState(button, visible = true)
                }
            })
        } else {
            targetAnim.addUpdateListener { anim ->
                val v = anim.animatedValue as? Float ?: return@addUpdateListener
                val scale = 1.0f - 0.2f * v
                button.scaleX = scale
                button.scaleY = scale
                if (button.isEnabled) button.alpha = 1.0f - v
            }
            targetAnim.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    onAnimationEnd(animation)
                }

                override fun onAnimationEnd(animation: Animator) {
                    applySwitchEndState(button, visible = false)
                }
            })
        }
    }

    private fun applySwitchEndState(button: View, visible: Boolean) {
        button.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        button.scaleX = 1.0f
        button.scaleY = 1.0f
        if (button.isEnabled) button.alpha = 1.0f
    }

    /** Fallback visibility sync used when switchAnimMethod/switchAnimSetField are unavailable. */
    private fun syncButtonVisibility(panel: View?, handles: PanelHandles) {
        val button = panel?.findViewWithTag<View>(BUTTON_TAG) ?: return
        try {
            val count = (handles.getSelectedCountMethod
                ?: panel.javaClass.getMethod("getSelectedCount"))
                .invoke(panel) as? Int ?: 0
            val targetVisibility = if (count > 0) View.VISIBLE else View.INVISIBLE
            if (button.visibility != targetVisibility) {
                button.visibility = targetVisibility
                logger.debug("BatchUninstall: button visibility -> ${count > 0} (selected=$count)")
            }
        } catch (t: Throwable) {
            logger.warn("BatchUninstall: failed to sync button visibility: " + t.message)
        }
    }

    private fun cloneLayoutParams(source: ViewGroup.LayoutParams?): ViewGroup.LayoutParams? {
        if (source == null) return null
        val lpClass = source.javaClass
        val cloned = runCatching {
            lpClass.getConstructor(lpClass).newInstance(source) as ViewGroup.LayoutParams
        }.getOrNull()
            ?: runCatching {
                lpClass.getConstructor(ViewGroup.LayoutParams::class.java).newInstance(source) as ViewGroup.LayoutParams
            }.getOrNull()
            ?: runCatching {
                lpClass.getConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                    .newInstance(source.width, source.height) as ViewGroup.LayoutParams
            }.getOrNull()
        if (cloned == null) {
            logger.warn("BatchUninstall: no supported constructor for ${lpClass.name}")
            return null
        }
        if (source is ViewGroup.MarginLayoutParams && cloned is ViewGroup.MarginLayoutParams) {
            cloned.setMargins(source.leftMargin, source.topMargin, source.rightMargin, source.bottomMargin)
            cloned.marginStart = source.marginStart
            cloned.marginEnd = source.marginEnd
        }
        return cloned
    }

    /**
     * Inserts the uninstall container at the tail of ZuiEditModePanel's packed action chain:
     * single-layer keeps 2 spaced slots (combine + uninstall); drawer uses 3 unmargined slots.
     */
    private fun attachContainerToConstraintChain(
        host: ViewGroup,
        uninstallContainer: RelativeLayout,
        combineContainer: View,
        removeContainer: View?,
        resources: Resources,
        packageName: String
    ): Boolean {
        return try {
            val combineLp = combineContainer.layoutParams
            val lpClass = combineLp.javaClass
            val unset = runCatching { lpClass.getField("UNSET").getInt(null) }.getOrDefault(-1)
            val parentId = runCatching { lpClass.getField("PARENT_ID").getInt(null) }.getOrDefault(0)
            val chainPacked = runCatching { lpClass.getField("CHAIN_PACKED").getInt(null) }.getOrDefault(2)

            val startToStartField = lpClass.getField("startToStart")
            val startToEndField = lpClass.getField("startToEnd")
            val endToStartField = lpClass.getField("endToStart")
            val endToEndField = lpClass.getField("endToEnd")
            val topToTopField = lpClass.getField("topToTop")
            val bottomToBottomField = lpClass.getField("bottomToBottom")
            val horizontalChainStyleField = lpClass.getField("horizontalChainStyle")

            val combineEndToStart = endToStartField.getInt(combineLp)
            val isSingleLayer = removeContainer == null || combineEndToStart != removeContainer.id

            val uninstallLp = cloneLayoutParams(removeContainer?.layoutParams ?: combineLp)
                ?: return false
            uninstallLp.width = combineLp.width
            uninstallLp.height = ViewGroup.LayoutParams.WRAP_CONTENT

            if (isSingleLayer) {
                if (removeContainer == null && uninstallLp is ViewGroup.MarginLayoutParams) {
                    val spaceId = resources.getIdentifier(
                        "edit_panel_bottom_button_space",
                        "dimen",
                        packageName
                    )
                    if (spaceId != 0) {
                        uninstallLp.marginStart = resources.getDimensionPixelSize(spaceId)
                    }
                }
                startToStartField.setInt(uninstallLp, unset)
                startToEndField.setInt(uninstallLp, combineContainer.id)
                endToStartField.setInt(uninstallLp, unset)
                endToEndField.setInt(uninstallLp, parentId)
                topToTopField.setInt(uninstallLp, combineContainer.id)
                bottomToBottomField.setInt(uninstallLp, unset)

                endToEndField.setInt(combineLp, unset)
                endToStartField.setInt(combineLp, uninstallContainer.id)
                horizontalChainStyleField.setInt(combineLp, chainPacked)
                combineContainer.layoutParams = combineLp
            } else {
                val removeLp = removeContainer.layoutParams
                if (removeLp is ViewGroup.MarginLayoutParams) {
                    removeLp.marginStart = 0
                    removeLp.marginEnd = 0
                    removeLp.leftMargin = 0
                    removeLp.rightMargin = 0
                }
                if (uninstallLp is ViewGroup.MarginLayoutParams) {
                    uninstallLp.marginStart = 0
                    uninstallLp.marginEnd = 0
                    uninstallLp.leftMargin = 0
                    uninstallLp.rightMargin = 0
                }
                endToEndField.setInt(removeLp, unset)
                endToStartField.setInt(removeLp, uninstallContainer.id)
                removeContainer.layoutParams = removeLp

                startToStartField.setInt(uninstallLp, unset)
                startToEndField.setInt(uninstallLp, removeContainer.id)
                endToStartField.setInt(uninstallLp, unset)
                endToEndField.setInt(uninstallLp, parentId)
                topToTopField.setInt(uninstallLp, combineContainer.id)
                bottomToBottomField.setInt(uninstallLp, unset)
            }

            host.addView(uninstallContainer, uninstallLp)
            true
        } catch (t: Throwable) {
            logger.warn("BatchUninstall: failed to attach container to constraint chain: " + t.message)
            false
        }
    }

    /** An app selected for root uninstall: label for display + package name for execution. */
    private data class UninstallCandidate(val label: String, val packageName: String)

    /** A selected desktop item removed from the workspace instead of uninstalled. */
    private data class RemovableIcon(val label: String, val itemInfo: Any)

    /** What the launcher can do with one selected app icon. */
    private enum class AppAction { UNINSTALL, REMOVE_ICON, KEEP }

    /** Selected items split by the action each one takes. */
    private data class SelectionPlan(
        val uninstallTargets: List<UninstallCandidate>,
        val keptItems: List<Any>,
        val removableIcons: List<RemovableIcon>
    ) {
        val isEmpty: Boolean
            get() = uninstallTargets.isEmpty() && removableIcons.isEmpty()
    }

    private fun handleClicked(panel: ViewGroup, handles: PanelHandles) {
        try {
            val context = panel.context
            val plan = collectSelection(panel, context, handles)
            if (plan.isEmpty) {
                Toast.makeText(
                    context,
                    moduleString(context, STRING_NO_APPS, FALLBACK_NO_APPS),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            if (!showConfirmDialog(panel, context, plan, handles)) {
                logger.warn("BatchUninstall: no confirm dialog available, aborted")
            }
        } catch (t: Throwable) {
            logger.error("BatchUninstall: failed to show confirm dialog", t)
        }
    }

    /** Show the zui.app.MessageDialog confirm, falling back to AlertDialog; false aborts the action. */
    private fun showConfirmDialog(
        panel: ViewGroup,
        context: Context,
        plan: SelectionPlan,
        handles: PanelHandles
    ): Boolean {
        val message = buildConfirmMessage(context, plan)
        val title = moduleString(context, STRING_DIALOG_TITLE, FALLBACK_DIALOG_TITLE)
        val packages = plan.uninstallTargets.map { it.packageName }
        val onConfirm = Runnable {
            // Icons are removed after the uninstall is dispatched so a failed
            // dispatch never strips shortcuts the user did not ask to remove
            val dispatched = packages.isEmpty() || dispatchBatchUninstall(panel, context, packages)
            if (dispatched) {
                removeSelectedIcons(panel, plan.keptItems, handles)
            }
        }
        if (showZuiConfirmDialog(context, title, message, onConfirm)) {
            logger.debug("BatchUninstall: ZUI MessageDialog shown")
            return true
        }
        if (showFallbackConfirmDialog(context, title, message, onConfirm)) {
            logger.info("BatchUninstall: fallback AlertDialog shown")
            return true
        }
        return false
    }

    private fun buildConfirmMessage(context: Context, plan: SelectionPlan): CharSequence {
        val locale = Locale.getDefault()
        val appList = plan.uninstallTargets.joinToString(separator = "\n") {
            "- " + it.label.ifBlank { it.packageName }
        }
        val iconList = plan.removableIcons.joinToString(separator = "\n") {
            "- " + it.label.ifBlank { "?" }
        }
        return when {
            plan.uninstallTargets.isEmpty() -> String.format(
                locale,
                moduleString(context, STRING_DIALOG_MESSAGE_ICONS, FALLBACK_DIALOG_MESSAGE_ICONS),
                plan.removableIcons.size,
                iconList
            )
            plan.removableIcons.isEmpty() -> String.format(
                locale,
                moduleString(context, STRING_DIALOG_MESSAGE, FALLBACK_DIALOG_MESSAGE),
                plan.uninstallTargets.size,
                appList
            )
            else -> String.format(
                locale,
                moduleString(context, STRING_DIALOG_MESSAGE_MIXED, FALLBACK_DIALOG_MESSAGE_MIXED),
                plan.uninstallTargets.size,
                plan.removableIcons.size,
                appList + "\n" + iconList
            )
        }
    }

    /**
     * Invoke the launcher's own zui.app.MessageDialog via reflection; usage mirrors
     * EditModeRemoveDropTarget.m() (Builder chain + window 2038).
     */
    private fun showZuiConfirmDialog(
        launcher: Context,
        title: CharSequence,
        message: CharSequence,
        onConfirm: Runnable
    ): Boolean {
        return try {
            val loader = launcher.classLoader
            val dialogClass = Class.forName("zui.app.MessageDialog", true, loader)
            val builderClass = Class.forName($$"zui.app.MessageDialog$Builder", true, loader)
            val builder = builderClass.getConstructor(Context::class.java).newInstance(launcher)
            val resources = launcher.resources
            val packageName = launcher.packageName

            val cancelListener = DialogInterface.OnCancelListener { }
            // Cancel and confirm must be two separate listeners: sharing one would trigger uninstall on cancel
            val negativeListener = DialogInterface.OnClickListener { dialog, _ -> dialog.dismiss() }
            val positiveListener = DialogInterface.OnClickListener { _, _ -> onConfirm.run() }

            builderClass.getMethod("setCancelable", Boolean::class.javaPrimitiveType)
                .invoke(builder, true)
            builderClass.getMethod("setOnCancelListener", DialogInterface.OnCancelListener::class.java)
                .invoke(builder, cancelListener)
            try {
                builderClass.getMethod("setTitle", CharSequence::class.java).invoke(builder, title)
            } catch (_: Throwable) {
                val resId = resources.getIdentifier("uninstall_item_title", "string", packageName)
                builderClass.getMethod("setTitle", Int::class.javaPrimitiveType).invoke(builder, resId)
            }
            try {
                builderClass.getMethod("setMessageDialogType", Int::class.javaPrimitiveType)
                    .invoke(builder, 0)
            } catch (_: Throwable) {
                // Older versions may not have this option; ignore
            }
            setDialogButton(builderClass, builder, "setNegativeButton", resources, packageName,
                "cancel_action", android.R.string.cancel, negativeListener)
            setDialogButton(builderClass, builder, "setPositiveButton", resources, packageName,
                "uninstall_item_title", 0, positiveListener)

            val dialog = builderClass.getMethod("create").invoke(builder) as Dialog
            // The Builder has no setMessage (mirroring EditModeRemoveDropTarget usage);
            // MessageDialog.setMessage must be called after create; the title swallows newlines
            dialogClass.getMethod("setMessage", CharSequence::class.java).invoke(dialog, message)
            runCatching {
                // Long lists (up to 24 items) need the height restriction lifted
                dialogClass.getMethod("disableHeightRestrictions", Boolean::class.javaPrimitiveType)
                    .invoke(dialog, true)
            }
            dialog.setCanceledOnTouchOutside(true)
            runCatching { dialog.window?.setType(DIALOG_WINDOW_TYPE) }
            dialog.show()
            true
        } catch (t: Throwable) {
            logger.warn("BatchUninstall: MessageDialog reflection failed: " + t.message)
            false
        }
    }

    /** Prefer the (int resId, listener) parameter shape, retry with (CharSequence, listener) on failure. */
    private fun setDialogButton(
        builderClass: Class<*>,
        builder: Any,
        methodName: String,
        resources: Resources,
        packageName: String,
        resName: String,
        fallbackResId: Int,
        clickListener: DialogInterface.OnClickListener
    ) {
        val resId = resources.getIdentifier(resName, "string", packageName)
            .takeIf { it != 0 } ?: fallbackResId
        try {
            builderClass.getMethod(
                methodName,
                Int::class.javaPrimitiveType,
                DialogInterface.OnClickListener::class.java
            ).invoke(builder, resId, clickListener)
        } catch (_: Throwable) {
            val text = if (resId != 0) {
                runCatching { resources.getString(resId) }.getOrDefault("")
            } else ""
            builderClass.getMethod(
                methodName,
                CharSequence::class.java,
                DialogInterface.OnClickListener::class.java
            ).invoke(builder, text, clickListener)
        }
    }

    private fun showFallbackConfirmDialog(
        context: Context,
        title: CharSequence,
        message: CharSequence,
        onConfirm: Runnable
    ): Boolean {
        return try {
            val dialog = AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setCancelable(true)
                .setNegativeButton(android.R.string.cancel) { d, _ -> d.dismiss() }
                .setPositiveButton(android.R.string.ok) { d, _ ->
                    d.dismiss()
                    onConfirm.run()
                }
                .create()
            dialog.setCanceledOnTouchOutside(true)
            runCatching { dialog.window?.setType(DIALOG_WINDOW_TYPE) }
            dialog.show()
            true
        } catch (t: Throwable) {
            logger.warn("BatchUninstall: AlertDialog fallback failed: " + t.message)
            false
        }
    }

    /** Hand the packages to BatchUninstallActivity; returns false when the Intent could not be started. */
    private fun dispatchBatchUninstall(panel: ViewGroup, context: Context, packages: List<String>): Boolean {
        try {
            val intent = Intent()
            intent.setClassName(MODULE_PACKAGE, ACTIVITY_CLASS)
            intent.putStringArrayListExtra(EXTRA_PACKAGES, ArrayList(packages))
            // Auth proof: create a PendingIntent under the launcher identity and carry it
            // with the Intent. The creator is bound by the system (creatorPackage=launcher);
            // third parties can neither forge the creator nor obtain the launcher-created
            // instance. callingPackage returns null on some ROMs for cross-task launches,
            // and the referrer extra is forgeable; a PendingIntent is a reliable,
            // unfakeable credential.
            val proof = PendingIntent.getActivity(
                context,
                0,
                Intent(AUTH_PROOF_ACTION).setPackage(MODULE_PACKAGE),
                PendingIntent.FLAG_IMMUTABLE
            )
            intent.putExtra(EXTRA_PROOF, proof)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            val activity = context as? Activity
            if (activity == null) {
                logger.error("BatchUninstall: context is not an activity, dispatch aborted")
                Toast.makeText(
                    context,
                    moduleString(context, STRING_DISPATCH_FAILED, FALLBACK_DISPATCH_FAILED),
                    Toast.LENGTH_SHORT
                ).show()
                return false
            }
            activity.startActivityForResult(intent, DISPATCH_REQUEST_CODE)
            return true
        } catch (t: Throwable) {
            logger.error("BatchUninstall: failed to dispatch batch uninstall", t)
            Toast.makeText(
                context,
                moduleString(context, STRING_DISPATCH_FAILED, FALLBACK_DISPATCH_FAILED),
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
    }

    /**
     * Removes non-kept selected icons via legacy batch API or A17+ Launcher#removeItem sequence.
     */
    private fun removeSelectedIcons(panel: ViewGroup, keptItems: List<Any>, handles: PanelHandles) {
        val legacyRemoveAll = runCatching { panel.javaClass.getMethod("removeAllSelectedIcon") }.getOrNull()
        if (legacyRemoveAll != null) {
            try {
                if (keptItems.isNotEmpty()) {
                    panel.javaClass.getMethod("removeSelectedIcon", List::class.java)
                        .invoke(panel, ArrayList(keptItems))
                }
                legacyRemoveAll.invoke(panel)
            } catch (t: Throwable) {
                logger.error("BatchUninstall: failed to remove selected icons", t)
            } finally {
                runCatching {
                    handles.clearMethod?.invoke(panel)
                        ?: panel.javaClass.getMethod("clearSelectedItems").invoke(panel)
                }.onFailure { logger.warn("BatchUninstall: clearSelectedItems failed: " + it.message) }
            }
            return
        }

        try {
            val selected = handles.selectedField?.get(panel) as? ArrayList<*>
            val launcher = handles.launcherField?.get(panel)
            if (selected == null || launcher == null) {
                logger.warn("BatchUninstall: missing selectedField/launcherField for A17 remove")
                return
            }
            val toRemove = selected.filter { item -> item != null && keptItems.none { it === item } }
            if (toRemove.isEmpty()) return

            val launcherClass = launcher.javaClass
            val model = runCatching { findField(launcherClass, "mModel").get(launcher) }.getOrNull()
            model?.let { m ->
                val saveMethod = m.javaClass.methods.firstOrNull {
                    it.name == "saveItemsPosition" &&
                        it.parameterCount == 2 &&
                        it.parameterTypes[1] == Boolean::class.javaPrimitiveType
                }
                runCatching { saveMethod?.invoke(m, null, true) }
            }

            val workspace = runCatching { findField(launcherClass, "mWorkspace").get(launcher) }.getOrNull()
            val findViewByInfoMethod = workspace?.javaClass?.methods?.firstOrNull {
                it.name == "findViewByInfo" && it.parameterCount == 1
            }
            val removeItemMethod = launcherClass.methods.firstOrNull {
                it.name == "removeItem" && it.parameterCount == 4
            }

            for (item in toRemove) {
                val view = workspace?.let { ws ->
                    runCatching { findViewByInfoMethod?.invoke(ws, item) }.getOrNull()
                }
                runCatching {
                    removeItemMethod?.invoke(launcher, view, item, true, "drop in edit panel drop button.")
                }.onFailure { logger.warn("BatchUninstall: removeItem failed: ${it.message}") }
            }

            handles.clearMethod?.invoke(panel)

            if (workspace != null) {
                runCatching { workspace.javaClass.getMethod("stripEmptyScreens").invoke(workspace) }
                runCatching { workspace.javaClass.getMethod("addExtraEmptyScreens").invoke(workspace) }
                val currentPage = runCatching {
                    workspace.javaClass.getMethod("getCurrentPage").invoke(workspace) as? Int
                }.getOrNull()
                if (currentPage != null) {
                    runCatching {
                        workspace.javaClass.getMethod("setCurrentPage", Int::class.javaPrimitiveType)
                            .invoke(workspace, currentPage)
                    }
                }
            }
            runCatching { launcherClass.getMethod("autoReorderAfterMultiRemove").invoke(launcher) }
        } catch (t: Throwable) {
            logger.error("BatchUninstall: A17 removeSelectedIcons failed", t)
        } finally {
            runCatching { handles.clearMethod?.invoke(panel) }
        }
    }

    /**
     * Split the selection into root-uninstallable apps, icons to remove and installed
     * app icons left alone. A selected item becomes removable when it is not an app
     * icon, or when its package no longer resolves for the item's user.
     */
    private fun collectSelection(
        panel: View,
        context: Context,
        handles: PanelHandles
    ): SelectionPlan {
        val selectedViews = try {
            val method = handles.getSelectedViewsMethod ?: panel.javaClass.getMethod("getSelectedViews")
            @Suppress("UNCHECKED_CAST")
            method.invoke(panel) as? List<View>
        } catch (t: Throwable) {
            logger.error("BatchUninstall: getSelectedViews failed", t)
            null
        } ?: return EMPTY_PLAN
        if (selectedViews.isEmpty()) return EMPTY_PLAN

        val classLoader = panel.javaClass.classLoader ?: return EMPTY_PLAN
        val itemInfoClass = try {
            Class.forName("com.android.launcher3.model.data.ItemInfo", true, classLoader)
        } catch (t: Throwable) {
            logger.error("BatchUninstall: ItemInfo class not found", t)
            return EMPTY_PLAN
        }
        val itemTypeField = itemInfoClass.getField("itemType")
        val userField = itemInfoClass.getField("user")
        val titleField = itemInfoClass.getField("title")
        val targetComponentMethod = itemInfoClass.getMethod("getTargetComponent")
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val myUser = Process.myUserHandle()

        val targets = LinkedHashMap<String, UninstallCandidate>()
        val keptItems = ArrayList<Any>()
        val removableIcons = ArrayList<RemovableIcon>()
        var keptCount = 0
        for (view in selectedViews) {
            try {
                val info = view.tag ?: continue
                if (!itemInfoClass.isInstance(info)) continue
                val label = (titleField.get(info) as? CharSequence)?.toString().orEmpty()
                val component = targetComponentMethod.invoke(info) as? ComponentName
                val packageName = component?.packageName.orEmpty()
                val user = userField.get(info) as? UserHandle
                val action = when {
                    itemTypeField.getInt(info) != ITEM_TYPE_APPLICATION -> AppAction.REMOVE_ICON
                    user == null || component == null -> AppAction.KEEP
                    else -> resolveAppAction(launcherApps, component, user)
                }
                // Only the main user can be uninstalled from the root shell
                if (action == AppAction.UNINSTALL && user != myUser) {
                    keptItems.add(info)
                    keptCount++
                    continue
                }
                when (action) {
                    AppAction.UNINSTALL -> {
                        keptItems.add(info)
                        if (!targets.containsKey(packageName)) {
                            targets[packageName] = UninstallCandidate(label, packageName)
                        }
                    }
                    AppAction.REMOVE_ICON -> {
                        removableIcons.add(RemovableIcon(label.ifBlank { packageName }, info))
                    }
                    AppAction.KEEP -> {
                        keptItems.add(info)
                        keptCount++
                    }
                }
            } catch (t: Throwable) {
                logger.warn("BatchUninstall: failed to inspect selected view: " + t.message)
            }
        }
        logger.info(
            "BatchUninstall: ${targets.size} uninstallable package(s), " +
                "${removableIcons.size} icon(s) to remove, $keptCount kept"
        )
        return SelectionPlan(targets.values.toList(), keptItems, removableIcons)
    }

    private fun resolveAppAction(
        launcherApps: LauncherApps?,
        component: ComponentName,
        user: UserHandle
    ): AppAction {
        if (launcherApps == null) return AppAction.UNINSTALL
        return try {
            val activity = launcherApps.resolveActivity(Intent().setComponent(component), user)
                ?: return AppAction.REMOVE_ICON
            if (activity.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0) {
                AppAction.UNINSTALL
            } else {
                AppAction.KEEP
            }
        } catch (_: Throwable) {
            AppAction.KEEP
        }
    }

    private fun moduleString(hostContext: Context, resourceName: String, fallback: String): String =
        ModuleResources.getString(hostContext, resourceName, fallback, xposed, logger)

    private fun tryDeclaredMethod(owner: Class<*>, name: String, vararg params: Class<*>): Method? =
        runCatching { owner.getDeclaredMethod(name, *params).apply { isAccessible = true } }.getOrNull()

    private fun readString(module: JsonObject?, key: String): String? =
        module?.get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotEmpty() }

    private class PanelHandles(
        val clearMethod: Method?,
        val selectedField: Field?,
        val launcherField: Field?,
        val getSelectedCountMethod: Method?,
        val getSelectedViewsMethod: Method?
    )

    companion object {
        private const val MODULE_PACKAGE = "com.qimian233.ztool"
        private const val EDIT_MODE_PANEL_CLASS = "com.zui.launcher.uiextend.ZuiEditModePanel"
        private const val ACTIVITY_CLASS = "com.qimian233.ztool.uninstall.BatchUninstallActivity"
        private const val EXTRA_PACKAGES = "ztool_extra_batch_uninstall_packages"
        private const val EXTRA_PROOF = "ztool_extra_batch_uninstall_proof"
        private const val AUTH_PROOF_ACTION = "com.qimian233.ztool.action.BATCH_UNINSTALL_PROOF"
        private const val DISPATCH_REQUEST_CODE = 21001
        private const val BUTTON_TAG = "ztool_edit_mode_batch_uninstall"
        private const val CONSTRAINT_LAYOUT_LP =
            $$"androidx.constraintlayout.widget.ConstraintLayout$LayoutParams"
        private const val ITEM_TYPE_APPLICATION = 0

        private const val STRING_BUTTON = "ztool_batch_uninstall_button"
        private const val STRING_NO_APPS = "ztool_batch_uninstall_no_apps"
        private const val STRING_DIALOG_TITLE = "ztool_batch_uninstall_dialog_title"
        private const val STRING_DIALOG_MESSAGE = "ztool_batch_uninstall_dialog_message"
        private const val STRING_DIALOG_MESSAGE_ICONS = "ztool_batch_uninstall_dialog_message_icons"
        private const val STRING_DIALOG_MESSAGE_MIXED = "ztool_batch_uninstall_dialog_message_mixed"
        private const val STRING_DISPATCH_FAILED = "ztool_batch_uninstall_dispatch_failed"

        /** Matches EditModeRemoveDropTarget's confirmation dialog: TYPE_APPLICATION_OVERLAY. */
        private const val DIALOG_WINDOW_TYPE = 2038

        private val EMPTY_PLAN = SelectionPlan(emptyList(), emptyList(), emptyList())

        private val FALLBACK_BUTTON: String
            get() = if (Locale.getDefault().language == "zh") "卸载应用" else "Uninstall"
        private val FALLBACK_NO_APPS: String
            get() = if (Locale.getDefault().language == "zh") {
                "所选中内容没有可卸载的应用，也没有可移除的图标"
            } else {
                "Nothing in the selection can be uninstalled or removed"
            }
        private val FALLBACK_DIALOG_TITLE: String
            get() = if (Locale.getDefault().language == "zh") "批量卸载" else "Batch Uninstall"
        private val FALLBACK_DIALOG_MESSAGE: String
            get() = if (Locale.getDefault().language == "zh") {
                $$"将卸载以下 %1$d 个应用：\n\n%2$s"
            } else {
                $$"The following %1$d app(s) will be uninstalled:\n\n%2$s"
            }
        private val FALLBACK_DIALOG_MESSAGE_ICONS: String
            get() = if (Locale.getDefault().language == "zh") {
                $$"将从桌面移除以下 %1$d 个图标：\n\n%2$s"
            } else {
                $$"The following %1$d icon(s) will be removed from the home screen:\n\n%2$s"
            }
        private val FALLBACK_DIALOG_MESSAGE_MIXED: String
            get() = if (Locale.getDefault().language == "zh") {
                $$"将卸载以下 %1$d 个应用，并从桌面移除 %2$d 个图标：\n\n%3$s"
            } else {
                $$"The following %1$d app(s) will be uninstalled and %2$d icon(s) will be removed from the home screen:\n\n%3$s"
            }
        private val FALLBACK_DISPATCH_FAILED: String
            get() = if (Locale.getDefault().language == "zh") "无法打开 ZTool 执行卸载" else "Failed to open ZTool for uninstall"
    }
}
