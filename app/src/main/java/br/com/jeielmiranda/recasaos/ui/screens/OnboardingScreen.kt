package br.com.jeielmiranda.recasaos.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import br.com.jeielmiranda.recasaos.R
import br.com.jeielmiranda.recasaos.ui.components.ProtocolBadge
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldOnline
import br.com.jeielmiranda.recasaos.ui.theme.EmeraldSoft
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBg
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteCard
import br.com.jeielmiranda.recasaos.ui.theme.RoseError
import br.com.jeielmiranda.recasaos.ui.theme.RoseSoft
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.ui.theme.TextTertiary
import br.com.jeielmiranda.recasaos.viewmodel.AddressCheckState
import br.com.jeielmiranda.recasaos.viewmodel.LoginAttemptState

@Composable
fun OnboardingScreen(
    addressCheck: AddressCheckState,
    loginAttempt: LoginAttemptState,
    onCheckAddress: (String) -> Unit,
    onLoginAndConnect: (name: String, url: String, username: String, password: String) -> Unit,
    onSubmitTwoFactor: (String) -> Unit = {},
    onResetForm: () -> Unit,
    onResetLoginError: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GraphiteBg)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
                keyboard?.hide()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_server_hero_1797697879705),
                contentDescription = stringResource(R.string.cd_hero_illustration),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                GraphiteBg.copy(alpha = 0.55f),
                                GraphiteBg
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricBlue
                )
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.welcome_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, GraphiteBorder),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TwoStepServerForm(
                        name = name,
                        onNameChange = { name = it },
                        url = url,
                        onUrlChange = {
                            url = it
                            if (addressCheck !is AddressCheckState.Idle) onResetForm()
                        },
                        username = username,
                        onUsernameChange = {
                            username = it
                            if (loginAttempt is LoginAttemptState.Failed) onResetLoginError()
                        },
                        password = password,
                        onPasswordChange = {
                            password = it
                            if (loginAttempt is LoginAttemptState.Failed) onResetLoginError()
                        },
                        isEditing = false,
                        addressCheck = addressCheck,
                        loginAttempt = loginAttempt,
                        onCheckAddress = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            onCheckAddress(url)
                        },
                        onChangeAddress = onResetForm,
                        onSubmitLogin = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            onLoginAndConnect(name, url, username, password)
                        },
                        submitLabel = stringResource(R.string.action_connect_save),
                        onSubmitTwoFactor = onSubmitTwoFactor
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = ElectricBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.security_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun TwoStepServerForm(
    name: String,
    onNameChange: (String) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    isEditing: Boolean,
    addressCheck: AddressCheckState,
    loginAttempt: LoginAttemptState,
    onCheckAddress: () -> Unit,
    onChangeAddress: () -> Unit,
    onSubmitLogin: () -> Unit,
    submitLabel: String,
    onSubmitTwoFactor: (String) -> Unit = {}
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var twoFactorCode by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = GraphiteCard,
        unfocusedContainerColor = GraphiteCard,
        focusedBorderColor = ElectricBlue,
        unfocusedBorderColor = GraphiteBorder
    )
    val isReachable = addressCheck is AddressCheckState.Reachable || isEditing

    Text(
        text = stringResource(R.string.step_1_address),
        style = MaterialTheme.typography.labelMedium,
        color = if (isReachable) EmeraldOnline else ElectricBlue
    )

    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(R.string.field_server_name)) },
        placeholder = { Text(stringResource(R.string.field_server_name_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Label, contentDescription = null, tint = TextSecondary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) }
        ),
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("server_name_input")
    )

    OutlinedTextField(
        value = url,
        onValueChange = onUrlChange,
        enabled = isEditing || addressCheck !is AddressCheckState.Reachable,
        label = { Text(stringResource(R.string.field_server_url)) },
        placeholder = { Text(stringResource(R.string.field_server_url_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Dns, contentDescription = null, tint = TextSecondary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            imeAction = if (isReachable) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusManager.moveFocus(FocusDirection.Down) },
            onDone = {
                focusManager.clearFocus()
                keyboard?.hide()
                if (!isReachable) onCheckAddress()
            }
        ),
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("server_url_input")
    )

    val trimmedUrl = url.trim()
    if (trimmedUrl.startsWith("http://", ignoreCase = true) || trimmedUrl.startsWith("https://", ignoreCase = true)) {
        val isHttps = trimmedUrl.startsWith("https://", ignoreCase = true)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProtocolBadge(isHttps = isHttps)
        }
        if (!isHttps && !isReachable) {
            Text(
                text = stringResource(R.string.http_security_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
    }

    if (addressCheck is AddressCheckState.Unreachable) {
        Surface(
            color = RoseSoft,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RoseError.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = RoseError,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = addressCheck.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    if (!isReachable) {
        Button(
            onClick = {
                focusManager.clearFocus()
                keyboard?.hide()
                onCheckAddress()
            },
            enabled = addressCheck !is AddressCheckState.Checking,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("check_address_button")
        ) {
            if (addressCheck is AddressCheckState.Checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_checking_reachable))
            } else {
                Icon(
                    imageVector = Icons.Outlined.NetworkCheck,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_check_reachable),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (addressCheck is AddressCheckState.Reachable) {
        Surface(
            color = EmeraldSoft,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldOnline,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.server_reachable_fmt, addressCheck.latencyMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onChangeAddress) {
                    Text(stringResource(R.string.action_change_address))
                }
            }
        }
    }

    AnimatedVisibility(
        visible = isReachable,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HorizontalDivider(
                color = GraphiteBorder,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = stringResource(R.string.step_2_credentials),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricBlue
            )

            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                label = { Text(stringResource(R.string.field_username)) },
                placeholder = { Text(stringResource(R.string.field_username_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("server_username_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = {
                    Text(
                        if (isEditing) stringResource(R.string.field_password_optional, stringResource(R.string.field_password))
                        else stringResource(R.string.field_password)
                    )
                },
                placeholder = {
                    Text(
                        if (isEditing) stringResource(R.string.field_password_keep_hint)
                        else stringResource(R.string.field_password_hint)
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextSecondary) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(
                                if (passwordVisible) R.string.cd_hide_password else R.string.cd_show_password
                            ),
                            tint = TextSecondary
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        onSubmitLogin()
                    }
                ),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("server_password_input")
            )

            if (loginAttempt is LoginAttemptState.TwoFactorRequired) {
                Text(
                    text = stringResource(R.string.two_factor_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.two_factor_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = twoFactorCode,
                    onValueChange = { twoFactorCode = it },
                    label = { Text(stringResource(R.string.two_factor_code_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            onSubmitTwoFactor(twoFactorCode)
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("two_factor_code_input")
                )
                loginAttempt.error?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseError
                    )
                }
            }

            if (loginAttempt is LoginAttemptState.Failed) {
                Surface(
                    color = RoseSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = RoseError,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = loginAttempt.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Button(
                onClick = {
                    focusManager.clearFocus()
                    keyboard?.hide()
                    if (loginAttempt is LoginAttemptState.TwoFactorRequired) {
                        onSubmitTwoFactor(twoFactorCode)
                    } else {
                        onSubmitLogin()
                    }
                },
                enabled = loginAttempt !is LoginAttemptState.Authenticating,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_connect_button")
            ) {
                if (loginAttempt is LoginAttemptState.Authenticating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_authenticating))
                } else {
                    Text(
                        text = if (loginAttempt is LoginAttemptState.TwoFactorRequired) {
                            stringResource(R.string.two_factor_submit)
                        } else {
                            submitLabel
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
