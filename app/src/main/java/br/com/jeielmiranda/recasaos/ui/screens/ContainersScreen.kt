package br.com.jeielmiranda.recasaos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.data.remote.ContainerInfo
import br.com.jeielmiranda.recasaos.ui.components.ComposeEditorSheet
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlueSoft
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldSoft
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.RoseSoft
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.viewmodel.ContainerFilter
import br.com.jeielmiranda.recasaos.viewmodel.ControlCenterUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContainersScreen(
    state: ControlCenterUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ContainerFilter) -> Unit,
    onRefresh: () -> Unit,
    onAction: (ContainerInfo, String) -> Unit,
    onOpenLogs: (ContainerInfo) -> Unit,
    onOpenCompose: (ContainerInfo) -> Unit,
    onComposeDraftChange: (String) -> Unit,
    onComposeReload: () -> Unit,
    onComposeDiscard: () -> Unit,
    onComposeSave: () -> Unit,
    onComposeClose: () -> Unit,
    onNotify: (String) -> Unit
) {
    var pendingStopContainer by remember { mutableStateOf<ContainerInfo?>(null) }
    var inspectingContainer by remember { mutableStateOf<ContainerInfo?>(null) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Cabeçalho + busca + filtros
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.nav_containers),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.containers_summary_fmt, state.activeContainersCount, state.containers.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isRefreshing,
                    modifier = Modifier.testTag("containers_refresh_button")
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
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = state.containerSearch,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_containers_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (state.containerSearch.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.action_clear_search),
                                tint = TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onSearch = { keyboardController?.hide(); focusManager.clearFocus() }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GraphiteCard,
                    unfocusedContainerColor = GraphiteCard,
                    focusedBorderColor = ElectricBlue,
                    unfocusedBorderColor = GraphiteBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("containers_search_input")
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.containerFilter == ContainerFilter.ALL,
                    onClick = { onFilterChange(ContainerFilter.ALL) },
                    label = { Text("${stringResource(R.string.filter_all)} (${state.containers.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlueSoft,
                        selectedLabelColor = ElectricBlue
                    ),
                    modifier = Modifier.testTag("filter_all_chip")
                )
                FilterChip(
                    selected = state.containerFilter == ContainerFilter.RUNNING,
                    onClick = { onFilterChange(ContainerFilter.RUNNING) },
                    label = { Text("${stringResource(R.string.filter_running)} (${state.activeContainersCount})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldSoft,
                        selectedLabelColor = EmeraldOnline
                    ),
                    modifier = Modifier.testTag("filter_running_chip")
                )
                FilterChip(
                    selected = state.containerFilter == ContainerFilter.STOPPED,
                    onClick = { onFilterChange(ContainerFilter.STOPPED) },
                    label = { Text("${stringResource(R.string.filter_stopped)} (${state.stoppedContainersCount})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RoseSoft,
                        selectedLabelColor = RoseError
                    ),
                    modifier = Modifier.testTag("filter_stopped_chip")
                )
            }
        }

        val list = state.filteredContainers
        if (list.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.containers_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.globalError ?: stringResource(R.string.containers_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("containers_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(if (state.preferences.compactCards) 8.dp else 12.dp)
            ) {
                items(list, key = { it.id }) { container ->
                    ContainerCard(
                        container = container,
                        compact = state.preferences.compactCards,
                        isBusy = state.inFlightContainerId == container.id,
                        onInspect = { inspectingContainer = container },
                        onStart = { onAction(container, "start") },
                        onStop = {
                            if (state.preferences.confirmBeforeStop) {
                                pendingStopContainer = container
                            } else {
                                onAction(container, "stop")
                            }
                        },
                        onRestart = { onAction(container, "restart") },
                        onViewLogs = { onOpenLogs(container) },
                        onOpenCompose = { onOpenCompose(container) }
                    )
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    // Diálogo de confirmação para parar container
    pendingStopContainer?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingStopContainer = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.confirm_stop_title)) },
            text = { Text(stringResource(R.string.confirm_stop_body, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingStopContainer = null
                        onAction(target, "stop")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RoseError),
                    modifier = Modifier.testTag("confirm_stop_button")
                ) {
                    Text(stringResource(R.string.action_stop))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStopContainer = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Folha de detalhes do container
    inspectingContainer?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectingContainer = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val copiedIdMsg = stringResource(R.string.id_copied)
                DetailRow(
                    label = stringResource(R.string.container_id_label),
                    value = target.id.take(24),
                    trailingCopy = {
                        clipboard.setText(AnnotatedString(target.id))
                        onNotify(copiedIdMsg)
                    }
                )
                DetailRow(
                    label = stringResource(R.string.container_image_label),
                    value = target.image
                )
                DetailRow(
                    label = stringResource(R.string.container_state_label),
                    value = target.state
                )
                DetailRow(
                    label = stringResource(R.string.container_status_label),
                    value = target.status
                )

                HorizontalDivider(color = GraphiteBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            inspectingContainer = null
                            onOpenLogs(target)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_view_logs))
                    }
                    TextButton(
                        onClick = {
                            inspectingContainer = null
                            onAction(target, "restart")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_restart))
                    }
                }
                TextButton(
                    onClick = {
                        inspectingContainer = null
                        onOpenCompose(target)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_compose_button")
                ) {
                    Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_open_compose))
                }
            }
        }
    }

    // Editor Docker Compose YAML
    if (state.composeEditor.container != null) {
        ComposeEditorSheet(
            editorState = state.composeEditor,
            onDraftChange = onComposeDraftChange,
            onReload = onComposeReload,
            onDiscard = onComposeDiscard,
            onSave = onComposeSave,
            onClose = onComposeClose,
            onNotify = onNotify
        )
    }
}

@Composable
private fun ContainerCard(
    container: ContainerInfo,
    compact: Boolean,
    isBusy: Boolean,
    onInspect: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onViewLogs: () -> Unit,
    onOpenCompose: () -> Unit
) {
    val isRunning = container.state.equals("running", ignoreCase = true)
    val accent = if (isRunning) EmeraldOnline else TextTertiary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("container_card_${container.id.take(8)}"),
        colors = CardDefaults.cardColors(containerColor = GraphiteCard),
        border = BorderStroke(1.dp, GraphiteBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Faixa lateral de status
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (compact) 84.dp else 112.dp)
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ElectricBlue
                        )
                    } else {
                        Surface(
                            color = if (isRunning) EmeraldSoft else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isRunning) stringResource(R.string.state_active) else container.state,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRunning) EmeraldOnline else TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (!compact) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = container.status,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(if (compact) 2.dp else 6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isRunning) {
                        ActionTextChip(
                            label = stringResource(R.string.action_start),
                            icon = Icons.Outlined.PlayArrow,
                            color = EmeraldOnline,
                            enabled = !isBusy,
                            onClick = onStart
                        )
                    } else {
                        ActionTextChip(
                            label = stringResource(R.string.action_stop),
                            icon = Icons.Outlined.Stop,
                            color = RoseError,
                            enabled = !isBusy,
                            onClick = onStop
                        )
                    }
                    ActionTextChip(
                        label = stringResource(R.string.action_restart),
                        icon = Icons.Outlined.RestartAlt,
                        color = AmberWarning,
                        enabled = !isBusy,
                        onClick = onRestart
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = onOpenCompose,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("compose_button_${container.id.take(8)}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Code,
                            contentDescription = "Docker Compose",
                            tint = ElectricBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onViewLogs,
                        enabled = !isBusy
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Terminal,
                            contentDescription = stringResource(R.string.action_view_logs),
                            tint = ElectricBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionTextChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: androidx.compose.ui.graphics.Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = color)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    trailingCopy: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (trailingCopy != null) {
            IconButton(onClick = trailingCopy) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.action_copy),
                    tint = ElectricBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
