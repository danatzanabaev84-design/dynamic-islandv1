package com.islandone.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.islandone.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IslandContent(
    state: IslandUiState,
    onToggle: () -> Unit,
    onCollapseSettled: () -> Unit,
) {
    if (!state.ready) return

    val geo = state.geometry
    val sizeSpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
    val width by animateDpAsState(
        targetValue = if (state.expanded) state.expandedWidthDp.dp else geo.compactWidthDp.dp,
        animationSpec = sizeSpec,
        label = "islandWidth",
        finishedListener = { if (!state.expanded) onCollapseSettled() },
    )
    val height by animateDpAsState(
        targetValue = if (state.expanded) state.expandedHeightDp.dp else geo.compactHeightDp.dp,
        animationSpec = sizeSpec,
        label = "islandHeight",
    )
    val corner by animateDpAsState(
        targetValue = if (state.expanded) state.cornerRadiusDp.dp else (geo.compactHeightDp / 2f).dp,
        animationSpec = sizeSpec,
        label = "islandCorner",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (state.expanded) 1f else 0f,
        animationSpec = tween(180),
        label = "islandContentAlpha",
    )
    val clickLabel = stringResource(R.string.island_toggle_label)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(width, height)
                .clip(RoundedCornerShape(corner))
                .background(Color(state.color))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = clickLabel,
                    onClick = onToggle,
                ),
        ) {
            if (contentAlpha > 0.01f) {
                ExpandedPanel(
                    topInsetDp = geo.compactHeightDp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .requiredSize(state.expandedWidthDp.dp, state.expandedHeightDp.dp)
                        .alpha(contentAlpha),
                )
            }
        }
    }
}

/** Содержимое раскрытого режима этапа 1: реальные системные время, дата и заряд батареи. */
@Composable
private fun ExpandedPanel(topInsetDp: Float, modifier: Modifier) {
    val context = LocalContext.current
    val now by produceState(initialValue = Date()) {
        while (true) {
            value = Date()
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    val timeText = DateFormat.getTimeFormat(context).format(now)
    val dateText = SimpleDateFormat(
        DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"),
        Locale.getDefault(),
    ).format(now)
    val battery by rememberBatteryInfo()

    Column(
        modifier = modifier.padding(top = (topInsetDp + 4f).dp, start = 24.dp, end = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(text = timeText, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Text(text = dateText, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
            }
            battery?.let { info ->
                Text(
                    text = stringResource(
                        if (info.charging) R.string.battery_charging_format else R.string.battery_format,
                        info.percent,
                    ),
                    color = Color.White,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

private data class BatteryInfo(val percent: Int, val charging: Boolean)

private fun readBattery(intent: Intent?): BatteryInfo? {
    intent ?: return null
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return BatteryInfo(level * 100 / scale, charging)
}

@Composable
private fun rememberBatteryInfo(): State<BatteryInfo?> {
    val context = LocalContext.current
    val filter = remember { IntentFilter(Intent.ACTION_BATTERY_CHANGED) }
    val state = remember { mutableStateOf(readBattery(context.registerReceiver(null, filter))) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                state.value = readBattery(intent)
            }
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}
