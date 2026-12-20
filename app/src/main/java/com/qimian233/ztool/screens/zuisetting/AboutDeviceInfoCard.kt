package com.qimian233.ztool.screens.zuisetting

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.data.settings.AboutDeviceRamFormatter
import com.qimian233.ztool.data.settings.AboutDeviceRealInfo
import com.qimian233.ztool.data.settings.AboutDeviceRomFormatter
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoState
import com.qimian233.ztool.data.settings.HeaderFrameFitMode
import com.qimian233.ztool.ui.components.HighlightableSettingRow
import com.qimian233.ztool.ui.components.ZListItem
import com.qimian233.ztool.ui.components.ZToolButton
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolOutlinedTextField
import com.qimian233.ztool.ui.components.ZToolPopupMenuSettingRow
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.data.keys.PreferenceKeys
import com.qimian233.ztool.data.keys.ScopeKeys
import com.qimian233.ztool.navigation.HiddenRoute
import com.qimian233.ztool.search.ScreenCatalog

/** Searchable setting rows for this screen. */
internal object AboutDeviceInfoCatalog : ScreenCatalog(
    route = HiddenRoute.SETTINGS_DETAIL_ABOUT_DEVICE_INFO,
    groupTitleRes = R.string.settings_app_name,
    groupSuffixRes = R.string.settings_about_device_info_title_suffix,
    requiresPackage = ScopeKeys.SETTINGS.packageName
) {
    val MODEL = prefRow(
        pref = PreferenceKeys.ABOUT_DEVICE_INFO_MODEL_ENABLED,
        titleRes = R.string.settings_about_device_info_model_title,
        keywords = listOf("型号和硬件", "设备型号", "model", "hardware")
    )
    val CPU = prefRow(
        pref = PreferenceKeys.ABOUT_DEVICE_INFO_CPU_ENABLED,
        titleRes = R.string.settings_about_device_info_cpu_title,
        keywords = listOf("处理器", "CPU", "processor")
    )
    val RAM = prefRow(
        pref = PreferenceKeys.ABOUT_DEVICE_INFO_RAM_ENABLED,
        titleRes = R.string.settings_about_device_info_ram_title,
        keywords = listOf("运行内存", "内存", "RAM", "memory")
    )
    val ROM = prefRow(
        pref = PreferenceKeys.ABOUT_DEVICE_INFO_ROM_ENABLED,
        titleRes = R.string.settings_about_device_info_rom_title,
        keywords = listOf("机身存储", "存储", "ROM", "storage")
    )
    val SOFTWARE = prefRow(
        pref = PreferenceKeys.ABOUT_DEVICE_INFO_SOFTWARE_ENABLED,
        titleRes = R.string.settings_about_device_info_software_title,
        keywords = listOf("系统更新", "软件版本", "software", "update")
    )
    val ANDROID_VERSION = prefRow(
        pref = PreferenceKeys.ABOUT_DEVICE_INFO_ANDROID_VERSION_ENABLED,
        titleRes = R.string.settings_about_device_info_android_version_title,
        keywords = listOf("Android 版本", "安卓版本", "系统版本", "android version", "firmware")
    )
    val HEADER = prefRow(
        pref = PreferenceKeys.ABOUT_DEVICE_INFO_HEADER_ENABLED,
        titleRes = R.string.settings_about_device_info_header_title,
        keywords = listOf(
                "头图",
                "选择图片",
                "自动加框",
                "加框选项",
                "提取设备头图边框",
                "边框",
                "header",
                "auto frame",
                "bezel"
            )
    )
}

// ZuiSettings.apk dimens: list_height_one_line_zui (50dp) and list_height_two_lines_zui (60dp).
private val AboutDeviceInlineRowMinHeight = 50.dp
private val AboutDeviceStackedRowMinHeight = 60.dp

/** Interactive section identifiers inside the About Device preview card. */
internal enum class AboutDeviceInfoDialog {
    HEADER,
    MODEL,
    CPU,
    RAM,
    ROM,
    SOFTWARE,
    ANDROID_VERSION
}

/** Imitates the ZUI "About tablet" card with clickable preview rows and dialog triggers. */
@Composable
internal fun AboutDeviceInfoCard(
    state: CustomizeAboutDeviceInfoState,
    realInfo: AboutDeviceRealInfo,
    headerPreviewBitmap: Bitmap?,
    deviceNameEnabled: Boolean,
    onDeviceNameClick: () -> Unit,
    onOpenDialog: (AboutDeviceInfoDialog) -> Unit
) {
    val colorScheme = LocalZToolColorScheme.current
    val defaultText = stringResource(R.string.settings_about_device_info_default_label)

    fun displayValue(enabled: Boolean, customValue: String, realValue: String): Pair<String, Boolean> {
        val trimmedCustom = customValue.trim()
        if (enabled && trimmedCustom.isNotEmpty()) {
            return trimmedCustom to true
        }
        val trimmedReal = realValue.trim()
        return (trimmedReal.ifEmpty { defaultText }) to false
    }

    val headerDisplay = displayValue(state.modelEnabled, state.model, realInfo.headerTitle)
    val modelDisplay = displayValue(state.modelEnabled, state.model, realInfo.model)
    val cpuDisplay = displayValue(state.cpuEnabled, state.cpu, realInfo.cpu)
    val formattedRom = AboutDeviceRomFormatter.format(
        template = state.rom,
        availableSpace = realInfo.availableRomSpace,
        availableSpaceI18n = realInfo.availableRomSpaceI18n
    )
    val romDisplay = displayValue(state.romEnabled, formattedRom, realInfo.rom)
    val formattedRam = AboutDeviceRamFormatter.format(
        template = state.ram,
        expansionI18nEnabled = state.ramExpansionI18nEnabled,
        expansionAutoEnabled = state.ramExpansionAutoEnabled,
        customExpansion = state.ramExpansion,
        snapshot = realInfo.ramSnapshot,
        expansionSummaryTemplate = realInfo.ramExpansionSummaryTemplate
    )
    val ramDisplay = displayValue(state.ramEnabled, formattedRam, realInfo.ram)
    val softwareDisplay = displayValue(state.softwareEnabled, state.software, realInfo.software)
    val systemUpdateDisplay = displayValue(
        state.softwareEnabled,
        state.software,
        realInfo.systemUpdate.ifBlank { realInfo.software }
    )
    val deviceNameDisplay = realInfo.deviceName.trim().ifEmpty { defaultText }
    val androidVersionDisplay = displayValue(
        state.androidVersionEnabled,
        state.androidVersion,
        realInfo.androidVersion
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HighlightableSettingRow(
            highlightKey = AboutDeviceInfoCatalog.HEADER.id,
            fillMaxWidth = false,
            shape = RoundedCornerShape(16.dp)
        ) {
            AboutDeviceHeaderPreview(
                headerPreviewBitmap = headerPreviewBitmap,
                onClick = { onOpenDialog(AboutDeviceInfoDialog.HEADER) }
            )
        }

        Text(
            text = headerDisplay.first,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = if (headerDisplay.second) colorScheme.primary else colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onOpenDialog(AboutDeviceInfoDialog.MODEL) }
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )

        AboutDeviceSubCard {
            AboutDeviceInlineRow(
                icon = ZToolIcons.AboutDeviceName,
                title = stringResource(R.string.settings_about_device_info_device_name_label),
                value = deviceNameDisplay,
                isModified = false,
                enabled = deviceNameEnabled,
                onClick = onDeviceNameClick
            )
            AboutDeviceInlineRow(
                icon = ZToolIcons.AboutDeviceSystemUpdate,
                title = stringResource(R.string.settings_about_device_info_system_update_label),
                value = systemUpdateDisplay.first,
                isModified = systemUpdateDisplay.second,
                onClick = { onOpenDialog(AboutDeviceInfoDialog.SOFTWARE) }
            )
        }

        AboutDeviceSubCard {
            HighlightableSettingRow(highlightKey = AboutDeviceInfoCatalog.MODEL.id) {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.AboutDeviceModel,
                    title = stringResource(R.string.settings_about_device_info_model_hardware_label),
                    value = modelDisplay.first,
                    isModified = modelDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.MODEL) }
                )
            }
            HighlightableSettingRow(highlightKey = AboutDeviceInfoCatalog.CPU.id) {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.AboutDeviceCpu,
                    title = stringResource(R.string.settings_about_device_info_processor_label),
                    value = cpuDisplay.first,
                    isModified = cpuDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.CPU) }
                )
            }
            HighlightableSettingRow(highlightKey = AboutDeviceInfoCatalog.ROM.id) {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.AboutDeviceRom,
                    title = stringResource(R.string.settings_about_device_info_storage_label),
                    value = romDisplay.first,
                    isModified = romDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.ROM) }
                )
            }
            HighlightableSettingRow(highlightKey = AboutDeviceInfoCatalog.RAM.id) {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.AboutDeviceRam,
                    title = stringResource(R.string.settings_about_device_info_memory_label),
                    value = ramDisplay.first,
                    isModified = ramDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.RAM) }
                )
            }
            HighlightableSettingRow(highlightKey = AboutDeviceInfoCatalog.SOFTWARE.id) {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.AboutDeviceSoftware,
                    title = stringResource(R.string.settings_about_device_info_software_label),
                    value = softwareDisplay.first,
                    isModified = softwareDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.SOFTWARE) }
                )
            }
            HighlightableSettingRow(highlightKey = AboutDeviceInfoCatalog.ANDROID_VERSION.id) {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.AboutDeviceAndroid,
                    title = stringResource(R.string.settings_about_device_info_android_version_label),
                    value = androidVersionDisplay.first,
                    isModified = androidVersionDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.ANDROID_VERSION) }
                )
            }
        }
    }
}

@Composable
private fun AboutDeviceHeaderPreview(
    headerPreviewBitmap: Bitmap?,
    onClick: () -> Unit
) {
    val colorScheme = LocalZToolColorScheme.current
    Box(
        modifier = Modifier
            .size(width = 250.dp, height = 150.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (headerPreviewBitmap != null) {
            val imageBitmap = remember(headerPreviewBitmap) { headerPreviewBitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = stringResource(R.string.settings_about_device_info_header_title),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ZToolIcons.Image,
                    contentDescription = stringResource(R.string.settings_about_device_info_header_title),
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp)
                )
            }
            Image(
                painter = painterResource(R.drawable.about_device_tablet_frame),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun AboutDeviceSubCard(
    content: @Composable ColumnScope.() -> Unit
) {
    val colorScheme = LocalZToolColorScheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun AboutDeviceInlineRow(
    icon: ImageVector,
    title: String,
    value: String,
    isModified: Boolean,
    enabled: Boolean = true,
    onClick: (() -> Unit)?
) {
    val colorScheme = LocalZToolColorScheme.current
    val baseModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = AboutDeviceInlineRowMinHeight)
    val rowModifier = if (onClick != null) baseModifier.clickable(enabled = enabled, onClick = onClick) else baseModifier
    Row(
        modifier = rowModifier
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isModified) colorScheme.primary else colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 160.dp)
        )
        if (onClick != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = ZToolIcons.ArrowForward,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AboutDeviceStackedRow(
    icon: ImageVector,
    title: String,
    value: String,
    isModified: Boolean,
    onClick: (() -> Unit)?
) {
    val colorScheme = LocalZToolColorScheme.current
    val baseModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = AboutDeviceStackedRowMinHeight)
    val rowModifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier
    Row(
        modifier = rowModifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isModified) colorScheme.primary else colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = ZToolIcons.ArrowForward,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Insertable variable chip descriptor for About Device text edit dialogs. */
internal data class AboutDeviceVariableChip(
    val token: String,
    val label: String
)

/** Variable insertion and live preview metadata for text edit dialogs. */
internal data class AboutDeviceVariableSupport(
    val chips: List<AboutDeviceVariableChip>,
    val hintText: String,
    val formatPreview: (String) -> String
)

/** Dialog for toggling and editing a single About Device text hook. */
@Composable
internal fun AboutDeviceInfoTextEditDialog(
    title: String,
    inputLabel: String,
    initialEnabled: Boolean,
    initialValue: String,
    variableSupport: AboutDeviceVariableSupport? = null,
    onDismiss: () -> Unit,
    onConfirm: (enabled: Boolean, value: String) -> Unit
) {
    var draftEnabled by remember(initialEnabled, initialValue) { mutableStateOf(initialEnabled) }
    var draftValue by remember(initialEnabled, initialValue) { mutableStateOf(initialValue) }

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // Avoid animateContentSize inside WRAP_CONTENT Dialog windows to prevent per-frame relayout flicker.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZToolSwitchRow(
                    title = stringResource(R.string.settings_about_device_info_master),
                    checked = draftEnabled,
                    onCheckedChange = { draftEnabled = it },
                    padding = 16.dp,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                )
                if (draftEnabled) {
                    ZToolOutlinedTextField(
                        value = draftValue,
                        onValueChange = { draftValue = it },
                        label = inputLabel,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (variableSupport != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            variableSupport.chips.forEach { chip ->
                                ZToolButton(
                                    onClick = { draftValue += chip.token },
                                    isPrimary = false
                                ) {
                                    Text(chip.label)
                                }
                            }
                        }
                        if (draftValue.isNotBlank() &&
                            variableSupport.chips.any { draftValue.contains(it.token) }
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.settings_about_device_info_preview_label,
                                    variableSupport.formatPreview(draftValue)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalZToolColorScheme.current.primary
                            )
                        }
                        Text(
                            text = variableSupport.hintText,
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalZToolColorScheme.current.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_confirm),
                onClick = { onConfirm(draftEnabled, draftValue) }
            )
        },
        dismissButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_cancel),
                isPrimary = false,
                onClick = onDismiss
            )
        }
    )
}

/** Dialog for editing About Device RAM text, live memory variables, and expansion i18n. */
@Composable
internal fun AboutDeviceInfoRamEditDialog(
    state: CustomizeAboutDeviceInfoState,
    realInfo: AboutDeviceRealInfo,
    onDismiss: () -> Unit,
    onConfirm: (
        enabled: Boolean,
        ram: String,
        expansionI18nEnabled: Boolean,
        expansionAutoEnabled: Boolean,
        expansion: String
    ) -> Unit
) {
    var draftEnabled by remember(state) { mutableStateOf(state.ramEnabled) }
    var draftRam by remember(state) { mutableStateOf(state.ram) }
    var draftExpansionI18n by remember(state) { mutableStateOf(state.ramExpansionI18nEnabled) }
    var draftExpansionAuto by remember(state) { mutableStateOf(state.ramExpansionAutoEnabled) }
    var draftExpansion by remember(state) { mutableStateOf(state.ramExpansion) }

    val availableToken = AboutDeviceRamFormatter.PLACEHOLDER_AVAILABLE_RAM
    val usedToken = AboutDeviceRamFormatter.PLACEHOLDER_USED_RAM
    val totalToken = AboutDeviceRamFormatter.PLACEHOLDER_TOTAL_RAM
    val expansionToken = AboutDeviceRamFormatter.PLACEHOLDER_EXPANSION_RAM

    val chips = buildList {
        add(
            AboutDeviceVariableChip(
                token = availableToken,
                label = stringResource(R.string.settings_about_device_info_ram_var_available_button)
            )
        )
        add(
            AboutDeviceVariableChip(
                token = usedToken,
                label = stringResource(R.string.settings_about_device_info_ram_var_used_button)
            )
        )
        add(
            AboutDeviceVariableChip(
                token = totalToken,
                label = stringResource(R.string.settings_about_device_info_ram_var_total_button)
            )
        )
        if (!draftExpansionI18n) {
            add(
                AboutDeviceVariableChip(
                    token = expansionToken,
                    label = stringResource(
                        R.string.settings_about_device_info_ram_var_expansion_button
                    )
                )
            )
        }
    }

    val autoExpansionDisplay = realInfo.ramSnapshot.expansion
        ?.takeIf { it.active }
        ?.formattedValue
        ?: stringResource(R.string.settings_about_device_info_ram_expansion_off_label)

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_about_device_info_ram_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZToolSwitchRow(
                    title = stringResource(R.string.settings_about_device_info_master),
                    checked = draftEnabled,
                    onCheckedChange = { draftEnabled = it },
                    padding = 16.dp,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                )
                if (draftEnabled) {
                    ZToolOutlinedTextField(
                        value = draftRam,
                        onValueChange = { draftRam = it },
                        label = stringResource(
                            if (draftExpansionI18n) {
                                R.string.settings_about_device_info_ram_base_label
                            } else {
                                R.string.settings_about_device_info_ram_label
                            }
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        chips.forEach { chip ->
                            ZToolButton(
                                onClick = { draftRam += chip.token },
                                isPrimary = false
                            ) {
                                Text(chip.label)
                            }
                        }
                    }
                    ZToolSwitchRow(
                        title = stringResource(
                            R.string.settings_about_device_info_ram_expansion_i18n_title
                        ),
                        summary = stringResource(
                            R.string.settings_about_device_info_ram_expansion_i18n_summary
                        ),
                        checked = draftExpansionI18n,
                        onCheckedChange = { draftExpansionI18n = it },
                        padding = 16.dp,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    )
                    if (draftExpansionI18n) {
                        ZToolSwitchRow(
                            title = stringResource(
                                R.string.settings_about_device_info_ram_expansion_auto_title
                            ),
                            summary = stringResource(
                                R.string.settings_about_device_info_ram_expansion_auto_summary
                            ),
                            checked = draftExpansionAuto,
                            onCheckedChange = { draftExpansionAuto = it },
                            padding = 16.dp,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp))
                        )
                        ZToolOutlinedTextField(
                            value = if (draftExpansionAuto) autoExpansionDisplay else draftExpansion,
                            onValueChange = { if (!draftExpansionAuto) draftExpansion = it },
                            label = stringResource(
                                R.string.settings_about_device_info_ram_expansion_label
                            ),
                            enabled = !draftExpansionAuto,
                            readOnly = draftExpansionAuto,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (draftRam.isNotBlank() &&
                        (draftExpansionI18n || AboutDeviceRamFormatter.containsAnyPlaceholder(draftRam))
                    ) {
                        val preview = AboutDeviceRamFormatter.format(
                            template = draftRam,
                            expansionI18nEnabled = draftExpansionI18n,
                            expansionAutoEnabled = draftExpansionAuto,
                            customExpansion = draftExpansion,
                            snapshot = realInfo.ramSnapshot,
                            expansionSummaryTemplate = realInfo.ramExpansionSummaryTemplate
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_about_device_info_preview_label,
                                preview
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalZToolColorScheme.current.primary
                        )
                    }
                    Text(
                        text = if (draftExpansionI18n) {
                            stringResource(
                                R.string.settings_about_device_info_ram_i18n_variable_hint,
                                availableToken,
                                usedToken,
                                totalToken
                            )
                        } else {
                            stringResource(
                                R.string.settings_about_device_info_ram_variable_hint,
                                availableToken,
                                usedToken,
                                totalToken,
                                expansionToken
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalZToolColorScheme.current.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_confirm),
                onClick = {
                    onConfirm(
                        draftEnabled,
                        draftRam,
                        draftExpansionI18n,
                        draftExpansionAuto,
                        draftExpansion
                    )
                }
            )
        },
        dismissButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_cancel),
                isPrimary = false,
                onClick = onDismiss
            )
        }
    )
}

/** Dialog for toggling and configuring the custom About Device header image. */
@Composable
internal fun AboutDeviceInfoHeaderEditDialog(
    state: CustomizeAboutDeviceInfoState,
    pendingImageUri: Uri?,
    onPickImage: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (
        enabled: Boolean,
        autoFrameEnabled: Boolean,
        extractDeviceFrameEnabled: Boolean,
        frameFitMode: HeaderFrameFitMode
    ) -> Unit
) {
    var draftEnabled by remember(state) { mutableStateOf(state.headerEnabled) }
    var draftAutoFrame by remember(state) { mutableStateOf(state.headerAutoFrameEnabled) }
    var draftExtractFrame by remember(state) {
        mutableStateOf(state.headerExtractDeviceFrameEnabled)
    }
    var draftFitMode by remember(state) { mutableStateOf(state.headerFrameFitMode) }

    val fitModeLabels = mapOf(
        HeaderFrameFitMode.STRETCH to stringResource(
            R.string.settings_about_device_info_header_frame_fit_stretch_label
        ),
        HeaderFrameFitMode.PROPORTIONAL to stringResource(
            R.string.settings_about_device_info_header_frame_fit_proportional_label
        )
    )

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_about_device_info_header_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZToolSwitchRow(
                    title = stringResource(R.string.settings_about_device_info_master),
                    checked = draftEnabled,
                    onCheckedChange = { draftEnabled = it },
                    padding = 16.dp,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                )
                if (draftEnabled) {
                    ZListItem(
                        title = stringResource(R.string.settings_about_device_info_header_action),
                        summary = stringResource(
                            if (pendingImageUri != null) {
                                R.string.settings_about_device_info_header_selected_hint
                            } else {
                                R.string.settings_about_device_info_header_action_summary
                            }
                        ),
                        onClick = onPickImage,
                        trailingContent = {
                            Icon(
                                imageVector = ZToolIcons.ArrowForward,
                                contentDescription = null,
                                tint = LocalZToolColorScheme.current.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    )
                    ZToolSwitchRow(
                        title = stringResource(
                            R.string.settings_about_device_info_header_auto_frame_title
                        ),
                        summary = stringResource(
                            R.string.settings_about_device_info_header_auto_frame_summary
                        ),
                        checked = draftAutoFrame,
                        onCheckedChange = { draftAutoFrame = it },
                        padding = 16.dp,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    )
                    if (draftAutoFrame) {
                        ZToolPopupMenuSettingRow(
                            title = stringResource(
                                R.string.settings_about_device_info_header_frame_fit_mode_title
                            ),
                            value = fitModeLabels.getValue(draftFitMode),
                            options = HeaderFrameFitMode.entries,
                            optionLabel = { fitModeLabels.getValue(it) },
                            onOptionSelected = { draftFitMode = it },
                            modifier = Modifier.clip(RoundedCornerShape(12.dp))
                        )
                        ZToolSwitchRow(
                            title = stringResource(
                                R.string.settings_about_device_info_header_extract_device_frame_title
                            ),
                            summary = stringResource(
                                R.string.settings_about_device_info_header_extract_device_frame_summary
                            ),
                            checked = draftExtractFrame,
                            onCheckedChange = { draftExtractFrame = it },
                            padding = 16.dp,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
        },
        confirmButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_confirm),
                onClick = {
                    onConfirm(draftEnabled, draftAutoFrame, draftExtractFrame, draftFitMode)
                }
            )
        },
        dismissButton = {
            ZToolTextButton(
                text = stringResource(R.string.common_cancel),
                isPrimary = false,
                onClick = onDismiss
            )
        }
    )
}
