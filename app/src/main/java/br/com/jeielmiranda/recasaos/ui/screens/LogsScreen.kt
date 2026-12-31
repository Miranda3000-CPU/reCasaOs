package br.com.jeielmiranda.recasaos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.ui.theme.AmberSoft
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.CyanTelemetry
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlueSoft
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.JetBrainsMonoFontFamily
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.viewmodel.ControlCenterUiState
import kotlinx.coroutines.launch

private val TerminalBg = Color(0xFF0A0D12)

@Composable
fun LogsScreen(
    state: ControlCenterUiState,
    onSelectContainer: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onRefreshLogs: () -> Unit,
    onNotify: (String) -> Unit
) {
    var selectorExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val selectedContainer = remember(state.containers, state.selectedLogContainerId) {
        state.containers.firstOrNull { it.id == state.selectedLogContainerId }
    }
    val lines = state.filteredLogLines
    val copiedMsg = stringResource(R.string.logs_copied)

    LaunchedEffect(lines.size, state.preferences.autoScrollLogs) {
        if (state.preferences.autoScrollLogs && lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Cabeçalho + controles
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_logs),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                FilterChip(
                    selected = state.logsAutoRefresh,
                    onClick = { onToggleAutoRefresh(!state.logsAutoRefresh) },
                    label = { Text(stringResource(R.string.logs_auto_refresh)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlueSoft,
                        selectedLabelColor = ElectricBlue
                    ),
                    modifier = Modifier.testTag("logs_auto_chip")
                )

                IconButton(
                    onClick = {
                        if (lines.isNotEmpty()) {
                            clipboard.setText(AnnotatedString(lines.joinToString("\n")))
                            onNotify(copiedMsg)
                        }
                    },
                    enabled = lines.isNotEmpty(),
                    modifier = Modifier.testTag("logs_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.logs_copy),
                        tint = if (lines.isNotEmpty()) MaterialTheme.colorScheme.onSurface else TextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onRefreshLogs,
                    enabled = selectedContainer != null && !state.logsLoading,
                    modifier = Modifier.testTag("logs_refresh_button")
                ) {
                    if (state.logsLoading) {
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

            // Seletor de container
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedCard(
                    onClick = { if (state.containers.isNotEmpty()) selectorExpanded = true },
                    colors = CardDefaults.outlinedCardColors(containerColor = GraphiteCard),
                    border = BorderStroke(1.dp, GraphiteBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logs_container_selector")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Terminal,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = selectedContainer?.name ?: stringResource(R.string.logs_select_container),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        selectedContainer?.let { c ->
                            Text(
                                text = c.state,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (c.state.equals("running", true)) EmeraldOnline else TextTertiary
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = selectorExpanded,
                    onDismissRequest = { selectorExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    state.containers.forEach { container ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(container.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        container.image,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            },
                            onClick = {
                                selectorExpanded = false
                                onSelectContainer(container.id)
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.logSearch,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.logs_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (state.logSearch.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.logs_clear_filter),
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
                    .testTag("logs_search_input")
            )
        }

        // Terminal de logs
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp)
        ) {
            when {
                state.logsUnsupported -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AmberSoft),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.logs_unsupported_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = stringResource(R.string.logs_unsupported_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Surface(
                                color = TerminalBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GraphiteBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "GET /api/containers/{id}/logs?tail=150",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = CyanTelemetry,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
                lines.isEmpty() -> {
                    Surface(
                        color = TerminalBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, GraphiteBorder),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (state.logsLoading) {
                                    CircularProgressIndicator(
                                        color = ElectricBlue,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Terminal,
                                        contentDescription = null,
                                        tint = TextTertiary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = state.logsError ?: stringResource(R.string.logs_empty_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (state.logsError == null && !state.logsLoading) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.logs_empty_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    Surface(
                        color = TerminalBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, GraphiteBorder),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(rememberScrollState()),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            itemsIndexed(lines) { index, line ->
                                val lineColor = when {
                                    line.contains("ERROR", true) ||
                                        line.contains("FATAL", true) ||
                                        line.contains("EXCEPTION", true) -> RoseError
                                    line.contains("WARN", true) -> AmberWarning
                                    line.contains("INFO", true) -> CyanTelemetry
                                    else -> Color(0xFFCBD5E1)
                                }
                                Row {
                                    Text(
                                        text = "${index + 1}".padStart(3, ' '),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        color = TextTertiary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = line,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        color = lineColor
                                    )
                                }
                            }
                        }
                    }

                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                listState.animateScrollToItem(lines.lastIndex)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = ElectricBlue,
                        elevation = FloatingActionButtonDefaults.elevation(2.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .testTag("logs_scroll_bottom_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = stringResource(R.string.logs_scroll_bottom),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
