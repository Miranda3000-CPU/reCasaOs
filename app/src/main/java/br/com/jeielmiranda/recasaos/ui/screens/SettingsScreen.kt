package br.com.jeielmiranda.recasaos.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.BuildConfig
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.CyanTelemetry
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlueSoft
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.viewmodel.ControlCenterUiState

@Composable
fun SettingsScreen(
    state: ControlCenterUiState,
    onPollingIntervalChange: (Int) -> Unit,
    onConfirmBeforeStopChange: (Boolean) -> Unit,
    onCompactCardsChange: (Boolean) -> Unit,
    onAutoScrollLogsChange: (Boolean) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val prefs = state.preferences
    val pausedLabel = stringResource(R.string.settings_polling_paused)
    val intervals = listOf(3 to "3s", 5 to "5s", 10 to "10s", 30 to "30s", 0 to pausedLabel)

    val devUrl = stringResource(R.string.credits_developer_url)
    val reCasaOsUrl = stringResource(R.string.credits_recasaos_url)
    val casaOsUrl = stringResource(R.string.credits_casaos_url)
    val openLinkError = stringResource(R.string.credits_open_link_error)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Intervalo de polling
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                border = BorderStroke(1.dp, GraphiteBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_polling_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.settings_polling_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        intervals.forEach { (seconds, label) ->
                            FilterChip(
                                selected = prefs.pollingIntervalSec == seconds,
                                onClick = { onPollingIntervalChange(seconds) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlueSoft,
                                    selectedLabelColor = ElectricBlue
                                ),
                                modifier = Modifier.testTag("polling_chip_$seconds")
                            )
                        }
                    }
                }
            }
        }

        // Toggles de interface e segurança operacional
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                border = BorderStroke(1.dp, GraphiteBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_confirm_stop_title),
                        subtitle = stringResource(R.string.settings_confirm_stop_subtitle),
                        checked = prefs.confirmBeforeStop,
                        onCheckedChange = onConfirmBeforeStopChange,
                        testTag = "switch_confirm_stop"
                    )
                    HorizontalDivider(color = GraphiteBorder)
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_compact_title),
                        subtitle = stringResource(R.string.settings_compact_subtitle),
                        checked = prefs.compactCards,
                        onCheckedChange = onCompactCardsChange,
                        testTag = "switch_compact_cards"
                    )
                    HorizontalDivider(color = GraphiteBorder)
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_autoscroll_title),
                        subtitle = stringResource(R.string.settings_autoscroll_subtitle),
                        checked = prefs.autoScrollLogs,
                        onCheckedChange = onAutoScrollLogsChange,
                        testTag = "switch_autoscroll_logs"
                    )
                }
            }
        }

        // Segurança e rede
        item {
            Text(
                text = stringResource(R.string.settings_security_section),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                border = BorderStroke(1.dp, GraphiteBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.security_footer),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.LockOpen,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_protocol_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onClearHistory,
                        border = BorderStroke(1.dp, GraphiteBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_clear_history))
                    }
                }
            }
        }

        // Créditos e projeto oficial
        item {
            Text(
                text = stringResource(R.string.settings_credits_section),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                border = BorderStroke(1.dp, GraphiteBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column {
                    CreditLinkRow(
                        icon = Icons.Outlined.Person,
                        iconTint = ElectricBlue,
                        title = stringResource(R.string.credits_developer_title),
                        subtitle = stringResource(R.string.credits_developer_subtitle),
                        testTag = "credit_developer_row",
                        onClick = { openSafeHttpsUrl(context, devUrl, openLinkError) }
                    )
                    HorizontalDivider(
                        color = GraphiteBorder,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    CreditLinkRow(
                        icon = Icons.Outlined.Code,
                        iconTint = EmeraldOnline,
                        title = stringResource(R.string.credits_recasaos_title),
                        subtitle = stringResource(R.string.credits_recasaos_subtitle),
                        testTag = "credit_recasaos_row",
                        onClick = { openSafeHttpsUrl(context, reCasaOsUrl, openLinkError) }
                    )
                    HorizontalDivider(
                        color = GraphiteBorder,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    CreditLinkRow(
                        icon = Icons.Outlined.Public,
                        iconTint = CyanTelemetry,
                        title = stringResource(R.string.credits_casaos_title),
                        subtitle = stringResource(R.string.credits_casaos_subtitle),
                        testTag = "credit_casaos_row",
                        onClick = { openSafeHttpsUrl(context, casaOsUrl, openLinkError) }
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.credits_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Sobre
        item {
            Text(
                text = stringResource(R.string.settings_about_section),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                border = BorderStroke(1.dp, GraphiteBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${stringResource(R.string.app_subtitle)} · ${stringResource(R.string.settings_version_label)} ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CreditLinkRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = stringResource(R.string.cd_open_external_link),
            tint = TextTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun openSafeHttpsUrl(context: Context, url: String, errorMessage: String) {
    if (!url.startsWith("https://")) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = ElectricBlue
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
