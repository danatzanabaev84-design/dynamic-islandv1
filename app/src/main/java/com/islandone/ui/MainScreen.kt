package com.islandone.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.islandone.R
import com.islandone.data.IslandSettings
import kotlin.math.roundToInt

@Composable
fun MainScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val settingsState by vm.settings.collectAsState()
    var canDraw by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var ignoringBattery by remember { mutableStateOf(PermissionHelper.isIgnoringBatteryOptimizations(context)) }
    var pendingEnable by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canDraw = Settings.canDrawOverlays(context)
        ignoringBattery = PermissionHelper.isIgnoringBatteryOptimizations(context)
        if (pendingEnable && canDraw) {
            pendingEnable = false
            vm.setIslandEnabled(true)
        }
    }

    val s = settingsState ?: return

    fun requestEnable() {
        if (!Settings.canDrawOverlays(context)) {
            pendingEnable = true
            PermissionHelper.openOverlaySettings(context)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.setIslandEnabled(true)
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
            )

            SectionCard {
                SwitchRow(
                    title = stringResource(R.string.island_toggle_title),
                    subtitle = stringResource(R.string.island_toggle_subtitle),
                    checked = s.enabled,
                    onChecked = { on -> if (on) requestEnable() else vm.setIslandEnabled(false) },
                )
            }

            if (!canDraw) {
                InfoCard(
                    title = stringResource(R.string.perm_overlay_title),
                    text = stringResource(R.string.perm_overlay_text),
                ) {
                    Button(onClick = { PermissionHelper.openOverlaySettings(context) }) {
                        Text(stringResource(R.string.perm_overlay_button))
                    }
                    OutlinedButton(onClick = { PermissionHelper.openAppDetails(context) }) {
                        Text(stringResource(R.string.perm_details_button))
                    }
                }
            }

            if (!ignoringBattery) {
                InfoCard(
                    title = stringResource(R.string.battery_title),
                    text = stringResource(R.string.battery_text),
                ) {
                    OutlinedButton(onClick = { PermissionHelper.openBatterySettings(context) }) {
                        Text(stringResource(R.string.battery_button))
                    }
                }
            }

            SectionCard {
                SectionTitle(stringResource(R.string.section_position))
                SwitchRow(
                    title = stringResource(R.string.auto_cutout_title),
                    subtitle = stringResource(R.string.auto_cutout_subtitle),
                    checked = s.autoCutout,
                    onChecked = { v -> vm.change { setAutoCutout(v) } },
                )
                IntSlider(
                    title = stringResource(R.string.slider_width),
                    value = s.compactWidthDp,
                    range = IslandSettings.WIDTH_RANGE,
                    valueLabel = { stringResource(R.string.dp_format, it) },
                    onCommit = { v -> vm.change { setCompactWidth(v) } },
                )
                IntSlider(
                    title = stringResource(R.string.slider_height),
                    value = s.compactHeightDp,
                    range = IslandSettings.HEIGHT_RANGE,
                    enabled = !s.autoCutout,
                    valueLabel = { stringResource(R.string.dp_format, it) },
                    onCommit = { v -> vm.change { setCompactHeight(v) } },
                )
                if (s.autoCutout) {
                    Text(
                        text = stringResource(R.string.manual_only_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IntSlider(
                    title = stringResource(R.string.slider_offset),
                    value = s.offsetYDp,
                    range = IslandSettings.OFFSET_RANGE,
                    valueLabel = { stringResource(R.string.dp_format, it) },
                    onCommit = { v -> vm.change { setOffsetY(v) } },
                )
            }

            SectionCard {
                SectionTitle(stringResource(R.string.section_look))
                IntSlider(
                    title = stringResource(R.string.slider_corner),
                    value = s.cornerRadiusDp,
                    range = IslandSettings.CORNER_RANGE,
                    valueLabel = { stringResource(R.string.dp_format, it) },
                    onCommit = { v -> vm.change { setCornerRadius(v) } },
                )
                Text(
                    text = stringResource(R.string.color_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                ColorRow(
                    selected = s.colorArgb,
                    onSelect = { c -> vm.change { setColor(c) } },
                )
            }

            SectionCard {
                SectionTitle(stringResource(R.string.section_behavior))
                IntSlider(
                    title = stringResource(R.string.slider_collapse),
                    value = s.autoCollapseSeconds,
                    range = IslandSettings.COLLAPSE_RANGE,
                    valueLabel = {
                        if (it == 0) stringResource(R.string.collapse_never)
                        else stringResource(R.string.seconds_format, it)
                    },
                    onCommit = { v -> vm.change { setAutoCollapseSeconds(v) } },
                )
                SwitchRow(
                    title = stringResource(R.string.autostart_title),
                    subtitle = stringResource(R.string.autostart_subtitle),
                    checked = s.autoStartOnBoot,
                    onChecked = { v -> vm.change { setAutoStartOnBoot(v) } },
                )
                Text(
                    text = stringResource(R.string.landscape_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun InfoCard(title: String, text: String, actions: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            actions()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChecked)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun IntSlider(
    title: String,
    value: Int,
    range: IntRange,
    valueLabel: @Composable (Int) -> String,
    onCommit: (Int) -> Unit,
    enabled: Boolean = true,
) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = valueLabel(local.roundToInt()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onCommit(local.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            enabled = enabled,
        )
    }
}

@Composable
private fun ColorRow(selected: Int, onSelect: (Int) -> Unit) {
    val names = listOf(
        stringResource(R.string.color_black),
        stringResource(R.string.color_graphite),
        stringResource(R.string.color_navy),
        stringResource(R.string.color_wine),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IslandSettings.COLOR_PRESETS.forEachIndexed { index, argb ->
            val isSelected = argb == selected
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        border = BorderStroke(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                        ),
                        shape = CircleShape,
                    )
                    .semantics { contentDescription = names[index] }
                    .clickable { onSelect(argb) },
            )
        }
    }
}
