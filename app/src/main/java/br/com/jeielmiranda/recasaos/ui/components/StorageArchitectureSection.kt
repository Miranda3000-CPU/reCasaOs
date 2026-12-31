package br.com.jeielmiranda.recasaos.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.data.remote.DiskDevice
import br.com.jeielmiranda.recasaos.data.remote.DiskPartition
import br.com.jeielmiranda.recasaos.data.remote.StorageArchitecture
import br.com.jeielmiranda.recasaos.data.remote.StorageVolume
import br.com.jeielmiranda.recasaos.ui.theme.AmberSoft
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.CyanTelemetry
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlueSoft
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldSoft
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCardElevated
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.RoseSoft
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.util.Formatters

private const val MAX_DISK_TEMP_SCALE = 70f
private const val DISK_TEMP_WARM = 45
private const val DISK_TEMP_HIGH = 55

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageArchitectureSection(
    storage: StorageArchitecture,
    modifier: Modifier = Modifier
) {
    val totalPartitions = storage.disks.sumOf { it.partitions.size }
    var inspectingDisk by remember { mutableStateOf<DiskDevice?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.storage_section_title),
            style = MaterialTheme.typography.labelMedium,
            color = TextTertiary
        )

        if (storage.disks.isEmpty() && storage.volumes.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                border = BorderStroke(1.dp, GraphiteBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.storage_empty_msg),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StoragePillStat(
                label = stringResource(R.string.storage_stat_disks),
                value = storage.disks.size.toString(),
                accent = ElectricBlue,
                modifier = Modifier.weight(1f)
            )
            StoragePillStat(
                label = stringResource(R.string.storage_stat_partitions),
                value = totalPartitions.toString(),
                accent = CyanTelemetry,
                modifier = Modifier.weight(1f)
            )
            StoragePillStat(
                label = stringResource(R.string.storage_stat_volumes),
                value = storage.volumes.size.toString(),
                accent = EmeraldOnline,
                modifier = Modifier.weight(1f)
            )
        }

        if (storage.disks.isNotEmpty()) {
            SmartThermalSummaryBanner(disks = storage.disks)
        }

        if (storage.volumes.isNotEmpty()) {
            Text(
                text = stringResource(R.string.storage_volumes_title),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            storage.volumes.forEach { volume ->
                StorageVolumeCard(volume = volume)
            }
        }

        if (storage.disks.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.storage_disks_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
                Text(
                    text = stringResource(R.string.storage_tap_diagnostic),
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlue
                )
            }
            storage.disks.forEach { disk ->
                DiskDeviceCard(
                    disk = disk,
                    onClick = { inspectingDisk = disk }
                )
            }
        }
    }

    inspectingDisk?.let { disk ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectingDisk = null },
            sheetState = sheetState,
            contentWindowInsets = { WindowInsets(0) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            SmartDiagnosticSheetContent(disk = disk)
        }
    }
}

@Composable
private fun SmartThermalSummaryBanner(disks: List<DiskDevice>) {
    val reportingHealth = disks.filter { it.smartHealthy != null }
    val healthyCount = reportingHealth.count { it.smartHealthy == true }
    val failingCount = reportingHealth.count { it.smartHealthy == false }
    val maxTemp = disks.mapNotNull { it.temperatureCelsius }.maxOrNull()
    val hotDisks = disks.count { (it.temperatureCelsius ?: 0) >= DISK_TEMP_HIGH }

    val hasAlert = failingCount > 0 || hotDisks > 0
    val hasWarning = !hasAlert && maxTemp != null && maxTemp >= DISK_TEMP_WARM
    val accent = when {
        hasAlert -> RoseError
        hasWarning -> AmberWarning
        reportingHealth.isNotEmpty() || maxTemp != null -> EmeraldOnline
        else -> TextSecondary
    }
    val bg = when {
        hasAlert -> RoseSoft
        hasWarning -> AmberSoft
        else -> GraphiteCard
    }
    val border = when {
        hasAlert -> RoseError.copy(alpha = 0.5f)
        hasWarning -> AmberWarning.copy(alpha = 0.45f)
        else -> GraphiteBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_summary_banner"),
        color = bg,
        border = BorderStroke(1.dp, border),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = when {
                    hasAlert -> Icons.Outlined.ErrorOutline
                    hasWarning -> Icons.Outlined.WarningAmber
                    else -> Icons.Outlined.HealthAndSafety
                },
                contentDescription = stringResource(R.string.storage_diag_title),
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        failingCount > 0 -> stringResource(R.string.storage_smart_summary_fail_fmt, failingCount)
                        hotDisks > 0 -> stringResource(R.string.storage_smart_summary_hot_fmt, hotDisks, DISK_TEMP_HIGH)
                        hasWarning -> stringResource(R.string.storage_smart_summary_warm_fmt, maxTemp)
                        reportingHealth.isNotEmpty() -> stringResource(R.string.storage_smart_summary_healthy_fmt, healthyCount, reportingHealth.size)
                        maxTemp != null -> stringResource(R.string.storage_smart_summary_sensors)
                        else -> stringResource(R.string.storage_smart_summary_none)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (hasAlert || hasWarning) accent else MaterialTheme.colorScheme.onSurface
                )
                val baseSub = if (reportingHealth.isEmpty()) {
                    stringResource(R.string.storage_smart_sub_none)
                } else {
                    stringResource(R.string.storage_smart_sub_healthy_fmt, healthyCount, disks.size)
                }
                val maxPart = maxTemp?.let { " · ${stringResource(R.string.storage_smart_max_fmt, it)}" }.orEmpty()
                Text(
                    text = baseSub + maxPart,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            maxTemp?.let { temp ->
                Surface(
                    color = GraphiteCardElevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "$temp°C",
                        style = MaterialTheme.typography.titleSmall,
                        color = temperatureColor(temp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StoragePillStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = GraphiteCard,
        border = BorderStroke(1.dp, GraphiteBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(text = value, style = MaterialTheme.typography.titleLarge, color = accent)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun StorageVolumeCard(volume: StorageVolume) {
    val barColor = when {
        volume.usagePercent >= 90.0 -> RoseError
        volume.usagePercent >= 78.0 -> AmberWarning
        else -> EmeraldOnline
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteCard),
        border = BorderStroke(1.dp, GraphiteBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = volume.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = volume.path,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MiniTag(text = volume.fsType, bg = ElectricBlueSoft, fg = ElectricBlue)
            }

            LinearProgressIndicator(
                progress = { (volume.usagePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = barColor,
                trackColor = GraphiteCardElevated
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (volume.totalBytes > 0L) {
                        "${Formatters.formatBytes(volume.usedBytes)} / ${Formatters.formatBytes(volume.totalBytes)}"
                    } else {
                        stringResource(R.string.storage_capacity_unknown)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "${Formatters.formatPercent(volume.usagePercent)} · ${stringResource(R.string.metric_free_fmt, Formatters.formatBytes(volume.freeBytes))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = barColor
                )
            }

            if (volume.diskList.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.storage_devices_fmt, volume.diskList.joinToString(", ")),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiskDeviceCard(
    disk: DiskDevice,
    onClick: () -> Unit
) {
    val isFailing = disk.smartHealthy == false
    val isHot = (disk.temperatureCelsius ?: 0) >= DISK_TEMP_HIGH
    val borderColor = when {
        isFailing || isHot -> RoseError.copy(alpha = 0.55f)
        else -> GraphiteBorder
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteCard),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("disk_card_${disk.name}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (disk.isUsb || disk.removable) Icons.Outlined.Usb else Icons.Outlined.Storage,
                    contentDescription = null,
                    tint = if (isFailing || isHot) RoseError else ElectricBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = disk.model,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = disk.path + (disk.serial?.let { " · SN $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = Formatters.formatBytes(disk.sizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = stringResource(R.string.storage_cd_open_diag),
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmartHealthBadge(disk = disk)

                val mediaLabel = resolveMediaTypeLabel(disk)
                if (mediaLabel != null) {
                    MiniTag(mediaLabel, ElectricBlueSoft, ElectricBlue)
                }

                disk.transport?.uppercase()?.takeIf { it != mediaLabel && !(disk.isUsb && it == "USB") }?.let { bus ->
                    MiniTag(bus, GraphiteCardElevated, TextSecondary)
                }

                if (disk.isUsb) MiniTag("USB", AmberSoft, AmberWarning)
                if (disk.removable && !disk.isUsb) MiniTag(stringResource(R.string.storage_removable), AmberSoft, AmberWarning)
                if (disk.readOnly) MiniTag(stringResource(R.string.storage_read_only), GraphiteCardElevated, TextSecondary)
            }

            DiskTemperatureBar(temperatureCelsius = disk.temperatureCelsius)

            disk.powerOnHours?.let { hours ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.storage_power_on_fmt, formatHours(hours)),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            if (disk.partitions.isEmpty()) {
                Text(
                    text = stringResource(R.string.storage_no_partitions),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(start = 4.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    disk.partitions.forEach { part ->
                        PartitionTreeRow(partition = part)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartHealthBadge(disk: DiskDevice) {
    when {
        disk.smartHealthy == true -> MiniTag(stringResource(R.string.storage_smart_ok), EmeraldSoft, EmeraldOnline)
        disk.smartHealthy == false -> MiniTag(stringResource(R.string.storage_smart_fail), RoseSoft, RoseError)
        disk.smartStatus == "unavailable" -> MiniTag(stringResource(R.string.storage_smart_unavailable), GraphiteCardElevated, TextTertiary)
        disk.smartSupported == false -> MiniTag(stringResource(R.string.storage_smart_unsupported), GraphiteCardElevated, TextTertiary)
        disk.health != null -> MiniTag("S.M.A.R.T. ${disk.health}", AmberSoft, AmberWarning)
    }
}

@Composable
private fun DiskTemperatureBar(temperatureCelsius: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeviceThermostat,
                    contentDescription = stringResource(R.string.storage_temp_label),
                    tint = temperatureCelsius?.let(::temperatureColor) ?: TextTertiary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.storage_temp_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            if (temperatureCelsius != null) {
                val labelRes = when {
                    temperatureCelsius >= DISK_TEMP_HIGH -> R.string.storage_temp_high
                    temperatureCelsius >= DISK_TEMP_WARM -> R.string.storage_temp_warm
                    else -> R.string.storage_temp_normal
                }
                Text(
                    text = "$temperatureCelsius°C · ${stringResource(labelRes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = temperatureColor(temperatureCelsius)
                )
            } else {
                Text(
                    text = stringResource(R.string.storage_temp_standby),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
        LinearProgressIndicator(
            progress = {
                if (temperatureCelsius != null) {
                    (temperatureCelsius / MAX_DISK_TEMP_SCALE).coerceIn(0f, 1f)
                } else {
                    0f
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = temperatureCelsius?.let(::temperatureColor) ?: GraphiteCardElevated,
            trackColor = GraphiteCardElevated
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartDiagnosticSheetContent(disk: DiskDevice) {
    val smartColor = when (disk.smartHealthy) {
        true -> EmeraldOnline
        false -> RoseError
        null -> if (disk.smartSupported == false) TextTertiary else AmberWarning
    }
    val smartBg = when (disk.smartHealthy) {
        true -> EmeraldSoft
        false -> RoseSoft
        null -> GraphiteCardElevated
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.storage_diag_title),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricBlue
            )
            Text(
                text = disk.model,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = disk.path,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }

        Surface(
            color = smartBg,
            border = BorderStroke(1.dp, smartColor.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = when (disk.smartHealthy) {
                        true -> Icons.Outlined.CheckCircle
                        false -> Icons.Outlined.ErrorOutline
                        null -> Icons.Outlined.HealthAndSafety
                    },
                    contentDescription = null,
                    tint = smartColor,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (disk.smartHealthy) {
                            true -> stringResource(R.string.storage_diag_ok_title)
                            false -> stringResource(R.string.storage_diag_fail_title)
                            null -> when {
                                disk.smartSupported == false -> stringResource(R.string.storage_diag_unsupported_title)
                                disk.health != null -> stringResource(R.string.storage_diag_status_fmt, disk.health)
                                else -> stringResource(R.string.storage_diag_unknown_title)
                            }
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = smartColor
                    )
                    Text(
                        text = when (disk.smartHealthy) {
                            true -> stringResource(R.string.storage_diag_ok_body)
                            false -> stringResource(R.string.storage_diag_fail_body)
                            null -> stringResource(R.string.storage_diag_unknown_body)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteCard),
            border = BorderStroke(1.dp, GraphiteBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiskTemperatureBar(temperatureCelsius = disk.temperatureCelsius)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0°C", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    Text(stringResource(R.string.storage_temp_ideal), style = MaterialTheme.typography.labelSmall, color = EmeraldOnline)
                    Text(stringResource(R.string.storage_temp_alert), style = MaterialTheme.typography.labelSmall, color = RoseError)
                    Text("70°C", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteCard),
            border = BorderStroke(1.dp, GraphiteBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmartMetaRow(stringResource(R.string.storage_meta_capacity), Formatters.formatBytes(disk.sizeBytes))
                if (disk.vendor.isNotBlank()) SmartMetaRow(stringResource(R.string.storage_meta_vendor), disk.vendor)
                disk.serial?.let { SmartMetaRow(stringResource(R.string.storage_meta_serial), it) }
                resolveMediaTypeLabel(disk)?.let { SmartMetaRow(stringResource(R.string.storage_meta_media), it) }
                disk.transport?.let { SmartMetaRow(stringResource(R.string.storage_meta_bus), it.uppercase()) }
                SmartMetaRow(stringResource(R.string.storage_meta_block), disk.type)
                disk.smartSupported?.let {
                    SmartMetaRow(
                        stringResource(R.string.storage_meta_smart_support),
                        stringResource(if (it) R.string.storage_meta_yes else R.string.storage_meta_no)
                    )
                }
                disk.powerOnHours?.let {
                    SmartMetaRow(stringResource(R.string.storage_meta_power_on), formatHours(it))
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (disk.isUsb) MiniTag(stringResource(R.string.storage_usb_connection), AmberSoft, AmberWarning)
            if (disk.removable) MiniTag(stringResource(R.string.storage_removable), AmberSoft, AmberWarning)
            if (disk.readOnly) MiniTag(stringResource(R.string.storage_read_only), GraphiteCardElevated, TextSecondary)
            if (!disk.isUsb && !disk.removable && !disk.readOnly) {
                MiniTag(stringResource(R.string.storage_internal_rw), EmeraldSoft, EmeraldOnline)
            }
        }

        HorizontalDivider(color = GraphiteBorder)

        Text(
            text = stringResource(R.string.storage_partitions_count_fmt, disk.partitions.size),
            style = MaterialTheme.typography.labelMedium,
            color = TextTertiary
        )

        if (disk.partitions.isEmpty()) {
            Text(
                text = stringResource(R.string.storage_no_partitions_diag),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        } else {
            disk.partitions.forEach { part ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GraphiteCard, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PartitionTreeRow(partition = part)
                    part.uuid?.let { uuid ->
                        Text(
                            text = "UUID: $uuid",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                    if (part.usedBytes != null || part.availBytes != null) {
                        val usedTxt = part.usedBytes?.let { stringResource(R.string.storage_used_fmt, Formatters.formatBytes(it)) }
                        val freeTxt = part.availBytes?.let { stringResource(R.string.storage_free_fmt, Formatters.formatBytes(it)) }
                        Text(
                            text = listOfNotNull(usedTxt, freeTxt).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PartitionTreeRow(partition: DiskPartition) {
    val isMounted = partition.mountPoint.isNotBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GraphiteCardElevated.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(26.dp)
                .background(if (isMounted) EmeraldOnline else TextTertiary, RoundedCornerShape(999.dp))
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${partition.path} · ${partition.fsType}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isMounted) {
                    stringResource(R.string.storage_mounted_fmt, partition.mountPoint)
                } else {
                    stringResource(R.string.storage_unmounted)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isMounted) EmeraldOnline else TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = Formatters.formatBytes(partition.sizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun MiniTag(
    text: String,
    bg: Color,
    fg: Color
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

private fun temperatureColor(temp: Int): Color = when {
    temp >= DISK_TEMP_HIGH -> RoseError
    temp >= DISK_TEMP_WARM -> AmberWarning
    else -> EmeraldOnline
}

private fun resolveMediaTypeLabel(disk: DiskDevice): String? = when {
    disk.transport.equals("nvme", ignoreCase = true) ||
        disk.name.startsWith("nvme", ignoreCase = true) ||
        disk.path.contains("nvme", ignoreCase = true) -> "NVMe"
    disk.isRotational == false -> "SSD"
    disk.isRotational == true -> "HDD"
    else -> null
}

private fun formatHours(hours: Long): String {
    val days = hours / 24
    return if (days >= 1) "$hours h (${days} d)" else "$hours h"
}
