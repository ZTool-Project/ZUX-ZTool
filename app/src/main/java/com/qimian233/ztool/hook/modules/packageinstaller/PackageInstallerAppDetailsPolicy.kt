package com.qimian233.ztool.hook.modules.packageinstaller

import java.util.Locale

internal data class ApkMetrics(
    val versionName: String?,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val sizeBytes: Long?,
)

internal data class AppDetailsLabels(
    val versionName: String,
    val versionCode: String,
    val sdk: String,
    val appSize: String,
)

internal const val DETAILS_ARROW = "\u2192"

internal fun isStubApkMetrics(metrics: ApkMetrics): Boolean =
    metrics.versionName.isNullOrBlank() &&
        metrics.versionCode <= 0L &&
        metrics.minSdk <= 0 &&
        metrics.targetSdk <= 0 &&
        (metrics.sizeBytes == null || metrics.sizeBytes <= 0L)

internal fun formatApkSize(bytes: Long): String {
    val gb = 1024.0 * 1024.0 * 1024.0
    val mb = 1024.0 * 1024.0
    val kb = 1024.0
    return when {
        bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2fGB", bytes / gb)
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.2fMB", bytes / mb)
        bytes >= 1024L -> String.format(Locale.US, "%.2fKB", bytes / kb)
        else -> "${bytes}B"
    }
}

internal fun formatAppDetailsLines(
    installed: ApkMetrics?,
    incoming: ApkMetrics,
    labels: AppDetailsLabels,
): List<String> {
    if (isStubApkMetrics(incoming)) return emptyList()

    val lines = ArrayList<String>(4)
    val oldVersion = installed?.versionName?.takeIf { it.isNotBlank() }
    val newVersion = incoming.versionName?.takeIf { it.isNotBlank() }
    if (installed != null) {
        if (oldVersion != null || newVersion != null) {
            lines += "${labels.versionName}: ${oldVersion ?: "-"} $DETAILS_ARROW ${newVersion ?: "-"}"
        }
    } else if (newVersion != null) {
        lines += "${labels.versionName}: $newVersion"
    }

    if (incoming.versionCode > 0L || (installed != null && installed.versionCode > 0L)) {
        val codeText = if (installed != null) {
            "${installed.versionCode} $DETAILS_ARROW ${incoming.versionCode}"
        } else {
            "${incoming.versionCode}"
        }
        lines += "${labels.versionCode}: $codeText"
    }

    if (incoming.minSdk > 0 || incoming.targetSdk > 0) {
        val incomingSdk = "${incoming.minSdk}-${incoming.targetSdk}"
        val sdkText = if (installed != null && (installed.minSdk > 0 || installed.targetSdk > 0)) {
            "${installed.minSdk}-${installed.targetSdk} $DETAILS_ARROW $incomingSdk"
        } else {
            incomingSdk
        }
        lines += "${labels.sdk}: $sdkText"
    }

    val incomingSize = incoming.sizeBytes
    if (incomingSize != null && incomingSize > 0L) {
        val installedSize = installed?.sizeBytes
        val sizeText = if (installedSize != null && installedSize > 0L) {
            "${formatApkSize(installedSize)} $DETAILS_ARROW ${formatApkSize(incomingSize)}"
        } else {
            formatApkSize(incomingSize)
        }
        lines += "${labels.appSize}: $sizeText"
    }

    return lines
}

internal fun isSessionStagingDirName(dirName: String): Boolean =
    dirName.startsWith("vmdl") && dirName.endsWith(".tmp")

internal fun isExcludedStagingSidecar(fileName: String): Boolean =
    fileName.startsWith(".") ||
        fileName.endsWith(".idsig", ignoreCase = true) ||
        fileName.endsWith(".dm", ignoreCase = true) ||
        fileName.endsWith(".fsv_sig", ignoreCase = true)
