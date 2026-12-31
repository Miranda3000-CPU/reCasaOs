package br.com.jeielmiranda.recasaos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.data.remote.ContainerInfo
import br.com.jeielmiranda.recasaos.ui.components.ConnectionStatusPill
import br.com.jeielmiranda.recasaos.ui.components.MetricTelemetryCard
import br.com.jeielmiranda.recasaos.ui.components.ProtocolBadge
import br.com.jeielmiranda.recasaos.ui.components.StorageArchitectureSection
import br.com.jeielmiranda.recasaos.ui.theme.AmberSoft
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.CyanTelemetry
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.RoseSoft
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.util.Formatters
import br.com.jeielmiranda.recasaos.viewmodel.ConnectionStatus
import br.com.jeielmiranda.recasaos.viewmodel.ControlCenterUiState

@Composable
fun DashboardScreen(
    state: ControlCenterUiState,
    onRefresh: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenContainers: () -> Unit,
    onOpenLogsForContainer: (ContainerInfo) -> Unit
) {
    val activeServer = state.activeServer

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho do servidor ativo
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ElectricBlue.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.app_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                        }

                        ConnectionStatusPill(
                            status = state.connectionStatus,
                            latencyMs = state.lastLatencyMs
                        )

                        Spacer(Modifier.width(4.dp))

                        IconButton(
                            onClick = onRefresh,
                            enabled = !state.isRefreshing,
                            modifier = Modifier.testTag("dashboard_refresh_button")
                        ) {
                            if (state.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ElectricBlue
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (activeServer != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GraphiteBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenServers)
                                .testTag("active_server_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Dns,
                                    contentDescription = null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeServer.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = Formatters.displayHost(activeServer.baseUrl),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                ProtocolBadge(isHttps = activeServer.isHttps)
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.SwapHoriz,
                                    contentDescription = stringResource(R.string.nav_servers),
                                    tint = TextTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    state.lastUpdatedMillis?.let { ts ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.last_updated_fmt, Formatters.formatClockTime(ts)),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }

        // Banner de erro global (mantém dados anteriores visíveis)
        state.globalError?.let { errorMsg ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RoseSoft),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = RoseError,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRefresh,
                            colors = ButtonDefaults.textButtonColors(contentColor = RoseError),
                            modifier = Modifier.testTag("dashboard_retry_button")
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }

        // Seção de monitoramento
        item {
            Text(
                text = stringResource(R.string.section_monitoring),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        val metrics = state.metrics
        if (metrics != null) {
            item {
                val coresLabel = metrics.cpuCores?.let { stringResource(R.string.metric_cpu_cores_fmt, it) }
                val cpuSubtitle = buildList {
                    coresLabel?.let { add(it) }
                    metrics.cpuTempCelsius?.let { add("${it.toInt()}°C") }
                    metrics.cpuModel?.let { add(it) }
                }.joinToString(" · ").ifBlank { stringResource(R.string.metric_cpu_default_subtitle) }

                MetricTelemetryCard(
                    title = stringResource(R.string.metric_cpu),
                    valuePercent = metrics.cpuUsage,
                    subtitle = cpuSubtitle,
                    icon = Icons.Outlined.Speed,
                    accentColor = ElectricBlue,
                    history = state.history.cpu
                )
            }
            item {
                val ramSubtitle = if (metrics.memoryTotal > 0L) {
                    val freePart = if (metrics.memoryFree > 0L) {
                        " · ${stringResource(R.string.metric_free_fmt, Formatters.formatBytes(metrics.memoryFree))}"
                    } else ""
                    "${Formatters.formatBytes(metrics.memoryUsed)} / ${Formatters.formatBytes(metrics.memoryTotal)}$freePart"
                } else {
                    stringResource(R.string.metric_ram_default_subtitle)
                }
                MetricTelemetryCard(
                    title = stringResource(R.string.metric_ram),
                    valuePercent = metrics.memoryUsage,
                    subtitle = ramSubtitle,
                    icon = Icons.Outlined.Memory,
                    accentColor = CyanTelemetry,
                    history = state.history.ram
                )
            }
            item {
                val diskSubtitle = if (metrics.diskTotal > 0L) {
                    val freePart = if (metrics.diskFree > 0L) {
                        " · ${stringResource(R.string.metric_free_fmt, Formatters.formatBytes(metrics.diskFree))}"
                    } else ""
                    "${Formatters.formatBytes(metrics.diskUsed)} / ${Formatters.formatBytes(metrics.diskTotal)}$freePart"
                } else {
                    stringResource(R.string.metric_disk_default_subtitle)
                }
                MetricTelemetryCard(
                    title = stringResource(R.string.metric_disk),
                    valuePercent = metrics.diskUsage,
                    subtitle = diskSubtitle,
                    icon = Icons.Outlined.Storage,
                    accentColor = EmeraldOnline,
                    history = state.history.disk
                )
            }
        } else {
            item {
                val isUnsupported = state.metricsUnsupported
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUnsupported) AmberSoft else MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isUnsupported) AmberWarning.copy(alpha = 0.4f) else GraphiteBorder
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.connectionStatus == ConnectionStatus.CONNECTING && !isUnsupported) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = ElectricBlue
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (isUnsupported) AmberWarning else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = when {
                                    isUnsupported -> stringResource(R.string.metrics_unsupported_title)
                                    state.metricsError != null -> state.metricsError
                                    else -> stringResource(R.string.metrics_empty)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isUnsupported) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.metrics_unsupported_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Arquitetura de discos físicos, partições e volumes montados
        item {
            Spacer(Modifier.height(2.dp))
            StorageArchitectureSection(storage = state.storage)
        }

        // Resumo dos containers
        item {
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_summary),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onOpenContainers,
                    modifier = Modifier.testTag("dashboard_see_all_containers")
                ) {
                    Text(stringResource(R.string.nav_containers))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryStatCard(
                    label = stringResource(R.string.containers_active),
                    count = state.activeContainersCount,
                    accent = EmeraldOnline,
                    onClick = onOpenContainers,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatCard(
                    label = stringResource(R.string.containers_stopped),
                    count = state.stoppedContainersCount,
                    accent = TextSecondary,
                    onClick = onOpenContainers,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatCard(
                    label = stringResource(R.string.containers_total),
                    count = state.containers.size,
                    accent = ElectricBlue,
                    onClick = onOpenContainers,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Containers em destaque (máx. 4)
        if (state.containers.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.section_attention),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(state.containers.take(4), key = { it.id }) { container ->
                val isRunning = container.state.equals("running", ignoreCase = true)
                Card(
                    colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                    border = BorderStroke(1.dp, GraphiteBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLogsForContainer(container) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(
                                    if (isRunning) EmeraldOnline else TextTertiary,
                                    CircleShape
                                )
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = container.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = container.image,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRunning) stringResource(R.string.state_active) else container.state,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRunning) EmeraldOnline else TextSecondary
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    count: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, GraphiteBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = accent
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
