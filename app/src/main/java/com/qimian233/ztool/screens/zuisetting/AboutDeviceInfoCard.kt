package com.qimian233.ztool.screens.zuisetting

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import com.qimian233.ztool.data.settings.CustomizeAboutDeviceInfoState
import com.qimian233.ztool.data.settings.HeaderFrameFitMode
import com.qimian233.ztool.ui.components.HighlightableSettingRow
import com.qimian233.ztool.ui.components.ZListItem
import com.qimian233.ztool.ui.components.ZToolDialog
import com.qimian233.ztool.ui.components.ZToolOutlinedTextField
import com.qimian233.ztool.ui.components.ZToolPopupMenuSettingRow
import com.qimian233.ztool.ui.components.ZToolSwitchRow
import com.qimian233.ztool.ui.components.ZToolTextButton
import com.qimian233.ztool.ui.icons.ZToolIcons
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme

/** Interactive section identifiers inside the About Device preview card. */
internal enum class AboutDeviceInfoDialog {
    HEADER,
    MODEL,
    CPU,
    RAM,
    ROM,
    SOFTWARE
}

/** Imitates the ZUI "About tablet" card with clickable preview rows and dialog triggers. */
@Composable
internal fun AboutDeviceInfoCard(
    state: CustomizeAboutDeviceInfoState,
    headerPreviewBitmap: Bitmap?,
    onOpenDialog: (AboutDeviceInfoDialog) -> Unit
) {
    val colorScheme = LocalZToolColorScheme.current
    val defaultText = stringResource(R.string.settings_about_device_info_default_label)

    fun displayValue(enabled: Boolean, value: String): Pair<String, Boolean> {
        val trimmed = value.trim()
        return if (enabled && trimmed.isNotEmpty()) trimmed to true else defaultText to false
    }

    val modelDisplay = displayValue(state.modelEnabled, state.model)
    val cpuDisplay = displayValue(state.cpuEnabled, state.cpu)
    val romDisplay = displayValue(state.romEnabled, state.rom)
    val ramDisplay = displayValue(state.ramEnabled, state.ram)
    val softwareDisplay = displayValue(state.softwareEnabled, state.software)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HighlightableSettingRow(
            highlightKey = "settings_detail_about_device_info_header",
            fillMaxWidth = false,
            shape = RoundedCornerShape(16.dp)
        ) {
            AboutDeviceHeaderPreview(
                headerPreviewBitmap = headerPreviewBitmap,
                onClick = { onOpenDialog(AboutDeviceInfoDialog.HEADER) }
            )
        }

        Text(
            text = modelDisplay.first,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = if (modelDisplay.second) colorScheme.primary else colorScheme.onSurface,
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
                icon = ZToolIcons.TabletAndroid,
                iconTint = colorScheme.onSurfaceVariant,
                title = stringResource(R.string.settings_about_device_info_device_name_label),
                value = defaultText,
                isModified = false,
                onClick = null
            )
            AboutDeviceRowDivider()
            AboutDeviceInlineRow(
                icon = ZToolIcons.Update,
                iconTint = colorScheme.primary,
                title = stringResource(R.string.settings_about_device_info_system_update_label),
                value = softwareDisplay.first,
                isModified = softwareDisplay.second,
                onClick = { onOpenDialog(AboutDeviceInfoDialog.SOFTWARE) }
            )
        }

        AboutDeviceSubCard {
            HighlightableSettingRow(highlightKey = "settings_detail_about_device_info_model") {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.Info,
                    iconTint = colorScheme.primary,
                    title = stringResource(R.string.settings_about_device_info_model_hardware_label),
                    value = modelDisplay.first,
                    isModified = modelDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.MODEL) }
                )
            }
            AboutDeviceRowDivider()
            HighlightableSettingRow(highlightKey = "settings_detail_about_device_info_cpu") {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.Memory,
                    iconTint = colorScheme.primary,
                    title = stringResource(R.string.settings_about_device_info_processor_label),
                    value = cpuDisplay.first,
                    isModified = cpuDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.CPU) }
                )
            }
            AboutDeviceRowDivider()
            HighlightableSettingRow(highlightKey = "settings_detail_about_device_info_rom") {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.Storage,
                    iconTint = colorScheme.primary,
                    title = stringResource(R.string.settings_about_device_info_storage_label),
                    value = romDisplay.first,
                    isModified = romDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.ROM) }
                )
            }
            AboutDeviceRowDivider()
            HighlightableSettingRow(highlightKey = "settings_detail_about_device_info_ram") {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.DataUsage,
                    iconTint = colorScheme.primary,
                    title = stringResource(R.string.settings_about_device_info_memory_label),
                    value = ramDisplay.first,
                    isModified = ramDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.RAM) }
                )
            }
            AboutDeviceRowDivider()
            HighlightableSettingRow(highlightKey = "settings_detail_about_device_info_software") {
                AboutDeviceStackedRow(
                    icon = ZToolIcons.Layers,
                    iconTint = colorScheme.primary,
                    title = stringResource(R.string.settings_about_device_info_software_label),
                    value = softwareDisplay.first,
                    isModified = softwareDisplay.second,
                    onClick = { onOpenDialog(AboutDeviceInfoDialog.SOFTWARE) }
                )
            }
            AboutDeviceRowDivider()
            AboutDeviceStackedRow(
                icon = ZToolIcons.Android,
                iconTint = colorScheme.onSurfaceVariant,
                title = stringResource(R.string.settings_about_device_info_android_version_label),
                value = defaultText,
                isModified = false,
                onClick = null
            )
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
            .widthIn(max = 220.dp)
            .fillMaxWidth(0.72f)
            .height(132.dp)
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
private fun AboutDeviceRowDivider() {
    HorizontalDivider(
        color = LocalZToolColorScheme.current.outlineVariant.copy(alpha = 0.4f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun AboutDeviceInlineRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    isModified: Boolean,
    onClick: (() -> Unit)?
) {
    val colorScheme = LocalZToolColorScheme.current
    val baseModifier = Modifier.fillMaxWidth()
    val rowModifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier
    Row(
        modifier = rowModifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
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
    iconTint: Color,
    title: String,
    value: String,
    isModified: Boolean,
    onClick: (() -> Unit)?
) {
    val colorScheme = LocalZToolColorScheme.current
    val baseModifier = Modifier.fillMaxWidth()
    val rowModifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier
    Row(
        modifier = rowModifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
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

/** Dialog for toggling and editing a single About Device text hook. */
@Composable
internal fun AboutDeviceInfoTextEditDialog(
    title: String,
    switchTitle: String,
    inputLabel: String,
    initialEnabled: Boolean,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (enabled: Boolean, value: String) -> Unit
) {
    var draftEnabled by remember(initialEnabled, initialValue) { mutableStateOf(initialEnabled) }
    var draftValue by remember(initialEnabled, initialValue) { mutableStateOf(initialValue) }

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZToolSwitchRow(
                    title = switchTitle,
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
                    .verticalScroll(rememberScrollState())
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZToolSwitchRow(
                    title = stringResource(R.string.settings_about_device_info_header_title),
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
