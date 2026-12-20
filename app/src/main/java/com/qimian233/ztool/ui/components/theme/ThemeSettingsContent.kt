package com.qimian233.ztool.ui.components.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.qimian233.ztool.ui.icons.ZToolIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.components.BiosDoubleBorderBox
import com.qimian233.ztool.ui.components.BiosSquareActionButton
import com.qimian233.ztool.ui.components.HighlightAnchorRegistry
import com.qimian233.ztool.ui.components.SettingItem
import com.qimian233.ztool.ui.components.SettingSection
import com.qimian233.ztool.ui.components.ZToolArgbColorTextFieldRow
import com.qimian233.ztool.ui.components.ZToolSettingsList
import com.qimian233.ztool.ui.theme.BiosColors
import com.qimian233.ztool.ui.theme.FrontendStyle
import com.qimian233.ztool.ui.theme.LocalZToolThemeSpec
import com.qimian233.ztool.ui.theme.MaterialColorSpec
import com.qimian233.ztool.ui.theme.MaterialPalette
import com.qimian233.ztool.ui.theme.ProvideZToolUiScale
import com.qimian233.ztool.ui.theme.ThemeMode
import com.qimian233.ztool.ui.theme.ZToolThemeSettings
import com.qimian233.ztool.data.keys.ThemePreferenceKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog
import com.qimian233.ztool.ui.components.customItem
import com.qimian233.ztool.ui.components.dropdownItem
import com.qimian233.ztool.ui.components.sliderItem
import com.qimian233.ztool.ui.components.switchItem

/** Searchable setting rows for this screen. */
internal object ThemeSettingsCatalog : ScreenCatalog(
    route = HiddenRoute.SETTINGS_THEME,
    groupTitleRes = R.string.page_settings_app_ui_theme_settings
) {
    val FRONTEND_STYLE = prefRow(
        pref = ThemePreferenceKeys.FRONTEND_STYLE,
        titleRes = R.string.page_settings_frontend_style_title
    )
    val THEME_MODE = prefRow(
        pref = ThemePreferenceKeys.THEME_MODE,
        titleRes = R.string.page_settings_theme_mode_title
    )
    val MATERIAL_COLOR_SPEC = prefRow(
        pref = ThemePreferenceKeys.MATERIAL_COLOR_SPEC,
        titleRes = R.string.page_settings_material_color_spec_title
    )
    val MATERIAL_PALETTE_MODE = prefRow(
        pref = ThemePreferenceKeys.MATERIAL_PALETTE,
        titleRes = R.string.page_settings_material_palette_mode_title
    )
    val UI_SCALE = prefRow(
        pref = ThemePreferenceKeys.UI_SCALE_PERCENT,
        titleRes = R.string.page_settings_ui_scale_title,
        summaryRes = R.string.page_settings_ui_scale_summary
    )
    val USE_ALTERNATIVE_ICON = prefRow(
        pref = ThemePreferenceKeys.USE_ALTERNATIVE_ICON,
        titleRes = R.string.page_settings_use_alternative_icon_title
    )
    val PREDICTIVE_BACK_GESTURE = prefRow(
        pref = ThemePreferenceKeys.PREDICTIVE_BACK_GESTURE_ENABLED,
        titleRes = R.string.page_settings_predictive_back_gesture_title,
        summaryRes = R.string.page_settings_predictive_back_gesture_summary
    )
    val AMOLED_BLACK = prefRow(
        pref = ThemePreferenceKeys.AMOLED_BLACK_ENABLED,
        titleRes = R.string.page_settings_amoled_black_title,
        summaryRes = R.string.page_settings_amoled_black_summary,
        conditionNoteRes = R.string.search_condition_m3_expressive_only
    )
    val DYNAMIC_COLOR = prefRow(
        pref = ThemePreferenceKeys.DYNAMIC_COLOR_ENABLED,
        titleRes = R.string.page_settings_dynamic_color_title,
        summaryRes = R.string.page_settings_dynamic_color_summary
    )
    val MANUAL_COLOR = prefRow(
        pref = ThemePreferenceKeys.MANUAL_COLOR_ENABLED,
        titleRes = R.string.page_settings_manual_color_title,
        summaryRes = R.string.page_settings_manual_color_summary
    )
    val MANUAL_SEED_COLOR = prefRow(
        pref = ThemePreferenceKeys.MANUAL_SEED_COLOR,
        titleRes = R.string.page_settings_manual_seed_color_title,
        summaryRes = R.string.page_settings_manual_seed_color_summary,
        parent = MANUAL_COLOR
    )
    val ENABLE_FLOATING_BOTTOM_BAR = prefRow(
        pref = ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR,
        titleRes = R.string.page_settings_enable_floating_bottom_bar_title,
        summaryRes = R.string.page_settings_enable_floating_bottom_bar_summary,
        conditionNoteRes = R.string.search_condition_miuix_only
    )
    val FLOATING_BOTTOM_BAR_BLUR = prefRow(
        pref = ThemePreferenceKeys.ENABLE_FLOATING_BOTTOM_BAR_BLUR,
        titleRes = R.string.page_settings_enable_floating_bottom_bar_blur_title,
        summaryRes = R.string.page_settings_enable_floating_bottom_bar_blur_summary,
        parent = ENABLE_FLOATING_BOTTOM_BAR
    )
}

/**
 * Appearance previews followed by every theme setting row. The host owns the page
 * chrome and scrolling, so the content works in a settings screen and in the
 * first-run flow alike.
 */
@Composable
fun ThemeSettingsContent(
    settings: ZToolThemeSettings,
    manualSeedColorText: String,
    manualSeedColorError: Boolean,
    onFrontendStyleChanged: (FrontendStyle) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onMaterialColorSpecChanged: (MaterialColorSpec) -> Unit,
    onMaterialPaletteChanged: (MaterialPalette) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onAmoledBlackChanged: (Boolean) -> Unit,
    onUseAlternativeIconChanged: (Boolean) -> Unit,
    onPredictiveBackGestureChanged: (Boolean) -> Unit,
    onEnableFloatingBottomBarChanged: (Boolean) -> Unit,
    onEnableFloatingBottomBarBlurChanged: (Boolean) -> Unit,
    onUiScalePercentChanged: (Int) -> Unit,
    onManualColorChanged: (Boolean) -> Unit,
    onManualSeedColorTextChanged: (String) -> Unit,
    onManualSeedColorEditingFinished: () -> Unit,
    modifier: Modifier = Modifier,
    highlightRegistry: HighlightAnchorRegistry? = null,
    showSectionTitle: Boolean = true,
    showBiosStyleOption: Boolean = false,
    bottomPadding: Dp = 32.dp
) {
    var pendingExitBiosStyle by rememberSaveable { mutableStateOf<FrontendStyle?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        ThemePreviewCard(modifier = Modifier.padding(bottom = 16.dp))
        LauncherIconPreviewCard(
            useAlternativeIcon = settings.useAlternativeIcon,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        ZToolSettingsList(
            highlightRegistry = highlightRegistry,
            sections = themeSettingsSections(
                settings = settings,
                manualSeedColorText = manualSeedColorText,
                manualSeedColorError = manualSeedColorError,
                sectionTitle = if (showSectionTitle) {
                    stringResource(R.string.page_settings_app_ui_theme_settings)
                } else {
                    null
                },
                onFrontendStyleChanged = { newStyle ->
                    if (settings.frontendStyle == FrontendStyle.Bios && newStyle != FrontendStyle.Bios) {
                        pendingExitBiosStyle = newStyle
                    } else {
                        onFrontendStyleChanged(newStyle)
                    }
                },
                onThemeModeChanged = onThemeModeChanged,
                onMaterialColorSpecChanged = onMaterialColorSpecChanged,
                onMaterialPaletteChanged = onMaterialPaletteChanged,
                onDynamicColorChanged = onDynamicColorChanged,
                onAmoledBlackChanged = onAmoledBlackChanged,
                onUseAlternativeIconChanged = onUseAlternativeIconChanged,
                onPredictiveBackGestureChanged = onPredictiveBackGestureChanged,
                onEnableFloatingBottomBarChanged = onEnableFloatingBottomBarChanged,
                onEnableFloatingBottomBarBlurChanged = onEnableFloatingBottomBarBlurChanged,
                onUiScalePercentChanged = onUiScalePercentChanged,
                onManualColorChanged = onManualColorChanged,
                onManualSeedColorTextChanged = onManualSeedColorTextChanged,
                onManualSeedColorEditingFinished = onManualSeedColorEditingFinished,
                showBiosStyleOption = showBiosStyleOption
            ),
            bottomPadding = bottomPadding
        )
    }

    pendingExitBiosStyle?.let { targetStyle ->
        BiosExitConfirmDialog(
            onSaveAndExit = {
                pendingExitBiosStyle = null
                onFrontendStyleChanged(targetStyle)
            },
            onExitWithoutSaving = {
                pendingExitBiosStyle = null
                onFrontendStyleChanged(targetStyle)
            },
            onDismissRequest = { pendingExitBiosStyle = null }
        )
    }
}

/** Builds the theme setting rows; a null [sectionTitle] drops the section header. */
@Composable
fun themeSettingsSections(
    settings: ZToolThemeSettings,
    manualSeedColorText: String,
    manualSeedColorError: Boolean,
    sectionTitle: String?,
    onFrontendStyleChanged: (FrontendStyle) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onMaterialColorSpecChanged: (MaterialColorSpec) -> Unit,
    onMaterialPaletteChanged: (MaterialPalette) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onAmoledBlackChanged: (Boolean) -> Unit,
    onUseAlternativeIconChanged: (Boolean) -> Unit,
    onPredictiveBackGestureChanged: (Boolean) -> Unit,
    onEnableFloatingBottomBarChanged: (Boolean) -> Unit,
    onEnableFloatingBottomBarBlurChanged: (Boolean) -> Unit,
    onUiScalePercentChanged: (Int) -> Unit,
    onManualColorChanged: (Boolean) -> Unit,
    onManualSeedColorTextChanged: (String) -> Unit,
    onManualSeedColorEditingFinished: () -> Unit,
    showBiosStyleOption: Boolean = false
) : List<SettingSection> {
    val frontendStyleOptions: List<LabeledOption<FrontendStyle>> = buildList {
        add(
            LabeledOption(
                value = FrontendStyle.Material3Expressive,
                label = stringResource(R.string.page_settings_frontend_style_material3)
            )
        )
        add(
            LabeledOption(
                value = FrontendStyle.Miuix,
                label = stringResource(R.string.page_settings_frontend_style_miuix)
            )
        )
        if (showBiosStyleOption) {
            add(
                LabeledOption(
                    value = FrontendStyle.Bios,
                    label = stringResource(R.string.page_settings_frontend_style_bios_label)
                )
            )
        }
    }
    val themeModeOptions: List<LabeledOption<ThemeMode>> = listOf(
        LabeledOption(
            value = ThemeMode.FollowSystem,
            label = stringResource(R.string.page_settings_theme_mode_follow_system)
        ),
        LabeledOption(
            value = ThemeMode.Light,
            label = stringResource(R.string.page_settings_theme_mode_light)
        ),
        LabeledOption(
            value = ThemeMode.Dark,
            label = stringResource(R.string.page_settings_theme_mode_dark)
        )
    )
    val colorSpecOptions: List<LabeledOption<MaterialColorSpec>> = listOf(
        LabeledOption(
            value = MaterialColorSpec.Spec2021,
            label = stringResource(R.string.page_settings_material_color_spec_2021)
        ),
        LabeledOption(
            value = MaterialColorSpec.Spec2025,
            label = stringResource(R.string.page_settings_material_color_spec_2025)
        )
    )
    val paletteOptions: List<LabeledOption<MaterialPalette>> = listOf(
        LabeledOption(
            value = MaterialPalette.TonalSpot,
            label = stringResource(R.string.page_settings_material_palette_mode_tonal_spot)
        ),
        LabeledOption(
            value = MaterialPalette.Neutral,
            label = stringResource(R.string.page_settings_material_palette_mode_neutral)
        ),
        LabeledOption(
            value = MaterialPalette.Vibrant,
            label = stringResource(R.string.page_settings_material_palette_mode_vibrant)
        ),
        LabeledOption(
            value = MaterialPalette.Expressive,
            label = stringResource(R.string.page_settings_material_palette_mode_expressive)
        ),
        LabeledOption(
            value = MaterialPalette.Rainbow,
            label = stringResource(R.string.page_settings_material_palette_mode_rainbow)
        ),
        LabeledOption(
            value = MaterialPalette.FruitSalad,
            label = stringResource(R.string.page_settings_material_palette_mode_fruit_salad)
        ),
        LabeledOption(
            value = MaterialPalette.MonoChrome,
            label = stringResource(R.string.page_settings_material_palette_mode_mono_chrome)
        ),
        LabeledOption(
            value = MaterialPalette.Fidelity,
            label = stringResource(R.string.page_settings_material_palette_mode_fidelity)
        ),
        LabeledOption(
            value = MaterialPalette.Content,
            label = stringResource(R.string.page_settings_material_palette_mode_content)
        )
    )
    val selectedPaletteLabel = paletteOptions
        .firstOrNull { it.value == settings.materialPalette }
        ?.label
        ?: stringResource(R.string.page_settings_material_palette_mode_tonal_spot)
    // Buffer slider drags locally so LocalDensity only updates on release, preventing thumb jump.
    var pendingUiScalePercent by remember(settings.uiScalePercent) {
        mutableIntStateOf(settings.uiScalePercent)
    }
    val uiScaleSteps = (
        (ZToolThemeSettings.MAX_UI_SCALE_PERCENT - ZToolThemeSettings.MIN_UI_SCALE_PERCENT) /
            ZToolThemeSettings.UI_SCALE_STEP_PERCENT
        ) - 1

    return listOf(
        SettingSection(
            title = sectionTitle,
            items = buildList {
                add(
                    ThemeSettingsCatalog.FRONTEND_STYLE.dropdownItem(
                        value = frontendStyleOptions
                            .firstOrNull { it.value == settings.frontendStyle }
                            ?.label
                            ?: frontendStyleOptions.first().label,
                        options = frontendStyleOptions,
                        optionLabel = { it.label },
                        onOptionSelected = { onFrontendStyleChanged(it.value) },
                        icon = ZToolIcons.Dashboard
                    )
                )
                add(
                    ThemeSettingsCatalog.THEME_MODE.dropdownItem(
                        value = themeModeOptions.first { it.value == settings.themeMode }.label,
                        options = themeModeOptions,
                        optionLabel = { it.label },
                        onOptionSelected = { onThemeModeChanged(it.value) },
                        icon = ZToolIcons.DarkMode
                    )
                )
                add(
                    ThemeSettingsCatalog.MATERIAL_COLOR_SPEC.dropdownItem(
                        value = colorSpecOptions.first { it.value == settings.materialColorSpec }.label,
                        options = colorSpecOptions,
                        optionLabel = { it.label },
                        onOptionSelected = { onMaterialColorSpecChanged(it.value) },
                        icon = ZToolIcons.DesignServices
                    )
                )
                add(
                    ThemeSettingsCatalog.MATERIAL_PALETTE_MODE.dropdownItem(
                        value = selectedPaletteLabel,
                        options = paletteOptions,
                        optionLabel = { it.label },
                        onOptionSelected = { onMaterialPaletteChanged(it.value) },
                        icon = ZToolIcons.Style
                    )
                )
                add(
                    ThemeSettingsCatalog.UI_SCALE.sliderItem(
                        value = pendingUiScalePercent.toFloat(),
                        valueText = "$pendingUiScalePercent%",
                        valueRange = ZToolThemeSettings.MIN_UI_SCALE_PERCENT.toFloat()..
                            ZToolThemeSettings.MAX_UI_SCALE_PERCENT.toFloat(),
                        steps = uiScaleSteps,
                        onValueChange = { raw ->
                            pendingUiScalePercent = ZToolThemeSettings.snapUiScalePercent(raw)
                        },
                        onValueChangeFinished = {
                            if (pendingUiScalePercent != settings.uiScalePercent) {
                                onUiScalePercentChanged(pendingUiScalePercent)
                            }
                        },
                        icon = ZToolIcons.FormatSize
                    )
                )
                add(
                    ThemeSettingsCatalog.USE_ALTERNATIVE_ICON.switchItem(
                        checked = settings.useAlternativeIcon,
                        onCheckedChange = onUseAlternativeIconChanged,
                        icon = ZToolIcons.Image
                    )
                )
                add(
                    ThemeSettingsCatalog.PREDICTIVE_BACK_GESTURE.switchItem(
                        checked = settings.predictiveBackGestureEnabled,
                        onCheckedChange = onPredictiveBackGestureChanged,
                        icon = ZToolIcons.Swipe
                    )
                )
                if (LocalZToolThemeSpec.current.style == FrontendStyle.Material3Expressive) {
                    add(
                        ThemeSettingsCatalog.AMOLED_BLACK.switchItem(
                            checked = settings.amoledBlackEnabled,
                            onCheckedChange = onAmoledBlackChanged,
                            icon = ZToolIcons.Contrast
                        )
                    )
                }
                add(
                    ThemeSettingsCatalog.DYNAMIC_COLOR.switchItem(
                        checked = settings.dynamicColorEnabled,
                        onCheckedChange = onDynamicColorChanged,
                        enabled = !settings.manualColorEnabled,
                        icon = ZToolIcons.Colorize
                    )
                )
                add(
                    ThemeSettingsCatalog.MANUAL_COLOR.switchItem(
                        checked = settings.manualColorEnabled,
                        onCheckedChange = onManualColorChanged,
                        icon = ZToolIcons.FormatColorFill
                    )
                )
                if (settings.manualColorEnabled) {
                    add(
                        ThemeSettingsCatalog.MANUAL_SEED_COLOR.customItem(
                            content = {
                                ManualSeedColorRow(
                                    color = settings.manualSeedColor,
                                    colorText = manualSeedColorText,
                                    isError = manualSeedColorError,
                                    onColorTextChanged = onManualSeedColorTextChanged,
                                    onEditingFinished = onManualSeedColorEditingFinished,
                                    icon = ZToolIcons.FormatColorFill
                                )
                            }
                        )
                    )
                }
                // Miuix-only: Floating bottom bar switches
                if (settings.frontendStyle == FrontendStyle.Miuix) {
                    add(
                        ThemeSettingsCatalog.ENABLE_FLOATING_BOTTOM_BAR.switchItem(
                            checked = settings.enableFloatingBottomBar,
                            onCheckedChange = onEnableFloatingBottomBarChanged,
                            icon = ZToolIcons.CallToAction
                        )
                    )
                    if (settings.enableFloatingBottomBar) {
                        add(
                            ThemeSettingsCatalog.FLOATING_BOTTOM_BAR_BLUR.switchItem(
                                checked = settings.enableFloatingBottomBarBlur,
                                onCheckedChange = onEnableFloatingBottomBarBlurChanged,
                                icon = ZToolIcons.BlurOn
                            )
                        )
                    }
                }
            }
        )
    )
}

private data class LabeledOption<T>(
    val value: T,
    val label: String
)

@Composable
private fun BiosExitConfirmDialog(
    onSaveAndExit: () -> Unit,
    onExitWithoutSaving: () -> Unit,
    onDismissRequest: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProvideZToolUiScale {
            BiosDoubleBorderBox(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 24.dp)
                    .widthIn(max = 480.dp),
                title = stringResource(R.string.page_settings_theme_bios_exit_title),
                containerColor = BiosColors.Red,
                borderColor = BiosColors.White,
                titleColor = BiosColors.Yellow,
                dropShadow = true,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.page_settings_theme_bios_exit_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BiosColors.White
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BiosSquareActionButton(
                            text = stringResource(R.string.page_settings_theme_bios_save_and_exit_button),
                            isPrimary = true,
                            onClick = onSaveAndExit,
                            modifier = Modifier.fillMaxWidth()
                        )
                        BiosSquareActionButton(
                            text = stringResource(R.string.page_settings_theme_bios_exit_without_saving_button),
                            isPrimary = false,
                            onClick = onExitWithoutSaving,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualSeedColorRow(
    modifier: Modifier = Modifier,
    color: Long,
    colorText: String,
    isError: Boolean,
    onColorTextChanged: (String) -> Unit,
    onEditingFinished: () -> Unit,
    icon: ImageVector? = null,
) {
    ZToolArgbColorTextFieldRow(
        label = stringResource(R.string.page_settings_manual_seed_color_title),
        value = colorText,
        onValueChange = onColorTextChanged,
        defaultText = color.toULong().toString(16).padStart(8, '0').takeLast(8).uppercase(),
        summary = stringResource(R.string.page_settings_manual_seed_color_summary),
        errorText = if (isError) stringResource(R.string.page_settings_manual_seed_color_error) else null,
        onEditingFinished = onEditingFinished,
        icon = icon,
        modifier = modifier
    )
}
