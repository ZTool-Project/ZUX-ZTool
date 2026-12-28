package com.qimian233.ztool.ui.components

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.data.keys.HowToRestart
import com.qimian233.ztool.data.keys.Scope
import com.qimian233.ztool.ui.theme.LocalZToolColorScheme
import com.qimian233.ztool.utils.DirtyScopeStore
import com.qimian233.ztool.utils.ScopeUtils
import com.qimian233.ztool.viewmodel.ScopeRestartUiState

/** One selectable scope entry for [ZToolRestartScopeDialog]. */
data class RestartScopeOption(
    val scope: Scope,
    val label: String,
    val modified: Boolean = false
)

/** Returns the localized display name string resource declared on [scope]. */
@StringRes
fun scopeRestartLabelRes(scope: Scope): Int = scope.labelRes

/**
 * Hosts both [ZToolRestartScopeDialog] and the promoted [ZToolRestartSystemDialog] for
 * multi-target feature screens, displaying standard success/failure toasts.
 */
@Composable
fun ZToolRestartScopeDialogs(
    scopes: List<Scope>,
    state: ScopeRestartUiState,
    onToggleScope: (Scope) -> Unit,
    onConfirmSelection: ((ScopeUtils.RestartResult) -> Unit) -> Unit,
    onDismissScopeDialog: () -> Unit,
    onConfirmSystemReboot: (((String) -> Unit) -> Unit)? = null,
    onDismissSystemDialog: () -> Unit = {},
    dirtyScopes: Set<Scope>? = null
) {
    val context = LocalContext.current
    val restartFailPrefix = stringResource(R.string.common_restart_fail_prefix)
    val globalDirtyScopes by DirtyScopeStore.dirtyScopes.collectAsState()
    val resolvedDirtyScopes = dirtyScopes ?: globalDirtyScopes

    if (state.showRestartScopeDialog) {
        val options = scopes.map { scope ->
            RestartScopeOption(
                scope = scope,
                label = stringResource(scopeRestartLabelRes(scope)),
                modified = scope in resolvedDirtyScopes
            )
        }
        ZToolRestartScopeDialog(
            options = options,
            selectedScopes = state.selectedRestartScopes,
            onToggleScope = onToggleScope,
            onConfirm = {
                onConfirmSelection { result ->
                    when (result) {
                        ScopeUtils.RestartResult.Success -> Toast.makeText(
                            context,
                            R.string.common_restart_success,
                            Toast.LENGTH_SHORT
                        ).show()
                        is ScopeUtils.RestartResult.PartialSuccess -> Toast.makeText(
                            context,
                            restartFailPrefix + result.failed.joinToString(),
                            Toast.LENGTH_SHORT
                        ).show()
                        is ScopeUtils.RestartResult.Failure -> Toast.makeText(
                            context,
                            restartFailPrefix + result.message,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onDismiss = onDismissScopeDialog
        )
    }

    if (state.showRestartSystemDialog && onConfirmSystemReboot != null) {
        ZToolRestartSystemDialog(
            title = stringResource(R.string.system_framework_restart_system_title),
            message = stringResource(R.string.system_framework_restart_system_message),
            onConfirm = {
                onConfirmSystemReboot { error ->
                    Toast.makeText(
                        context,
                        restartFailPrefix + error,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = onDismissSystemDialog
        )
    }
}

/**
 * Multi-select scope restart dialog allowing users to choose any subset of target scopes,
 * highlighting modified scopes and promoting to system reboot when any `Reboot` scope is chosen.
 */
@Composable
fun ZToolRestartScopeDialog(
    options: List<RestartScopeOption>,
    selectedScopes: Set<Scope>,
    onToggleScope: (Scope) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.common_restart_scope_picker_title)
) {
    val includesReboot = ScopeUtils.planRestart(selectedScopes) is ScopeUtils.RestartPlan.RebootSystem
    val hasModified = options.any { it.modified }
    val colors = LocalZToolColorScheme.current

    ZToolDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(
                        if (hasModified) {
                            R.string.common_restart_scope_picker_message
                        } else {
                            R.string.common_restart_scope_picker_empty_message
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                for (option in options) {
                    val checked = option.scope in selectedScopes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleScope(option.scope) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZToolCheckbox(
                            checked = checked,
                            onCheckedChange = { onToggleScope(option.scope) }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (option.modified) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.common_restart_scope_modified_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.primary
                                    )
                                }
                            }
                            Text(
                                text = if (option.scope.howToRestart == HowToRestart.Reboot) {
                                    stringResource(R.string.common_restart_scope_reboot_summary)
                                } else {
                                    option.scope.packageName
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (includesReboot) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.common_restart_scope_reboot_cover_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary
                    )
                }
            }
        },
        confirmButton = {
            ZToolTextButton(
                enabled = selectedScopes.isNotEmpty(),
                onClick = onConfirm,
                text = stringResource(
                    if (includesReboot) {
                        R.string.common_restart_scope_reboot_button
                    } else {
                        R.string.common_restart_yes
                    }
                )
            )
        },
        dismissButton = {
            ZToolTextButton(
                onClick = onDismiss,
                text = stringResource(R.string.common_restart_no),
                isPrimary = false
            )
        }
    )
}
