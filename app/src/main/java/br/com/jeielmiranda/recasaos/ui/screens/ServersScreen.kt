package br.com.jeielmiranda.recasaos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.data.repository.ServerProfile
import br.com.jeielmiranda.recasaos.ui.components.KeyProtectedBadge
import br.com.jeielmiranda.recasaos.ui.components.ProtocolBadge
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldSoft
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.util.Formatters
import br.com.jeielmiranda.recasaos.viewmodel.AddressCheckState
import br.com.jeielmiranda.recasaos.viewmodel.ControlCenterUiState
import br.com.jeielmiranda.recasaos.viewmodel.LoginAttemptState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServersScreen(
    state: ControlCenterUiState,
    onActivate: (ServerProfile) -> Unit,
    onDelete: (ServerProfile) -> Unit,
    onCheckAddress: (String) -> Unit,
    onLoginAndSave: (
        editingId: Long?,
        name: String,
        url: String,
        username: String,
        password: String,
        activate: Boolean,
        onSaved: () -> Unit
    ) -> Unit,
    onResetForm: () -> Unit,
    onResetLoginError: () -> Unit,
    onSubmitTwoFactor: (String) -> Unit = {}
) {
    var showFormSheet by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<ServerProfile?>(null) }
    var deletingServer by remember { mutableStateOf<ServerProfile?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.servers_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.servers_count_fmt, state.servers.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            if (state.servers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.Dns,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.servers_empty_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.servers_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("servers_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.servers, key = { it.id }) { server ->
                        ServerProfileCard(
                            server = server,
                            onActivate = { onActivate(server) },
                            onEdit = {
                                onResetForm()
                                editingServer = server
                                showFormSheet = true
                            },
                            onDelete = { deletingServer = server }
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                onResetForm()
                editingServer = null
                showFormSheet = true
            },
            containerColor = ElectricBlue,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.action_add_server)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_server_fab")
        )
    }

    if (showFormSheet) {
        val currentEdit = editingServer
        var name by remember(currentEdit?.id) { mutableStateOf(currentEdit?.name.orEmpty()) }
        var url by remember(currentEdit?.id) {
            mutableStateOf(currentEdit?.baseUrl?.trimEnd('/').orEmpty())
        }
        var username by remember(currentEdit?.id) { mutableStateOf(currentEdit?.username.orEmpty()) }
        var password by remember(currentEdit?.id) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = {
                onResetForm()
                showFormSheet = false
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            contentWindowInsets = { WindowInsets(0) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(
                        if (currentEdit == null) R.string.action_add_server else R.string.action_edit_server
                    ),
                    style = MaterialTheme.typography.headlineSmall
                )

                TwoStepServerForm(
                    name = name,
                    onNameChange = { name = it },
                    url = url,
                    onUrlChange = {
                        url = it
                        if (state.addressCheck !is AddressCheckState.Idle) onResetForm()
                    },
                    username = username,
                    onUsernameChange = {
                        username = it
                        if (state.loginAttempt is LoginAttemptState.Failed) onResetLoginError()
                    },
                    password = password,
                    onPasswordChange = {
                        password = it
                        if (state.loginAttempt is LoginAttemptState.Failed) onResetLoginError()
                    },
                    isEditing = currentEdit != null,
                    addressCheck = state.addressCheck,
                    loginAttempt = state.loginAttempt,
                    onCheckAddress = { onCheckAddress(url) },
                    onChangeAddress = onResetForm,
                    onSubmitLogin = {
                        onLoginAndSave(
                            currentEdit?.id,
                            name,
                            url,
                            username,
                            password,
                            currentEdit?.isActive ?: true
                        ) {
                            showFormSheet = false
                            editingServer = null
                        }
                    },
                    submitLabel = stringResource(
                        if (currentEdit == null) R.string.action_connect_save else R.string.action_save_anyway
                    ),
                    onSubmitTwoFactor = onSubmitTwoFactor
                )
            }
        }
    }

    deletingServer?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingServer = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.confirm_delete_title)) },
            text = { Text(stringResource(R.string.confirm_delete_body, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingServer = null
                        onDelete(target)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RoseError),
                    modifier = Modifier.testTag("confirm_delete_server_button")
                ) {
                    Text(stringResource(R.string.action_delete_server))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingServer = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ServerProfileCard(
    server: ServerProfile,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteCard),
        border = BorderStroke(
            1.dp,
            if (server.isActive) ElectricBlue.copy(alpha = 0.7f) else GraphiteBorder
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Dns,
                    contentDescription = null,
                    tint = if (server.isActive) ElectricBlue else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.displayHost(server.baseUrl),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (server.isActive) {
                    Surface(
                        color = EmeraldSoft,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldOnline,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.server_active_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOnline
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = server.username,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProtocolBadge(isHttps = server.isHttps)
                KeyProtectedBadge()
            }

            server.lastLatencyMs?.let { latency ->
                Text(
                    text = stringResource(R.string.servers_last_latency_fmt, latency),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!server.isActive) {
                    TextButton(
                        onClick = onActivate,
                        colors = ButtonDefaults.textButtonColors(contentColor = ElectricBlue)
                    ) {
                        Text(stringResource(R.string.action_set_active))
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.action_edit_server),
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete_server),
                        tint = RoseError,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
