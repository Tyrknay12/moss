package dev.tyrknay.moss.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.model.AuthMode
import dev.tyrknay.moss.core.ui.component.MossMark
import dev.tyrknay.moss.core.ui.theme.MossTheme

@Composable
fun AuthScreen(viewModel: AuthViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AuthContent(
        state = state,
        onServerUrlChange = viewModel::onServerUrlChange,
        onUsernameChange = viewModel::onUsernameChange,
        onSecretChange = viewModel::onSecretChange,
        onAuthModeChange = viewModel::onAuthModeChange,
        onToggleSecretVisible = viewModel::toggleSecretVisible,
        onSubmit = viewModel::submit,
    )
}

@Composable
fun AuthContent(
    state: AuthUiState,
    onServerUrlChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onSecretChange: (String) -> Unit,
    onAuthModeChange: (AuthMode) -> Unit,
    onToggleSecretVisible: () -> Unit,
    onSubmit: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier
                .size(460.dp)
                .offset(y = (-220).dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.radialGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0f),
                        ),
                    ),
                    CircleShape,
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Box(Modifier.padding(horizontal = 22.dp, vertical = 18.dp)) {
                    MossMark()
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.auth_title),
                style = MaterialTheme.typography.displaySmall,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.auth_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.authMode == AuthMode.TOKEN,
                            onClick = { onAuthModeChange(AuthMode.TOKEN) },
                            label = { Text(stringResource(R.string.auth_use_password)) },
                        )
                        FilterChip(
                            selected = state.authMode == AuthMode.API_KEY,
                            onClick = { onAuthModeChange(AuthMode.API_KEY) },
                            label = { Text(stringResource(R.string.auth_use_api_key)) },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.serverUrl,
                        onValueChange = onServerUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.auth_server_url)) },
                        placeholder = { Text(stringResource(R.string.auth_server_hint)) },
                        leadingIcon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    )
                    if (state.authMode == AuthMode.TOKEN) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = state.username,
                            onValueChange = onUsernameChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.auth_username)) },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.secret,
                        onValueChange = onSecretChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                stringResource(
                                    if (state.authMode == AuthMode.API_KEY) R.string.auth_api_key else R.string.auth_password,
                                ),
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = onToggleSecretVisible,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (state.secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = stringResource(
                                        if (state.secretVisible) R.string.auth_hide_password else R.string.auth_show_password,
                                    ),
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (state.secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            keyboard?.hide()
                            onSubmit()
                        }),
                    )
                    if (state.authMode == AuthMode.API_KEY) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.auth_api_key_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.error != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(state.error.messageRes()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            keyboard?.hide()
                            onSubmit()
                        },
                        enabled = state.canSubmit,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (state.loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(stringResource(R.string.auth_connect))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.auth_cleartext_note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

private fun AuthError.messageRes(): Int = when (this) {
    AuthError.INVALID_URL -> R.string.auth_error_invalid_url
    AuthError.CLEARTEXT -> R.string.auth_error_cleartext
    AuthError.WRONG_CREDENTIALS -> R.string.auth_error_wrong_credentials
    AuthError.INVALID_API_KEY -> R.string.auth_error_invalid_api_key
    AuthError.AUTH_UNSUPPORTED -> R.string.auth_error_auth_unsupported
    AuthError.UNREACHABLE -> R.string.auth_error_unreachable
    AuthError.SERVER -> R.string.auth_error_server
    AuthError.UNKNOWN -> R.string.auth_error_unknown
}

@Preview
@Composable
private fun AuthPreview() {
    MossTheme {
        AuthContent(
            state = AuthUiState(serverUrl = "http://192.168.1.10:4533", username = "tyrknay"),
            onServerUrlChange = {},
            onUsernameChange = {},
            onSecretChange = {},
            onAuthModeChange = {},
            onToggleSecretVisible = {},
            onSubmit = {},
        )
    }
}
