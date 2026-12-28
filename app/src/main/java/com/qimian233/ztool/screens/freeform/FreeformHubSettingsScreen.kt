package com.qimian233.ztool.screens.freeform

import android.app.AppOpsManager
import android.app.Dialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import com.qimian233.ztool.data.freeform.LauncherFreeformTriggerConfig
import kotlin.math.roundToInt
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.qimian233.ztool.R
import com.qimian233.ztool.data.freeform.FreeformEdgeBubbleConfig
import com.qimian233.ztool.data.freeform.FreeformHubRepository
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.data.systemui.SystemUiMiscSettingsRepository
import com.qimian233.ztool.screens.zuisetting.floatingwindow.FloatingWindow
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.HighlightController
import com.qimian233.ztool.ui.components.LoadingDialog
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolExtendedFloatingActionButton
import com.qimian233.ztool.ui.components.ZToolRestartScopeDialogs
import com.qimian233.ztool.ui.components.ZToolScaffold
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.zToolContentWidthCap
import com.qimian233.ztool.ui.layout.zToolPagePadding
import com.qimian233.ztool.ui.components.ZToolTopAppBar
import com.qimian233.ztool.ui.components.showPlatformComposeDialog
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.utils.AppChooserDialog
import com.qimian233.ztool.utils.EmbeddingConfigManager
import com.qimian233.ztool.utils.OvCommonConfigManager
import com.qimian233.ztool.viewmodel.FreeformHubUiState
import com.qimian233.ztool.viewmodel.FreeformHubViewModel
import com.qimian233.ztool.viewmodel.SettingsDetailConfigFlashResult
import com.qimian233.ztool.viewmodel.SettingsDetailModuleResult
import com.qimian233.ztool.viewmodel.SettingsDetailOvConfigSelectionResult
import com.qimian233.ztool.viewmodel.SettingsDetailRestoreResult
import com.qimian233.ztool.data.features.FeatureDestination
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object FreeformHubCatalog : ScreenCatalog(
    route = FeatureDestination.FreeformHub.route,
    groupTitleRes = R.string.freeform_hub_app_name
) {
    val SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_THRESHOLD = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_FULLSCREEN_THRESHOLD,
        titleRes = R.string.system_ui_misc_freeform_fullscreen_threshold_title,
        summaryRes = R.string.system_ui_misc_freeform_fullscreen_threshold_summary
    )
    val SYSTEM_UI_MISC_FREEFORM_BOTTOM_EDGE_RESIZE = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_BOTTOM_EDGE_RESIZE,
        titleRes = R.string.system_ui_misc_freeform_bottom_edge_resize_title,
        summaryRes = R.string.system_ui_misc_freeform_bottom_edge_resize_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_THRESHOLD
    )
    val SYSTEM_UI_MISC_CORNER_HANDLE_AUTO_HIDE = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_CORNER_HANDLE_AUTO_HIDE,
        titleRes = R.string.system_ui_misc_corner_handle_auto_hide_title,
        summaryRes = R.string.system_ui_misc_corner_handle_auto_hide_summary
    )
    val SYSTEM_UI_MISC_FREEFORM_NO_FOREHEAD = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NO_FOREHEAD,
        titleRes = R.string.system_ui_misc_freeform_no_forehead_title,
        summaryRes = R.string.system_ui_misc_freeform_no_forehead_summary
    )
    val SYSTEM_UI_MISC_FREEFORM_FOREHEAD_COLOR_SAMPLE = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_FOREHEAD_COLOR_SAMPLE,
        titleRes = R.string.system_ui_misc_freeform_forehead_color_sample_title,
        summaryRes = R.string.system_ui_misc_freeform_forehead_color_sample_summary,
        keywords = listOf("小窗", "额头", "顶栏", "取色", "采样", "背景色", "freeform", "forehead", "color", "sample")
    )
    val SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM,
        titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_title,
        summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_summary,
        keywords = listOf("非线性动画", "物理动画", "弹簧", "贴边", "气泡", "nonlinear", "spring", "animation", "bubble")
    )
    val SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_OPEN = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_OPEN,
        titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_open_title,
        summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_open_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM,
        keywords = listOf("打开", "开启", "小窗", "非线性动画", "弹簧", "open", "launch", "spring", "freeform", "animation")
    )
    val SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_CLOSE = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_CLOSE,
        titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_close_title,
        summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_close_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM,
        keywords = listOf("关闭", "消失", "退出", "小窗", "非线性动画", "close", "vanish", "dismiss", "freeform", "animation")
    )
    val SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE,
        titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_bounds_change_title,
        summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_bounds_change_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM,
        keywords = listOf("大小", "尺寸", "位置", "缩放", "变化", "小窗", "bounds", "resize", "change", "scale", "animation")
    )
    val SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK,
        titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_snap_back_title,
        summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_snap_back_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM,
        keywords = listOf("回弹", "贴边", "边缘", "阈值", "气泡", "snap back", "bounce", "edge", "bubble", "freeform")
    )
    val SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK,
        titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_dock_title,
        summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_edge_dock_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM,
        keywords = listOf("贴边", "收起", "停靠", "气泡", "形变", "edge dock", "dock", "minimize", "bubble", "morph")
    )
    val SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE,
        titleRes = R.string.system_ui_misc_freeform_nonlinear_anim_bubble_restore_title,
        summaryRes = R.string.system_ui_misc_freeform_nonlinear_anim_bubble_restore_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM,
        keywords = listOf("气泡", "恢复", "展开", "还原", "弹簧", "bubble restore", "expand", "bubble", "spring", "morph")
    )
    val SYSTEM_UI_MISC_FREEFORM_HANDLE_MENU_ANIM = prefRow(
        pref = PreferenceKeys.SYSTEM_UI_FREEFORM_HANDLE_MENU_ANIM,
        titleRes = R.string.system_ui_misc_freeform_handle_menu_anim_title,
        keywords = listOf("控制胶囊", "胶囊", "非线性动画", "控制器", "小窗菜单", "handle menu", "control pill", "nonlinear", "animation")
    )
    val SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_WIDTH = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_FULLSCREEN_WIDTH_PERCENT,
        titleRes = R.string.system_ui_misc_freeform_fullscreen_width_title,
        summaryRes = R.string.system_ui_misc_freeform_fullscreen_width_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_THRESHOLD
    )
    val SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_HEIGHT = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_FULLSCREEN_HEIGHT_PERCENT,
        titleRes = R.string.system_ui_misc_freeform_fullscreen_height_title,
        summaryRes = R.string.system_ui_misc_freeform_fullscreen_height_summary,
        parent = SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_THRESHOLD
    )
    val FRAMEWORK_FORCE_RELATIVE_APP_FREEFORM = prefRow(
        pref = PreferenceKeys.FORCE_RELATIVE_APP_FREEFORM,
        titleRes = R.string.system_framework_force_relative_app_freeform_title
    )
    val SETTINGS_DETAIL_REMOVE_BLACKLIST = prefRow(
        pref = PreferenceKeys.REMOVE_BLACKLIST,
        titleRes = R.string.settings_embedding_setting_remove_blacklist,
        summaryRes = R.string.settings_embedding_setting_remove_blacklist_summary
    )
    val SETTINGS_DETAIL_ROLE_MODULE = row(
        id = "settings_detail_role_module",
        titleRes = R.string.settings_role_module_title,
        summaryRes = R.string.settings_role_module_summary
    )
    val SETTINGS_DETAIL_CUSTOM_LANDSCAPE_VIEW = row(
        id = "settings_detail_custom_landscape_view",
        titleRes = R.string.settings_custom_landscape_view,
        summaryRes = R.string.settings_custom_landscape_view_summary
    )
    val SETTINGS_DETAIL_CUSTOM_LANDSCAPE_RESULT = row(
        id = "settings_detail_custom_landscape_result",
        titleRes = R.string.settings_custom_landscape_result_title,
        summaryRes = R.string.settings_custom_landscape_result_summary
    )
    val SETTINGS_DETAIL_YI_SHI_JIE_RULES = row(
        id = "settings_detail_yi_shi_jie_rules",
        titleRes = R.string.settings_yi_shi_jie_rules,
        summaryRes = R.string.settings_yi_shi_jie_rules_summary
    )
    val SETTINGS_DETAIL_ZUI_FORCE_SPLIT = row(
        id = "settings_detail_zui_force_split",
        titleRes = R.string.settings_zui_force_split_title,
        summaryRes = R.string.settings_zui_force_split_summary
    )
    val SETTINGS_DETAIL_ZUI_FORCE_FREEFORM = row(
        id = "settings_detail_zui_force_freeform",
        titleRes = R.string.settings_zui_force_freeform_title,
        summaryRes = R.string.settings_zui_force_freeform_summary
    )
    val SETTINGS_DETAIL_EDGE_BUBBLE = prefRow(
        pref = PreferenceKeys.FREEFORM_EDGE_BUBBLE,
        titleRes = R.string.settings_edge_bubble_title,
        summaryRes = R.string.settings_edge_bubble_summary
    )
    val SETTINGS_DETAIL_EDGE_BUBBLE_PERCENT = prefRow(
        pref = PreferenceKeys.FREEFORM_EDGE_BUBBLE_TRIGGER_PERCENT,
        titleRes = R.string.settings_edge_bubble_trigger_percent_title,
        summaryRes = R.string.settings_edge_bubble_trigger_percent_summary
    )
    val SETTINGS_DETAIL_ZUI_FORCE_FIXED = row(
        id = "settings_detail_zui_force_fixed",
        titleRes = R.string.settings_zui_force_fixed_title,
        summaryRes = R.string.settings_zui_force_fixed_summary
    )
    val SETTINGS_DETAIL_UNLOCK_OV_COMMON_APP_LIST = prefRow(
        pref = PreferenceKeys.UNLOCK_OV_COMMON_APP_LIST,
        titleRes = R.string.settings_unlock_ov_common_app_list_title,
        summaryRes = R.string.settings_unlock_ov_common_app_list_summary
    )
    val SETTINGS_DETAIL_FLOAT_APP_MANDATORY = row(
        id = "settings_detail_float_app_mandatory",
        titleRes = R.string.settings_float_app_mandatory,
        summaryRes = R.string.settings_float_app_mandatory_summary
    )
    val SETTINGS_DETAIL_SPLIT_SCREEN_MANDATORY = prefRow(
        pref = PreferenceKeys.SPLIT_SCREEN_MANDATORY,
        titleRes = R.string.settings_split_screen_mandatory_title,
        summaryRes = R.string.settings_split_screen_mandatory_summary
    )
    val LAUNCHER_FORCE_FREEFORM_ENTRY = prefRow(
        pref = PreferenceKeys.LAUNCHER_FORCE_FREEFORM_ENTRY,
        titleRes = R.string.launcher_force_freeform_entry_title
    )
    val LAUNCHER_FREEFORM_SWIPE_TRIGGER = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TRIGGER,
        titleRes = R.string.launcher_freeform_swipe_trigger_title,
        summaryRes = R.string.launcher_freeform_swipe_trigger_summary,
        keywords = listOf("浮窗", "小窗", "松手进入浮窗", "上滑小窗", "触发区域", "QuickStep", "freeform", "swipe", "trigger")
    )
    val LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT,
        titleRes = R.string.launcher_freeform_swipe_top_percent_title,
        summaryRes = R.string.launcher_freeform_swipe_top_percent_summary,
        parent = LAUNCHER_FREEFORM_SWIPE_TRIGGER
    )
    val LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT,
        titleRes = R.string.launcher_freeform_swipe_left_percent_title,
        summaryRes = R.string.launcher_freeform_swipe_left_percent_summary,
        parent = LAUNCHER_FREEFORM_SWIPE_TRIGGER
    )
    val LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT,
        titleRes = R.string.launcher_freeform_swipe_right_percent_title,
        summaryRes = R.string.launcher_freeform_swipe_right_percent_summary,
        parent = LAUNCHER_FREEFORM_SWIPE_TRIGGER
    )
    val LAUNCHER_FREEFORM_SWIPE_ROUNDED = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_ROUNDED,
        titleRes = R.string.launcher_freeform_swipe_rounded_title,
        summaryRes = R.string.launcher_freeform_swipe_rounded_summary,
        parent = LAUNCHER_FREEFORM_SWIPE_TRIGGER,
        keywords = listOf("圆角", "圆角矩形", "浮窗", "小窗", "rounded", "corner")
    )
    val LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS = prefRow(
        pref = PreferenceKeys.LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS_DP,
        titleRes = R.string.launcher_freeform_swipe_corner_radius_title,
        summaryRes = R.string.launcher_freeform_swipe_corner_radius_summary,
        parent = LAUNCHER_FREEFORM_SWIPE_ROUNDED,
        keywords = listOf("圆角", "半径", "radius", "corner")
    )
}

/** Consolidated small-window settings hub with per-scope and system-reboot restart dispatch. */
@Composable
fun FreeformHubSettingsRoute(
    title: String,
    onBack: () -> Unit,
    onOpenStrategySearch: () -> Unit,
    targetId: String? = null
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = context as? android.app.Activity
    val owner = LocalViewModelStoreOwner.current
        ?: error("FreeformHubSettingsRoute requires a ViewModelStoreOwner")
    val viewModel = remember(owner) {
        ViewModelProvider(
            owner,
            FreeformHubViewModelFactory(FreeformHubRepository(context.applicationContext))
        )[FreeformHubViewModel::class.java]
    }

    val gotItButtonText = stringResource(R.string.settings_got_it_button)
    val savingConfigText = stringResource(R.string.settings_saving_config)
    val saveSuccessTitleText = stringResource(R.string.settings_success_title)
    val saveSuccessMessageText = stringResource(R.string.settings_save_success_message)
    val errorTitleText = stringResource(R.string.common_error_title)
    val errorPrefixText = stringResource(R.string.common_error_prefix)
    val configSuffixText = stringResource(R.string.settings_config_suffix)
    val tipTitleText = stringResource(R.string.settings_tip_title)
    val installModuleFirstText = stringResource(R.string.settings_install_module_first)
    val flashingConfigText = stringResource(R.string.settings_flashing_config)
    val confirmRestoreTitleText = stringResource(R.string.settings_confirm_restore_title)
    val confirmRestoreMessageText = stringResource(R.string.settings_confirm_restore_message)
    val confirmButtonText = stringResource(R.string.settings_confirm_button)
    val restartNoText = stringResource(R.string.common_restart_no)
    val restoringModuleText = stringResource(R.string.settings_restoring_module)
    val restoreSuccessMessageText = stringResource(R.string.settings_restore_success_message)
    val installingModuleText = stringResource(R.string.settings_installing_module)
    val removingModuleText = stringResource(R.string.settings_removing_module)
    val installSuccessText = stringResource(R.string.settings_install_success_message)
    val removeSuccessText = stringResource(R.string.settings_remove_success_message)
    val zuiForceSplitTitleText = stringResource(R.string.settings_zui_force_split_title)
    val zuiForceFreeformTitleText = stringResource(R.string.settings_zui_force_freeform_title)
    val zuiForceFixedTitleText = stringResource(R.string.settings_zui_force_fixed_title)

    var floatingWindow by remember { mutableStateOf<FloatingWindow?>(null) }
    var loadingDialog by remember { mutableStateOf<LoadingDialog?>(null) }

    fun showMessageDialog(dialogTitle: String, message: String) {
        if (activity == null) return
        showPlatformComposeDialog(activity, width = ViewGroup.LayoutParams.WRAP_CONTENT) { dialog ->
            SimpleMessageDialogContent(
                title = dialogTitle,
                message = message,
                confirmText = gotItButtonText,
                onConfirm = { dialog.dismiss() }
            )
        }
    }

    fun showConfirmDialog(
        dialogTitle: String,
        message: String,
        confirmText: String,
        dismissText: String,
        onConfirm: () -> Unit
    ) {
        if (activity == null) return
        showPlatformComposeDialog(activity, width = ViewGroup.LayoutParams.WRAP_CONTENT) { dialog ->
            SimpleMessageDialogContent(
                title = dialogTitle,
                message = message,
                confirmText = confirmText,
                dismissText = dismissText,
                onConfirm = {
                    dialog.dismiss()
                    onConfirm()
                },
                onDismiss = { dialog.dismiss() }
            )
        }
    }

    fun showComposeDialog(content: @Composable () -> Unit): Dialog? {
        return activity?.let {
            showPlatformComposeDialog(it, width = ViewGroup.LayoutParams.WRAP_CONTENT) {
                content()
            }
        }
    }

    fun hideFloatingWindow() {
        floatingWindow?.hide()
        if (floatingWindow != null) {
            floatingWindow = null
            Toast.makeText(
                context,
                R.string.settings_floating_window_closed,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun showFloatingWindow() {
        val hostActivity = activity as? androidx.activity.ComponentActivity ?: return
        if (floatingWindow != null) {
            hideFloatingWindow()
            return
        }
        floatingWindow = FloatingWindow.create(hostActivity)
        Toast.makeText(
            context,
            R.string.settings_floating_window_started,
            Toast.LENGTH_SHORT
        ).show()
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(android.content.Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    lateinit var requestOverlayPermission: () -> Unit
    fun startFloatingWindow() {
        if (!Settings.canDrawOverlays(context)) {
            requestOverlayPermission()
            return
        }
        if (!hasUsageStatsPermission()) {
            Toast.makeText(
                context,
                R.string.settings_request_usage_stats_permission,
                Toast.LENGTH_LONG
            ).show()
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            return
        }
        showFloatingWindow()
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            startFloatingWindow()
        } else {
            Toast.makeText(
                context,
                R.string.settings_overlay_permission_denied,
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    requestOverlayPermission = {
        overlayPermissionLauncher.launch(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                "package:${context.packageName}".toUri()
            )
        )
    }

    fun saveOvConfig(
        configMap: MutableMap<String, OvCommonConfigManager.AppConfig>,
        selectedApps: List<AppChooserDialog.AppInfo>,
        mode: Int
    ) {
        loadingDialog = LoadingDialog(context).also { it.show(savingConfigText) }
        viewModel.saveOvConfig(
            configMap = configMap,
            selectedPackages = selectedApps.map { it.packageName },
            mode = mode
        ) { result ->
            activity?.runOnUiThread {
                loadingDialog?.dismiss()
                if (result == "success") {
                    showMessageDialog(saveSuccessTitleText, saveSuccessMessageText)
                } else {
                    showMessageDialog(errorTitleText, errorPrefixText + result)
                }
            }
        }
    }

    fun showConfigSelectionDialog(configs: List<EmbeddingConfigManager.ConfigFileInfo>) {
        if (activity == null) return
        if (configs.isEmpty()) {
            Toast.makeText(context, R.string.settings_no_config_files_prompt, Toast.LENGTH_SHORT).show()
            return
        }
        val flashedConfigs = viewModel.loadFlashedConfigs()
        lateinit var dialog: Dialog
        val shownDialog = showComposeDialog {
            EmbeddingConfigSelectionDialogContent(
                configs = configs,
                flashedConfigs = flashedConfigs,
                configLabel = { config ->
                    config.timestamp + " " + config.appName + configSuffixText
                },
                onAlreadyFlashedClick = {
                    Toast.makeText(
                        context,
                        R.string.settings_config_already_flashed,
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onDelete = { selectedConfigs ->
                    val count = viewModel.deleteEmbeddingConfigs(selectedConfigs, flashedConfigs)
                    Toast.makeText(
                        context,
                        resources.getString(R.string.settings_delete_success, count),
                        Toast.LENGTH_SHORT
                    ).show()
                    dialog.dismiss()
                    showConfigSelectionDialog(viewModel.loadEmbeddingConfigFiles())
                },
                onFlash = { selectedConfigs ->
                    dialog.dismiss()
                    if (!viewModel.uiState.value.moduleEnabled) {
                        showMessageDialog(tipTitleText, installModuleFirstText)
                        return@EmbeddingConfigSelectionDialogContent
                    }
                    loadingDialog = LoadingDialog(context).also { it.show(flashingConfigText) }
                    viewModel.flashEmbeddingConfigs(selectedConfigs) { result ->
                        activity.runOnUiThread {
                            loadingDialog?.dismiss()
                            when (result) {
                                SettingsDetailConfigFlashResult.Success ->
                                    showMessageDialog(saveSuccessTitleText, saveSuccessMessageText)

                                is SettingsDetailConfigFlashResult.Failure -> showMessageDialog(
                                    errorTitleText,
                                    resources.getString(
                                        R.string.settings_flash_failed_message,
                                        result.message
                                    )
                                )
                            }
                        }
                    }
                },
                onRestore = {
                    dialog.dismiss()
                    showConfirmDialog(
                        dialogTitle = confirmRestoreTitleText,
                        message = confirmRestoreMessageText,
                        confirmText = confirmButtonText,
                        dismissText = restartNoText
                    ) {
                        loadingDialog = LoadingDialog(context).also { it.show(restoringModuleText) }
                        viewModel.restoreOriginalModule { result ->
                            activity.runOnUiThread {
                                loadingDialog?.dismiss()
                                when (result) {
                                    SettingsDetailRestoreResult.Success -> showMessageDialog(
                                        saveSuccessTitleText,
                                        restoreSuccessMessageText
                                    )

                                    is SettingsDetailRestoreResult.Failure -> showMessageDialog(
                                        errorTitleText,
                                        result.message
                                    )
                                }
                            }
                        }
                    }
                },
                onCancel = { dialog.dismiss() }
            )
        }
        if (shownDialog != null) {
            dialog = shownDialog
        }
    }

    fun openOvConfigDialog(mode: Int, dialogTitle: String) {
        if (activity == null) return
        viewModel.loadOvConfigSelection(mode) { result ->
            activity.runOnUiThread {
                when (result) {
                    is SettingsDetailOvConfigSelectionResult.Success -> AppChooserDialog.show(
                        activity,
                        result.selection.allPackages,
                        result.selection.selectedPackages,
                        dialogTitle,
                        object : AppChooserDialog.AppSelectionCallback {
                            override fun onSelected(selectedApps: List<AppChooserDialog.AppInfo>) {
                                saveOvConfig(result.selection.configMap, selectedApps, mode)
                            }

                            override fun onCancel() = Unit
                        }
                    )

                    is SettingsDetailOvConfigSelectionResult.Failure -> showMessageDialog(
                        errorTitleText,
                        errorPrefixText + result.message
                    )
                }
            }
        }
    }

    fun handleModuleSwitch(isChecked: Boolean) {
        if (activity == null) return
        loadingDialog = LoadingDialog(context).also {
            it.show(if (isChecked) installingModuleText else removingModuleText)
        }
        viewModel.setModuleEnabled(isChecked) { result ->
            activity.runOnUiThread {
                loadingDialog?.dismiss()
                when (result) {
                    SettingsDetailModuleResult.AlreadyEnabled -> Unit
                    is SettingsDetailModuleResult.Success -> showMessageDialog(
                        tipTitleText,
                        if (result.enabled) installSuccessText else removeSuccessText
                    )

                    is SettingsDetailModuleResult.Failure -> showMessageDialog(
                        errorTitleText,
                        if (result.requestedEnabled) {
                            resources.getString(
                                R.string.settings_install_failed_message,
                                result.message
                            )
                        } else {
                            resources.getString(
                                R.string.settings_remove_failed_message,
                                result.message
                            )
                        }
                    )
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.loadSettings()
    }

    DisposableEffect(Unit) {
        onDispose {
            loadingDialog?.dismiss()
            floatingWindow?.hide()
        }
    }

    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val highlightRegistry = remember { HighlightAnchorRegistry() }

    val restartScopes = remember {
        listOf(
            ScopeKeys.SETTINGS,
            ScopeKeys.SYSTEM_UI,
            ScopeKeys.LAUNCHER,
            ScopeKeys.SYSTEM_SERVER
        )
    }

    HighlightController(
        highlightTargetId = targetId,
        scrollState = scrollState,
        registry = highlightRegistry,
        onConsumed = { }
    ) {
        FreeformHubSettingsScreen(
            title = title,
            state = uiState,
            onBack = onBack,
            onRemoveBlacklistChanged = viewModel::setRemoveBlacklist,
            onUnlockOvCommonAppListChanged = viewModel::setUnlockOvCommonAppList,
            onModuleEnabledChanged = ::handleModuleSwitch,
            onStartFloatingWindow = ::startFloatingWindow,
            onOpenConfigSelection = {
                showConfigSelectionDialog(viewModel.loadEmbeddingConfigFiles())
            },
            onOpenStrategySearch = onOpenStrategySearch,
            onZuiForceSplit = {
                openOvConfigDialog(
                    OvCommonConfigManager.MODE_SPLIT_SCREEN,
                    zuiForceSplitTitleText
                )
            },
            onZuiForceFreeform = {
                openOvConfigDialog(
                    OvCommonConfigManager.MODE_FREEFORM_FREE,
                    zuiForceFreeformTitleText
                )
            },
            onZuiForceFixed = {
                openOvConfigDialog(
                    OvCommonConfigManager.MODE_FREEFORM_FIXED,
                    zuiForceFixedTitleText
                )
            },
            onEdgeBubbleChanged = viewModel::setEdgeBubbleEnabled,
            onEdgeBubbleTriggerPercentChanged = viewModel::setEdgeBubbleTriggerPercent,
            onFloatMandatoryChanged = viewModel::setFloatMandatory,
            onSplitScreenMandatoryChanged = viewModel::setSplitScreenMandatory,
            onFreeformFullscreenThresholdChanged = viewModel::setFreeformFullscreenThreshold,
            onFreeformFullscreenWidthPercentChanged = viewModel::setFreeformFullscreenWidthPercent,
            onFreeformFullscreenHeightPercentChanged = viewModel::setFreeformFullscreenHeightPercent,
            onFreeformBottomEdgeResizeChanged = viewModel::setFreeformBottomEdgeResize,
            onCornerHandleAutoHideChanged = viewModel::setCornerHandleAutoHide,
            onFreeformNoForeheadChanged = viewModel::setFreeformNoForehead,
            onFreeformForeheadColorSampleChanged = viewModel::setFreeformForeheadColorSample,
            onFreeformNonlinearAnimChanged = viewModel::setFreeformNonlinearAnim,
            onFreeformNonlinearAnimOpenChanged = viewModel::setFreeformNonlinearAnimOpen,
            onFreeformNonlinearAnimCloseChanged = viewModel::setFreeformNonlinearAnimClose,
            onFreeformNonlinearAnimBoundsChangeChanged = viewModel::setFreeformNonlinearAnimBoundsChange,
            onFreeformNonlinearAnimEdgeSnapBackChanged = viewModel::setFreeformNonlinearAnimEdgeSnapBack,
            onFreeformNonlinearAnimEdgeDockChanged = viewModel::setFreeformNonlinearAnimEdgeDock,
            onFreeformNonlinearAnimBubbleRestoreChanged = viewModel::setFreeformNonlinearAnimBubbleRestore,
            onFreeformHandleMenuAnimChanged = viewModel::setFreeformHandleMenuAnim,
            onForceFreeformEntryChanged = viewModel::setForceFreeformEntry,
            onFreeformSwipeTriggerChanged = viewModel::setFreeformSwipeTrigger,
            onFreeformSwipeTopPercentChanged = viewModel::setFreeformSwipeTopPercent,
            onFreeformSwipeLeftPercentChanged = viewModel::setFreeformSwipeLeftPercent,
            onFreeformSwipeRightPercentChanged = viewModel::setFreeformSwipeRightPercent,
            onFreeformSwipeRoundedChanged = viewModel::setFreeformSwipeRounded,
            onFreeformSwipeCornerRadiusDpChanged = viewModel::setFreeformSwipeCornerRadiusDp,
            onForceRelativeAppFreeformChanged = viewModel::setForceRelativeAppFreeform,
            onRestartScope = { viewModel.showRestartScopeDialog(restartScopes) },
            scrollState = scrollState,
            highlightRegistry = highlightRegistry
        )
    }

    ZToolRestartScopeDialogs(
        scopes = restartScopes,
        state = uiState.restartState,
        onToggleScope = viewModel::toggleRestartScope,
        onConfirmSelection = viewModel::confirmRestartSelection,
        onDismissScopeDialog = viewModel::dismissRestartScopeDialog,
        onConfirmSystemReboot = viewModel::restartSystem,
        onDismissSystemDialog = viewModel::dismissRestartSystemDialog
    )
}

private class FreeformHubViewModelFactory(
    private val repository: FreeformHubRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FreeformHubViewModel::class.java)) {
            return FreeformHubViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun FreeformHubSettingsScreen(
    title: String,
    state: FreeformHubUiState,
    onBack: () -> Unit,
    onRemoveBlacklistChanged: (Boolean) -> Unit,
    onUnlockOvCommonAppListChanged: (Boolean) -> Unit,
    onModuleEnabledChanged: (Boolean) -> Unit,
    onStartFloatingWindow: () -> Unit,
    onOpenConfigSelection: () -> Unit,
    onOpenStrategySearch: () -> Unit,
    onZuiForceSplit: () -> Unit,
    onZuiForceFreeform: () -> Unit,
    onZuiForceFixed: () -> Unit,
    onEdgeBubbleChanged: (Boolean) -> Unit,
    onEdgeBubbleTriggerPercentChanged: (Int) -> Unit,
    onFloatMandatoryChanged: (Boolean) -> Unit,
    onSplitScreenMandatoryChanged: (Boolean) -> Unit,
    onFreeformFullscreenThresholdChanged: (Boolean) -> Unit,
    onFreeformFullscreenWidthPercentChanged: (Int) -> Unit,
    onFreeformFullscreenHeightPercentChanged: (Int) -> Unit,
    onFreeformBottomEdgeResizeChanged: (Boolean) -> Unit,
    onCornerHandleAutoHideChanged: (Boolean) -> Unit,
    onFreeformNoForeheadChanged: (Boolean) -> Unit,
    onFreeformForeheadColorSampleChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimOpenChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimCloseChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimBoundsChangeChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimEdgeSnapBackChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimEdgeDockChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimBubbleRestoreChanged: (Boolean) -> Unit,
    onFreeformHandleMenuAnimChanged: (Boolean) -> Unit,
    onForceFreeformEntryChanged: (Boolean) -> Unit,
    onFreeformSwipeTriggerChanged: (Boolean) -> Unit,
    onFreeformSwipeTopPercentChanged: (Int) -> Unit,
    onFreeformSwipeLeftPercentChanged: (Int) -> Unit,
    onFreeformSwipeRightPercentChanged: (Int) -> Unit,
    onFreeformSwipeRoundedChanged: (Boolean) -> Unit,
    onFreeformSwipeCornerRadiusDpChanged: (Int) -> Unit,
    onForceRelativeAppFreeformChanged: (Boolean) -> Unit,
    onRestartScope: () -> Unit,
    scrollState: ScrollState,
    highlightRegistry: HighlightAnchorRegistry
) {
    ZToolScaffold(
        topBar = {
            ZToolTopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = ZToolIcons.ArrowBack,
                            contentDescription = null
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ZToolExtendedFloatingActionButton(
                onClick = onRestartScope,
                icon = { Icon(ZToolIcons.Refresh, contentDescription = null) },
                text = { Text(stringResource(R.string.freeform_hub_restart_button)) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .zToolContentWidthCap()
                    .verticalScroll(scrollState)
                    .zToolPagePadding()
            ) {
                ZToolSettingsList(
                    sections = freeformHubSections(
                        state = state,
                        onRemoveBlacklistChanged = onRemoveBlacklistChanged,
                        onUnlockOvCommonAppListChanged = onUnlockOvCommonAppListChanged,
                        onModuleEnabledChanged = onModuleEnabledChanged,
                        onStartFloatingWindow = onStartFloatingWindow,
                        onOpenConfigSelection = onOpenConfigSelection,
                        onOpenStrategySearch = onOpenStrategySearch,
                        onZuiForceSplit = onZuiForceSplit,
                        onZuiForceFreeform = onZuiForceFreeform,
                        onZuiForceFixed = onZuiForceFixed,
                        onEdgeBubbleChanged = onEdgeBubbleChanged,
                        onEdgeBubbleTriggerPercentChanged = onEdgeBubbleTriggerPercentChanged,
                        onFloatMandatoryChanged = onFloatMandatoryChanged,
                        onSplitScreenMandatoryChanged = onSplitScreenMandatoryChanged,
                        onFreeformFullscreenThresholdChanged = onFreeformFullscreenThresholdChanged,
                        onFreeformFullscreenWidthPercentChanged = onFreeformFullscreenWidthPercentChanged,
                        onFreeformFullscreenHeightPercentChanged = onFreeformFullscreenHeightPercentChanged,
                        onFreeformBottomEdgeResizeChanged = onFreeformBottomEdgeResizeChanged,
                        onCornerHandleAutoHideChanged = onCornerHandleAutoHideChanged,
                        onFreeformNoForeheadChanged = onFreeformNoForeheadChanged,
                        onFreeformForeheadColorSampleChanged = onFreeformForeheadColorSampleChanged,
                        onFreeformNonlinearAnimChanged = onFreeformNonlinearAnimChanged,
                        onFreeformNonlinearAnimOpenChanged = onFreeformNonlinearAnimOpenChanged,
                        onFreeformNonlinearAnimCloseChanged = onFreeformNonlinearAnimCloseChanged,
                        onFreeformNonlinearAnimBoundsChangeChanged = onFreeformNonlinearAnimBoundsChangeChanged,
                        onFreeformNonlinearAnimEdgeSnapBackChanged = onFreeformNonlinearAnimEdgeSnapBackChanged,
                        onFreeformNonlinearAnimEdgeDockChanged = onFreeformNonlinearAnimEdgeDockChanged,
                        onFreeformNonlinearAnimBubbleRestoreChanged = onFreeformNonlinearAnimBubbleRestoreChanged,
                        onFreeformHandleMenuAnimChanged = onFreeformHandleMenuAnimChanged,
                        onForceFreeformEntryChanged = onForceFreeformEntryChanged,
                        onFreeformSwipeTriggerChanged = onFreeformSwipeTriggerChanged,
                        onFreeformSwipeTopPercentChanged = onFreeformSwipeTopPercentChanged,
                        onFreeformSwipeLeftPercentChanged = onFreeformSwipeLeftPercentChanged,
                        onFreeformSwipeRightPercentChanged = onFreeformSwipeRightPercentChanged,
                        onFreeformSwipeRoundedChanged = onFreeformSwipeRoundedChanged,
                        onFreeformSwipeCornerRadiusDpChanged = onFreeformSwipeCornerRadiusDpChanged,
                        onForceRelativeAppFreeformChanged = onForceRelativeAppFreeformChanged,
                    ),
                    bottomPadding = 96.dp,
                    highlightRegistry = highlightRegistry
                )
            }
        }
    }
}

@Composable
private fun freeformHubSections(
    state: FreeformHubUiState,
    onRemoveBlacklistChanged: (Boolean) -> Unit,
    onUnlockOvCommonAppListChanged: (Boolean) -> Unit,
    onModuleEnabledChanged: (Boolean) -> Unit,
    onStartFloatingWindow: () -> Unit,
    onOpenConfigSelection: () -> Unit,
    onOpenStrategySearch: () -> Unit,
    onZuiForceSplit: () -> Unit,
    onZuiForceFreeform: () -> Unit,
    onZuiForceFixed: () -> Unit,
    onEdgeBubbleChanged: (Boolean) -> Unit,
    onEdgeBubbleTriggerPercentChanged: (Int) -> Unit,
    onFloatMandatoryChanged: (Boolean) -> Unit,
    onSplitScreenMandatoryChanged: (Boolean) -> Unit,
    onFreeformFullscreenThresholdChanged: (Boolean) -> Unit,
    onFreeformFullscreenWidthPercentChanged: (Int) -> Unit,
    onFreeformFullscreenHeightPercentChanged: (Int) -> Unit,
    onFreeformBottomEdgeResizeChanged: (Boolean) -> Unit,
    onCornerHandleAutoHideChanged: (Boolean) -> Unit,
    onFreeformNoForeheadChanged: (Boolean) -> Unit,
    onFreeformForeheadColorSampleChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimOpenChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimCloseChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimBoundsChangeChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimEdgeSnapBackChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimEdgeDockChanged: (Boolean) -> Unit,
    onFreeformNonlinearAnimBubbleRestoreChanged: (Boolean) -> Unit,
    onFreeformHandleMenuAnimChanged: (Boolean) -> Unit,
    onForceFreeformEntryChanged: (Boolean) -> Unit,
    onFreeformSwipeTriggerChanged: (Boolean) -> Unit,
    onFreeformSwipeTopPercentChanged: (Int) -> Unit,
    onFreeformSwipeLeftPercentChanged: (Int) -> Unit,
    onFreeformSwipeRightPercentChanged: (Int) -> Unit,
    onFreeformSwipeRoundedChanged: (Boolean) -> Unit,
    onFreeformSwipeCornerRadiusDpChanged: (Int) -> Unit,
    onForceRelativeAppFreeformChanged: (Boolean) -> Unit,
): List<SettingSection> {
    return buildList {
        add(
            SettingSection(
                title = stringResource(R.string.settings_embedding_setting_title),
                items = listOf(
                    FreeformHubCatalog.SETTINGS_DETAIL_REMOVE_BLACKLIST.switchItem(
                        checked = state.removeBlacklist,
                        onCheckedChange = onRemoveBlacklistChanged
                    ),
                    FreeformHubCatalog.SETTINGS_DETAIL_ROLE_MODULE.switchItem(
                        checked = state.moduleEnabled,
                        onCheckedChange = onModuleEnabledChanged
                    ),
                    freeformHubActionItem(
                        key = FreeformHubCatalog.SETTINGS_DETAIL_CUSTOM_LANDSCAPE_VIEW.id,
                        title = stringResource(R.string.settings_custom_landscape_view),
                        summary = stringResource(R.string.settings_custom_landscape_view_summary),
                        onClick = onStartFloatingWindow,
                        icon = {
                            Icon(
                                imageVector = ZToolIcons.OpenInNew,
                                contentDescription = null,
                                tint = LocalZToolColorScheme.current.onSurfaceVariant
                            )
                        }
                    ),
                    freeformHubActionItem(
                        key = FreeformHubCatalog.SETTINGS_DETAIL_CUSTOM_LANDSCAPE_RESULT.id,
                        title = stringResource(R.string.settings_custom_landscape_result_title),
                        summary = stringResource(R.string.settings_custom_landscape_result_summary),
                        onClick = onOpenConfigSelection
                    ),
                    freeformHubActionItem(
                        key = FreeformHubCatalog.SETTINGS_DETAIL_YI_SHI_JIE_RULES.id,
                        title = stringResource(R.string.settings_yi_shi_jie_rules),
                        summary = stringResource(R.string.settings_yi_shi_jie_rules_summary),
                        onClick = onOpenStrategySearch
                    )
                )
            )
        )

        add(
            SettingSection(
                title = stringResource(
                    if (state.showZuiForceConfig) {
                        R.string.settings_zui_force_config_title
                    } else {
                        R.string.settings_embedding_title
                    }
                ),
                items = if (state.showZuiForceConfig) {
                    val forceConfigEditorSupported = Build.VERSION.SDK_INT <= Build.VERSION_CODES.BAKLAVA
                    val forceConfigNativeSummary =
                        stringResource(R.string.settings_zui_force_config_native_summary)
                    buildList {
                        if (forceConfigEditorSupported) {
                            add(
                                SettingItem.Custom(
                                    key = "deco_freeform_hub_force_config_summary",
                                    content = {
                                        Text(
                                            text = stringResource(R.string.settings_zui_force_config_summary),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LocalZToolColorScheme.current.onSurfaceVariant,
                                            modifier = Modifier.padding(
                                                horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
                                                vertical = 8.dp
                                            )
                                        )
                                    }
                                )
                            )
                            if (state.forceFreeformEntryHookEnabled) {
                                add(
                                    SettingItem.Custom(
                                        key = "deco_freeform_hub_force_config_hook_warning",
                                        content = {
                                            Text(
                                                text = stringResource(
                                                    R.string.settings_zui_force_config_hook_warning
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = LocalZToolColorScheme.current.onSurfaceVariant,
                                                modifier = Modifier.padding(
                                                    horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
                                                    vertical = 8.dp
                                                )
                                            )
                                        }
                                    )
                                )
                            }
                        }
                        add(
                            freeformHubActionItem(
                                key = FreeformHubCatalog.SETTINGS_DETAIL_ZUI_FORCE_SPLIT.id,
                                title = stringResource(R.string.settings_zui_force_split_title),
                                summary = stringResource(R.string.settings_zui_force_split_summary),
                                maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                                unsupportedHint = forceConfigNativeSummary,
                                onClick = onZuiForceSplit
                            )
                        )
                        add(
                            freeformHubActionItem(
                                key = FreeformHubCatalog.SETTINGS_DETAIL_ZUI_FORCE_FREEFORM.id,
                                title = stringResource(R.string.settings_zui_force_freeform_title),
                                summary = stringResource(R.string.settings_zui_force_freeform_summary),
                                maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                                unsupportedHint = forceConfigNativeSummary,
                                onClick = onZuiForceFreeform
                            )
                        )
                        add(
                            freeformHubActionItem(
                                key = FreeformHubCatalog.SETTINGS_DETAIL_ZUI_FORCE_FIXED.id,
                                title = stringResource(R.string.settings_zui_force_fixed_title),
                                summary = stringResource(R.string.settings_zui_force_fixed_summary),
                                maxSdkVersion = Build.VERSION_CODES.BAKLAVA,
                                unsupportedHint = forceConfigNativeSummary,
                                onClick = onZuiForceFixed
                            )
                        )
                        add(
                            FreeformHubCatalog.SETTINGS_DETAIL_UNLOCK_OV_COMMON_APP_LIST.switchItem(
                                checked = state.unlockOvCommonAppList,
                                onCheckedChange = onUnlockOvCommonAppListChanged,
                                minSdkVersion = Build.VERSION_CODES.BAKLAVA
                            )
                        )
                        add(
                            FreeformHubCatalog.SETTINGS_DETAIL_EDGE_BUBBLE.switchItem(
                                checked = state.edgeBubbleEnabled,
                                onCheckedChange = onEdgeBubbleChanged
                            )
                        )
                        if (state.edgeBubbleEnabled) {
                            add(
                                FreeformHubCatalog.SETTINGS_DETAIL_EDGE_BUBBLE_PERCENT.sliderItem(
                                    value = state.edgeBubbleTriggerPercent.toFloat(),
                                    valueText = stringResource(
                                        R.string.settings_edge_bubble_trigger_percent_label,
                                        state.edgeBubbleTriggerPercent
                                    ),
                                    valueRange = FreeformEdgeBubbleConfig.TRIGGER_PERCENT_MIN.toFloat()..
                                            FreeformEdgeBubbleConfig.TRIGGER_PERCENT_MAX.toFloat(),
                                    steps = (FreeformEdgeBubbleConfig.TRIGGER_PERCENT_MAX -
                                        FreeformEdgeBubbleConfig.TRIGGER_PERCENT_MIN) /
                                        FreeformEdgeBubbleConfig.TRIGGER_PERCENT_STEP - 1,
                                    onValueChange = {
                                        onEdgeBubbleTriggerPercentChanged(it.toInt())
                                    }
                                )
                            )
                            add(
                                SettingItem.Custom(
                                    key = "deco_freeform_hub_edge_bubble_hint",
                                    content = {
                                        Text(
                                            text = stringResource(R.string.settings_edge_bubble_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LocalZToolColorScheme.current.onSurfaceVariant,
                                            modifier = Modifier.padding(
                                                horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
                                                vertical = 8.dp
                                            )
                                        )
                                    }
                                )
                            )
                        }
                    }
                } else {
                    listOf(
                        FreeformHubCatalog.SETTINGS_DETAIL_FLOAT_APP_MANDATORY.switchItem(
                            checked = state.floatMandatory,
                            onCheckedChange = onFloatMandatoryChanged,
                            maxSdkVersion = Build.VERSION_CODES.BAKLAVA
                        ),
                        FreeformHubCatalog.SETTINGS_DETAIL_SPLIT_SCREEN_MANDATORY.switchItem(
                            checked = state.splitScreenMandatory,
                            onCheckedChange = onSplitScreenMandatoryChanged,
                            maxSdkVersion = Build.VERSION_CODES.BAKLAVA
                        )
                    )
                }
            )
        )

        add(
            SettingSection(
                title = stringResource(R.string.freeform_hub_system_ui_title),
                items = buildList {
                    add(
                        FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_THRESHOLD.switchItem(
                            checked = state.freeformFullscreenThreshold,
                            onCheckedChange = onFreeformFullscreenThresholdChanged
                        )
                    )
                    if (state.freeformFullscreenThreshold) {
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_BOTTOM_EDGE_RESIZE.switchItem(
                                checked = state.freeformBottomEdgeResize,
                                onCheckedChange = onFreeformBottomEdgeResizeChanged
                            )
                        )
                        add(
                            SettingItem.Custom(
                                key = "deco_freeform_hub_fullscreen_preview",
                                content = {
                                    FreeformFullscreenPreview(
                                        widthPercent = state.freeformFullscreenWidthPercent,
                                        heightPercent = state.freeformFullscreenHeightPercent
                                    )
                                }
                            )
                        )
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_WIDTH.sliderItem(
                                value = state.freeformFullscreenWidthPercent.toFloat(),
                                valueText = stringResource(
                                    R.string.system_ui_misc_freeform_fullscreen_percent_label,
                                    state.freeformFullscreenWidthPercent
                                ),
                                valueRange = SystemUiMiscSettingsRepository.FREEFORM_FULLSCREEN_PERCENT_MIN.toFloat()..
                                    SystemUiMiscSettingsRepository.FREEFORM_FULLSCREEN_PERCENT_MAX.toFloat(),
                                steps = 9,
                                onValueChange = {
                                    onFreeformFullscreenWidthPercentChanged(it.toInt())
                                }
                            )
                        )
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_FULLSCREEN_HEIGHT.sliderItem(
                                value = state.freeformFullscreenHeightPercent.toFloat(),
                                valueText = stringResource(
                                    R.string.system_ui_misc_freeform_fullscreen_percent_label,
                                    state.freeformFullscreenHeightPercent
                                ),
                                valueRange = SystemUiMiscSettingsRepository.FREEFORM_FULLSCREEN_PERCENT_MIN.toFloat()..
                                    SystemUiMiscSettingsRepository.FREEFORM_FULLSCREEN_PERCENT_MAX.toFloat(),
                                steps = 9,
                                onValueChange = {
                                    onFreeformFullscreenHeightPercentChanged(it.toInt())
                                }
                            )
                        )
                    }
                    add(
                        FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NO_FOREHEAD.switchItem(
                            checked = state.freeformNoForehead,
                            onCheckedChange = onFreeformNoForeheadChanged
                        )
                    )
                    add(
                        FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_FOREHEAD_COLOR_SAMPLE.switchItem(
                            checked = state.freeformForeheadColorSample,
                            onCheckedChange = onFreeformForeheadColorSampleChanged
                        )
                    )
                    add(
                        FreeformHubCatalog.SYSTEM_UI_MISC_CORNER_HANDLE_AUTO_HIDE.switchItem(
                            checked = state.cornerHandleAutoHide,
                            onCheckedChange = onCornerHandleAutoHideChanged
                        )
                    )
                    add(
                        FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM.switchItem(
                            checked = state.freeformNonlinearAnim,
                            onCheckedChange = onFreeformNonlinearAnimChanged
                        )
                    )
                    if (state.freeformNonlinearAnim) {
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_OPEN.switchItem(
                                checked = state.freeformNonlinearAnimOpen,
                                onCheckedChange = onFreeformNonlinearAnimOpenChanged
                            )
                        )
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_CLOSE.switchItem(
                                checked = state.freeformNonlinearAnimClose,
                                onCheckedChange = onFreeformNonlinearAnimCloseChanged
                            )
                        )
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_BOUNDS_CHANGE.switchItem(
                                checked = state.freeformNonlinearAnimBoundsChange,
                                onCheckedChange = onFreeformNonlinearAnimBoundsChangeChanged
                            )
                        )
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_EDGE_SNAP_BACK.switchItem(
                                checked = state.freeformNonlinearAnimEdgeSnapBack,
                                onCheckedChange = onFreeformNonlinearAnimEdgeSnapBackChanged
                            )
                        )
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_EDGE_DOCK.switchItem(
                                checked = state.freeformNonlinearAnimEdgeDock,
                                onCheckedChange = onFreeformNonlinearAnimEdgeDockChanged
                            )
                        )
                        add(
                            FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_NONLINEAR_ANIM_BUBBLE_RESTORE.switchItem(
                                checked = state.freeformNonlinearAnimBubbleRestore,
                                onCheckedChange = onFreeformNonlinearAnimBubbleRestoreChanged
                            )
                        )
                    }
                    add(
                        FreeformHubCatalog.SYSTEM_UI_MISC_FREEFORM_HANDLE_MENU_ANIM.switchItem(
                            checked = state.freeformHandleMenuAnim,
                            onCheckedChange = onFreeformHandleMenuAnimChanged
                        )
                    )
                }
            )
        )

        add(
            SettingSection(
                title = stringResource(R.string.freeform_hub_launcher_title),
                items = buildList {
                    add(
                        FreeformHubCatalog.LAUNCHER_FORCE_FREEFORM_ENTRY.switchItem(
                            summary = stringResource(R.string.launcher_force_freeform_entry_summary),
                            checked = state.forceFreeformEntry,
                            onCheckedChange = onForceFreeformEntryChanged
                        )
                    )
                    add(
                        FreeformHubCatalog.LAUNCHER_FREEFORM_SWIPE_TRIGGER.switchItem(
                            checked = state.freeformSwipeTrigger,
                            onCheckedChange = onFreeformSwipeTriggerChanged
                        )
                    )
                    if (state.freeformSwipeTrigger) {
                        add(
                            SettingItem.Custom(
                                key = "deco_freeform_hub_swipe_trigger_preview",
                                content = {
                                    FreeformSwipeTriggerPreview(
                                        topPercent = state.freeformSwipeTopPercent,
                                        leftPercent = state.freeformSwipeLeftPercent,
                                        rightPercent = state.freeformSwipeRightPercent,
                                        rounded = state.freeformSwipeRounded,
                                        cornerRadiusDp = state.freeformSwipeCornerRadiusDp
                                    )
                                }
                            )
                        )
                        add(
                            FreeformHubCatalog.LAUNCHER_FREEFORM_SWIPE_TOP_PERCENT.sliderItem(
                                value = state.freeformSwipeTopPercent.toFloat(),
                                valueText = stringResource(
                                    R.string.launcher_freeform_swipe_percent_label,
                                    state.freeformSwipeTopPercent
                                ),
                                valueRange = LauncherFreeformTriggerConfig.TOP_PERCENT_MIN.toFloat()..
                                    LauncherFreeformTriggerConfig.TOP_PERCENT_MAX.toFloat(),
                                steps = 0,
                                onValueChange = {
                                    onFreeformSwipeTopPercentChanged(it.roundToInt())
                                }
                            )
                        )
                        add(
                            FreeformHubCatalog.LAUNCHER_FREEFORM_SWIPE_LEFT_PERCENT.sliderItem(
                                value = state.freeformSwipeLeftPercent.toFloat(),
                                valueText = stringResource(
                                    R.string.launcher_freeform_swipe_percent_label,
                                    state.freeformSwipeLeftPercent
                                ),
                                valueRange = LauncherFreeformTriggerConfig.SIDE_MARGIN_MIN.toFloat()..
                                    LauncherFreeformTriggerConfig.SIDE_MARGIN_MAX.toFloat(),
                                steps = 0,
                                onValueChange = {
                                    onFreeformSwipeLeftPercentChanged(it.roundToInt())
                                }
                            )
                        )
                        add(
                            FreeformHubCatalog.LAUNCHER_FREEFORM_SWIPE_RIGHT_PERCENT.sliderItem(
                                value = state.freeformSwipeRightPercent.toFloat(),
                                valueText = stringResource(
                                    R.string.launcher_freeform_swipe_percent_label,
                                    state.freeformSwipeRightPercent
                                ),
                                valueRange = LauncherFreeformTriggerConfig.SIDE_MARGIN_MIN.toFloat()..
                                    LauncherFreeformTriggerConfig.SIDE_MARGIN_MAX.toFloat(),
                                steps = 0,
                                onValueChange = {
                                    onFreeformSwipeRightPercentChanged(it.roundToInt())
                                }
                            )
                        )
                        add(
                            FreeformHubCatalog.LAUNCHER_FREEFORM_SWIPE_ROUNDED.switchItem(
                                checked = state.freeformSwipeRounded,
                                onCheckedChange = onFreeformSwipeRoundedChanged
                            )
                        )
                        if (state.freeformSwipeRounded) {
                            add(
                                FreeformHubCatalog.LAUNCHER_FREEFORM_SWIPE_CORNER_RADIUS.sliderItem(
                                    value = state.freeformSwipeCornerRadiusDp.toFloat(),
                                    valueText = stringResource(
                                        R.string.launcher_freeform_swipe_corner_radius_label,
                                        state.freeformSwipeCornerRadiusDp
                                    ),
                                    valueRange = LauncherFreeformTriggerConfig.CORNER_RADIUS_DP_MIN.toFloat()..
                                        LauncherFreeformTriggerConfig.CORNER_RADIUS_DP_MAX.toFloat(),
                                    steps = 0,
                                    onValueChange = {
                                        onFreeformSwipeCornerRadiusDpChanged(it.roundToInt())
                                    }
                                )
                            )
                        }
                    }
                }
            )
        )

        add(
            SettingSection(
                title = stringResource(R.string.freeform_hub_relative_launch_title),
                items = listOf(
                    FreeformHubCatalog.FRAMEWORK_FORCE_RELATIVE_APP_FREEFORM.switchItem(
                        checked = state.forceRelativeAppFreeform,
                        onCheckedChange = onForceRelativeAppFreeformChanged
                    )
                )
            )
        )
    }
}

@Composable
private fun freeformHubActionItem(
    title: String,
    summary: String,
    onClick: () -> Unit,
    key: String,
    minSdkVersion: Int? = null,
    maxSdkVersion: Int? = null,
    unsupportedHint: String? = null,
    icon: (@Composable () -> Unit)? = null
): SettingItem {
    return SettingItem.Action(
        key = key,
        title = title,
        summary = summary,
        minSdkVersion = minSdkVersion,
        maxSdkVersion = maxSdkVersion,
        unsupportedHint = unsupportedHint,
        onClick = onClick,
        trailingContent = {
            if (icon != null) {
                icon()
            } else {
                Icon(
                    imageVector = ZToolIcons.ArrowForward,
                    contentDescription = null,
                    tint = LocalZToolColorScheme.current.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun FreeformSwipeTriggerPreview(
    topPercent: Int,
    leftPercent: Int,
    rightPercent: Int,
    rounded: Boolean,
    cornerRadiusDp: Int
) {
    val activeWidthPercent = (100 - leftPercent - rightPercent).coerceAtLeast(0)
    val frameColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val zoneColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier.padding(
            horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
            vertical = 10.dp
        )
    ) {
        Canvas(modifier = Modifier.size(width = 160.dp, height = 104.dp)) {
            val radius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            drawRoundRect(
                color = frameColor,
                size = size,
                cornerRadius = radius
            )
            val leftX = size.width * (leftPercent / 100f)
            val rightX = size.width * ((100 - rightPercent) / 100f)
            val zoneWidth = (rightX - leftX).coerceAtLeast(0f)
            val zoneHeight = size.height * (topPercent / 100f)
            if (zoneWidth > 0f && zoneHeight > 0f) {
                val maxZoneCorner = minOf(zoneWidth, zoneHeight) / 2f
                val zoneCornerPx = if (rounded && cornerRadiusDp > 0) {
                    (cornerRadiusDp / 4f).dp.toPx().coerceAtMost(maxZoneCorner)
                } else {
                    0f
                }
                if (zoneCornerPx > 0f) {
                    val zoneCorner = CornerRadius(zoneCornerPx, zoneCornerPx)
                    drawRoundRect(
                        color = zoneColor.copy(alpha = 0.28f),
                        topLeft = Offset(leftX, 0f),
                        size = Size(zoneWidth, zoneHeight),
                        cornerRadius = zoneCorner
                    )
                    drawRoundRect(
                        color = zoneColor,
                        topLeft = Offset(leftX, 0f),
                        size = Size(zoneWidth, zoneHeight),
                        cornerRadius = zoneCorner,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                } else {
                    drawRect(
                        color = zoneColor.copy(alpha = 0.28f),
                        topLeft = Offset(leftX, 0f),
                        size = Size(zoneWidth, zoneHeight)
                    )
                    drawRect(
                        color = zoneColor,
                        topLeft = Offset(leftX, 0f),
                        size = Size(zoneWidth, zoneHeight),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
            drawRoundRect(
                color = borderColor,
                size = size,
                cornerRadius = radius,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(
                R.string.launcher_freeform_swipe_preview_label,
                activeWidthPercent,
                topPercent
            ),
            style = MaterialTheme.typography.bodySmall,
            color = LocalZToolColorScheme.current.onSurfaceVariant
        )
    }
}

private enum class ThresholdWinner { Width, Height, Both, None }

@Composable
private fun FreeformFullscreenPreview(
    widthPercent: Int,
    heightPercent: Int
) {
    val configuration = LocalConfiguration.current
    val widthEnabled = widthPercent < 100
    val heightEnabled = heightPercent < 100
    val widthRemaining = if (widthEnabled) {
        (widthPercent - 50).coerceAtLeast(0) * configuration.screenWidthDp
    } else {
        Int.MAX_VALUE
    }
    val heightRemaining = if (heightEnabled) {
        (heightPercent - 50).coerceAtLeast(0) * configuration.screenHeightDp
    } else {
        Int.MAX_VALUE
    }
    val winner = when {
        !widthEnabled && !heightEnabled -> ThresholdWinner.None
        !widthEnabled -> ThresholdWinner.Height
        !heightEnabled -> ThresholdWinner.Width
        widthRemaining < heightRemaining -> ThresholdWinner.Width
        heightRemaining < widthRemaining -> ThresholdWinner.Height
        else -> ThresholdWinner.Both
    }

    Text(
        text = stringResource(
            when (winner) {
                ThresholdWinner.Width -> R.string.system_ui_misc_freeform_fullscreen_preview_width
                ThresholdWinner.Height -> R.string.system_ui_misc_freeform_fullscreen_preview_height
                ThresholdWinner.Both -> R.string.system_ui_misc_freeform_fullscreen_preview_both
                ThresholdWinner.None -> R.string.system_ui_misc_freeform_fullscreen_preview_disabled
            }
        ),
        style = MaterialTheme.typography.bodySmall,
        color = LocalZToolColorScheme.current.onSurfaceVariant,
        modifier = Modifier.padding(
            horizontal = LocalZToolLayoutSpec.current.rowHorizontalPadding,
            vertical = 8.dp
        )
    )
}

@Composable
private fun SimpleMessageDialogContent(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String? = null,
    onConfirm: () -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    ZToolDialog(
        onDismissRequest = { onDismiss?.invoke() ?: onConfirm() },
        title = { Text(text = title) },
        text = { Text(text = message) },
        confirmButton = {
            ZToolTextButton(onClick = onConfirm, text = confirmText)
        },
        dismissButton = if (dismissText != null && onDismiss != null) {
            {
                ZToolTextButton(
                    onClick = onDismiss,
                    text = dismissText,
                    isPrimary = false
                )
            }
        } else null
    )
}
