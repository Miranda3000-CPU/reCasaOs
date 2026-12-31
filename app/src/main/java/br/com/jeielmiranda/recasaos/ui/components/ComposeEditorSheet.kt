package br.com.jeielmiranda.recasaos.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.ui.theme.AmberSoft
import br.com.jeielmiranda.recasaos.ui.theme.AmberWarning
import br.com.jeielmiranda.recasaos.ui.theme.CyanTelemetry
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlueGlow
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlueSoft
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBg
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCardElevated
import br.com.jeielmiranda.recasaos.ui.theme.JetBrainsMonoFontFamily
import br.com.jeielmiranda.recasaos.ui.theme.OnAccent
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.RoseSoft
import br.com.jeielmiranda.recasaos.ui.theme.TextPrimary
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.viewmodel.ComposeEditorState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeEditorSheet(
    editorState: ComposeEditorState,
    onDraftChange: (String) -> Unit,
    onReload: () -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onNotify: (String) -> Unit
) {
    val container = editorState.container ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.compose_copied)

    var isEditMode by remember(container.id) { mutableStateOf(false) }
    var showConfirmApplyDialog by remember { mutableStateOf(false) }
    var showConfirmCloseDialog by remember { mutableStateOf(false) }

    val attemptClose = {
        if (editorState.isDirty) {
            showConfirmCloseDialog = true
        } else {
            onClose()
        }
    }

    ModalBottomSheet(
        onDismissRequest = attemptClose,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Code,
                    contentDescription = null,
                    tint = ElectricBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.compose_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = container.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        val content = editorState.draftYaml
                        if (content.isNotBlank()) {
                            clipboard.setText(AnnotatedString(content))
                            onNotify(copiedMsg)
                        }
                    },
                    enabled = editorState.draftYaml.isNotBlank(),
                    modifier = Modifier.testTag("compose_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.compose_copy),
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onReload,
                    enabled = !editorState.loading && !editorState.saving,
                    modifier = Modifier.testTag("compose_reload_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.compose_reload),
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = attemptClose,
                    enabled = !editorState.saving,
                    modifier = Modifier.testTag("compose_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.compose_close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (editorState.originalYaml.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isEditMode,
                        onClick = { isEditMode = false },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.compose_mode_view)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlueSoft,
                            selectedLabelColor = ElectricBlue,
                            selectedLeadingIconColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("compose_mode_view")
                    )
                    FilterChip(
                        selected = isEditMode,
                        onClick = { isEditMode = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.compose_mode_edit)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlueSoft,
                            selectedLabelColor = ElectricBlue,
                            selectedLeadingIconColor = ElectricBlue
                        ),
                        modifier = Modifier.testTag("compose_mode_edit")
                    )
                    Spacer(Modifier.weight(1f))
                    if (editorState.isDirty) {
                        Surface(
                            color = AmberSoft,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.compose_unsaved),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.compose_lines_fmt, editorState.draftYaml.lines().size),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                }
            }

            if (isEditMode && editorState.hasCasaOsMetadata) {
                ComposeBanner(
                    icon = Icons.Outlined.Info,
                    text = stringResource(R.string.compose_xcasaos_hint),
                    fg = CyanTelemetry,
                    bg = GraphiteCardElevated
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    editorState.loading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = ElectricBlue)
                            Text(
                                text = stringResource(R.string.compose_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    editorState.error != null && editorState.originalYaml.isBlank() -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = GraphiteCard),
                            border = BorderStroke(1.dp, GraphiteBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (editorState.isUnsupported) AmberWarning else RoseError,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (editorState.isUnsupported) R.string.compose_unsupported_title
                                        else R.string.compose_error_title
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = editorState.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                if (!editorState.isUnsupported) {
                                    TextButton(onClick = onReload) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_retry))
                                    }
                                }
                            }
                        }
                    }
                    isEditMode -> {
                        YamlEditorBox(
                            yaml = editorState.draftYaml,
                            enabled = !editorState.saving,
                            onValueChange = onDraftChange,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        YamlSyntaxViewer(
                            yaml = editorState.draftYaml,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            editorState.validationError?.let { msg ->
                ComposeBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = msg,
                    fg = RoseError,
                    bg = RoseSoft
                )
            }
            if (editorState.validationError == null) {
                editorState.validationWarning?.let { msg ->
                    ComposeBanner(
                        icon = Icons.Outlined.WarningAmber,
                        text = msg,
                        fg = AmberWarning,
                        bg = AmberSoft
                    )
                }
            }
            if (editorState.error != null && editorState.originalYaml.isNotBlank()) {
                ComposeBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    text = editorState.error,
                    fg = RoseError,
                    bg = RoseSoft
                )
            }

            if (editorState.originalYaml.isNotBlank() && (isEditMode || editorState.isDirty)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDiscard,
                        enabled = editorState.isDirty && !editorState.saving,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("compose_discard_button")
                    ) {
                        Text(stringResource(R.string.compose_discard))
                    }
                    Button(
                        onClick = { showConfirmApplyDialog = true },
                        enabled = editorState.isDirty && editorState.validationError == null && !editorState.saving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = OnAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("compose_save_button")
                    ) {
                        if (editorState.saving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = OnAccent
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.compose_applying))
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.compose_apply))
                        }
                    }
                }
            }
        }
    }

    if (showConfirmApplyDialog) {
        val bodyBase = stringResource(R.string.compose_confirm_apply_body, container.name)
        val warningText = editorState.validationWarning?.let {
            stringResource(R.string.compose_confirm_apply_warning_fmt, it)
        }.orEmpty()
        AlertDialog(
            onDismissRequest = { showConfirmApplyDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.compose_confirm_apply_title)) },
            text = { Text(bodyBase + warningText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmApplyDialog = false
                        onSave()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ElectricBlue),
                    modifier = Modifier.testTag("compose_confirm_apply_button")
                ) {
                    Text(stringResource(R.string.compose_confirm_apply_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmApplyDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showConfirmCloseDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmCloseDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.compose_confirm_close_title)) },
            text = { Text(stringResource(R.string.compose_confirm_close_body, container.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmCloseDialog = false
                        onClose()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RoseError)
                ) {
                    Text(stringResource(R.string.compose_confirm_close_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCloseDialog = false }) {
                    Text(stringResource(R.string.compose_keep_editing))
                }
            }
        )
    }
}

@Composable
private fun YamlSyntaxViewer(
    yaml: String,
    modifier: Modifier = Modifier
) {
    val lines = remember(yaml) { yaml.lines() }
    val lineNumWidth = remember(lines.size) {
        (lines.size.toString().length.coerceAtLeast(2) * 9 + 12).dp
    }
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()

    val monoStyle = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.5.sp,
        lineHeight = 18.sp,
        color = TextPrimary
    )

    Box(
        modifier = modifier
            .background(GraphiteBg, RoundedCornerShape(12.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(vScroll)
                .padding(vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(lineNumWidth)
                    .padding(end = 8.dp),
                horizontalAlignment = Alignment.End
            ) {
                lines.forEachIndexed { idx, _ ->
                    Text(
                        text = "${idx + 1}",
                        style = monoStyle.copy(color = TextTertiary)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .background(GraphiteBorder)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
                    .padding(horizontal = 10.dp)
            ) {
                lines.forEach { line ->
                    Text(
                        text = remember(line) { highlightYamlLine(line) },
                        style = monoStyle,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun YamlEditorBox(
    yaml: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()

    val editorStyle = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 12.sp,
        lineHeight = 18.5.sp,
        color = TextPrimary
    )

    Box(
        modifier = modifier
            .background(GraphiteBg, RoundedCornerShape(12.dp))
            .border(1.dp, ElectricBlue.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        BasicTextField(
            value = yaml,
            onValueChange = onValueChange,
            enabled = enabled,
            textStyle = editorStyle,
            cursorBrush = SolidColor(ElectricBlue),
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii
            ),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(vScroll)
                .horizontalScroll(hScroll)
                .testTag("compose_yaml_editor_input")
        )
    }
}

@Composable
private fun ComposeBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    fg: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = fg
            )
        }
    }
}

private fun highlightYamlLine(line: String): AnnotatedString = buildAnnotatedString {
    val trimmedStart = line.trimStart()
    if (trimmedStart.startsWith("#")) {
        withStyle(SpanStyle(color = TextTertiary)) {
            append(line)
        }
        return@buildAnnotatedString
    }

    val leadingSpaces = line.length - trimmedStart.length
    if (leadingSpaces > 0) {
        append(line.substring(0, leadingSpaces))
    }

    var rest = trimmedStart
    if (rest.startsWith("- ")) {
        withStyle(SpanStyle(color = AmberWarning, fontWeight = FontWeight.SemiBold)) {
            append("- ")
        }
        rest = rest.removePrefix("- ")
    }

    val colonIndex = rest.indexOf(':')
    val isKeyValue = colonIndex > 0 &&
        !rest.startsWith("\"") &&
        !rest.startsWith("'") &&
        (colonIndex == rest.lastIndex || rest[colonIndex + 1] == ' ')

    if (isKeyValue) {
        val key = rest.substring(0, colonIndex)
        val afterKey = rest.substring(colonIndex)
        val keyColor = when {
            key == "x-casaos" -> EmeraldOnline
            key in setOf("services", "volumes", "networks", "name") -> CyanTelemetry
            else -> ElectricBlueGlow
        }
        withStyle(SpanStyle(color = keyColor, fontWeight = FontWeight.Medium)) {
            append(key)
        }
        withStyle(SpanStyle(color = TextTertiary)) {
            append(":")
        }
        val valuePart = afterKey.removePrefix(":")
        val commentIdx = valuePart.indexOf(" #")
        if (commentIdx >= 0) {
            withStyle(SpanStyle(color = TextPrimary)) {
                append(valuePart.substring(0, commentIdx))
            }
            withStyle(SpanStyle(color = TextTertiary)) {
                append(valuePart.substring(commentIdx))
            }
        } else {
            val trimmedVal = valuePart.trim()
            val valColor = when {
                trimmedVal in setOf("true", "false", "null") -> AmberWarning
                trimmedVal.startsWith("\"") || trimmedVal.startsWith("'") -> EmeraldOnline
                else -> TextPrimary
            }
            withStyle(SpanStyle(color = valColor)) {
                append(valuePart)
            }
        }
    } else {
        withStyle(SpanStyle(color = TextPrimary)) {
            append(rest)
        }
    }
}
