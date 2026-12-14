package com.qimian233.ztool.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qimian233.ztool.R
import com.qimian233.ztool.ui.layout.LocalZToolLayoutSpec
import com.qimian233.ztool.ui.layout.Tier
import kotlinx.coroutines.delay

private const val POST_MEMORY_STEPS = 12
private const val POST_STEP_DELAY_MS = 55L
private const val POST_LINE_DELAY_MS = 230L
private const val POST_FINISH_PAUSE_MS = 550L
private const val POST_DEFAULT_MEM_KB = 4194304L

private data class BiosPostSystemSnapshot(
    val deviceLine: String,
    val totalMemoryKb: Long,
    val androidLine: String
)

/** Full-screen 1998 Award BIOS POST self-test parody overlay; tap anywhere to skip. */
@Composable
internal fun BiosPostOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isNarrow = LocalZToolLayoutSpec.current.tier == Tier.Narrow
    val snapshot = remember(context) { readPostSnapshot(context) }

    var stage by remember { mutableIntStateOf(0) }
    var countedMemKb by remember { mutableLongStateOf(640L) }
    var memDone by remember { mutableStateOf(false) }

    LaunchedEffect(snapshot) {
        delay(220L)
        stage = 1
        val targetKb = snapshot.totalMemoryKb.coerceAtLeast(640L)
        for (i in 1..POST_MEMORY_STEPS) {
            delay(POST_STEP_DELAY_MS)
            countedMemKb = 640L + ((targetKb - 640L) * i) / POST_MEMORY_STEPS
        }
        countedMemKb = targetKb
        memDone = true
        for (nextStage in 2..5) {
            delay(POST_LINE_DELAY_MS)
            stage = nextStage
        }
        delay(POST_FINISH_PAUSE_MS)
        onFinished()
    }

    BackHandler { onFinished() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BiosColors.Black)
            .pointerInput(Unit) {
                detectTapGestures { onFinished() }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Award Modular BIOS v4.51PG, An Energy Star Ally",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BiosColors.White
                )
                Text(
                    text = "Copyright (C) 1984-2026, ZTool BIOS Systems",
                    style = MaterialTheme.typography.bodySmall,
                    color = BiosColors.LightGray
                )
            }
            if (!isNarrow) {
                Spacer(modifier = Modifier.width(12.dp))
                EnergyStarBox()
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = snapshot.deviceLine,
            style = MaterialTheme.typography.bodyMedium,
            color = BiosColors.Yellow
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (stage >= 1) {
            Text(
                text = "Memory Test : ${countedMemKb}K" + if (memDone) " OK" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = BiosColors.White
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (stage >= 2) {
            Text(
                text = "Award Plug and Play BIOS Extension v1.0A",
                style = MaterialTheme.typography.bodySmall,
                color = BiosColors.LightGray
            )
            Text(
                text = "Initialize Plug and Play Cards...",
                style = MaterialTheme.typography.bodySmall,
                color = BiosColors.LightGray
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (stage >= 3) {
            Text(
                text = snapshot.androidLine,
                style = MaterialTheme.typography.bodyMedium,
                color = BiosColors.White
            )
        }
        if (stage >= 4) {
            Text(
                text = "Detecting Primary Slave    ... LSPosed Bridge Interface",
                style = MaterialTheme.typography.bodyMedium,
                color = BiosColors.White
            )
            Text(
                text = "Detecting Secondary Master ... ZUXOS Hook Engine READY",
                style = MaterialTheme.typography.bodyMedium,
                color = BiosColors.White
            )
        }
        if (stage >= 5) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "CMOS checksum OK - Entering Setup...",
                style = MaterialTheme.typography.bodyMedium,
                color = BiosColors.Green
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = stringResource(R.string.common_bios_post_skip_hint),
            style = MaterialTheme.typography.bodySmall,
            color = BiosColors.White
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "12/14/1998-ZUXOS-CMOS-2A69KZ1AC-00",
            style = MaterialTheme.typography.labelSmall,
            color = BiosColors.LightGray
        )
    }
}

@Composable
private fun EnergyStarBox() {
    Column(
        modifier = Modifier
            .border(1.dp, BiosColors.Green)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "EPA POLLUTION PREVENTER",
            style = MaterialTheme.typography.labelSmall,
            color = BiosColors.Green
        )
        Text(
            text = "* ENERGY STAR *",
            style = MaterialTheme.typography.labelMedium,
            color = BiosColors.Yellow
        )
    }
}

private fun readPostSnapshot(context: Context): BiosPostSystemSnapshot {
    val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE
    } else {
        Build.HARDWARE
    }
    val memKb = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        if (info.totalMem > 0L) info.totalMem / 1024L else POST_DEFAULT_MEM_KB
    }.getOrDefault(POST_DEFAULT_MEM_KB)

    return BiosPostSystemSnapshot(
        deviceLine = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL} ($soc) Rev 1.98",
        totalMemoryKb = memKb,
        androidLine = "Detecting Primary Master   ... Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    )
}
