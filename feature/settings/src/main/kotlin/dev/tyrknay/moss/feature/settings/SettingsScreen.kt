package dev.tyrknay.moss.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tyrknay.moss.core.data.repository.AuthState
import dev.tyrknay.moss.core.model.AppLanguage
import dev.tyrknay.moss.core.model.AppSettings
import dev.tyrknay.moss.core.model.AppTheme
import dev.tyrknay.moss.core.model.AuthMode
import dev.tyrknay.moss.core.model.DownloadQuality
import dev.tyrknay.moss.core.data.update.UpdateState
import dev.tyrknay.moss.core.ui.util.canInstallPackages
import dev.tyrknay.moss.core.ui.util.installApk
import dev.tyrknay.moss.core.ui.util.openInstallPermissionSettings
import dev.tyrknay.moss.core.model.StreamQuality
import dev.tyrknay.moss.core.ui.util.toSizeLabel

private const val GB = 1024L * 1024L * 1024L

@Composable
fun SettingsScreen(
    appVersion: String,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val auth by viewModel.authState.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheBytes.collectAsStateWithLifecycle()
    val downloadedCount by viewModel.downloadedCount.collectAsStateWithLifecycle()
    val downloadedBytes by viewModel.downloadedBytes.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val importedMessage = stringResource(R.string.settings_imported)
    val importFailedMessage = stringResource(R.string.settings_import_failed)

    var logoutDialog by remember { mutableStateOf(false) }
    var removeDialog by remember { mutableStateOf(false) }
    var feedDialog by remember { mutableStateOf(false) }
    var feedInput by remember(settings.updateFeedUrl) { mutableStateOf(settings.updateFeedUrl) }
    var installPermissionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.updateFeedUrl) {
        if (settings.updateFeedUrl.isNotBlank() && updateState == UpdateState.Idle) {
            viewModel.checkForUpdates()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(viewModel.exportSettings().toByteArray())
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            val imported = text != null && viewModel.importSettings(text)
            Toast.makeText(
                context,
                if (imported) importedMessage else importFailedMessage,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
            }
        }

        item { SettingsSectionTitle(stringResource(R.string.settings_account)) }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    when (val state = auth) {
                        is AuthState.LoggedIn -> {
                            Text(
                                text = state.profile.serverUrl,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = state.profile.username.ifBlank { "API key" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val info = state.serverInfo
                            Text(
                                text = listOfNotNull(
                                    info?.serverType,
                                    info?.serverVersion,
                                    if (info?.openSubsonic == true) stringResource(R.string.settings_open_subsonic) else null,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.offline) {
                                Text(
                                    text = stringResource(R.string.settings_offline),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Spacer(Modifier.padding(top = 8.dp))
                            OutlinedButton(onClick = { logoutDialog = true }) {
                                Text(stringResource(R.string.settings_logout))
                            }
                        }
                        else -> CircularProgressIndicator()
                    }
                }
            }
        }

        item { SettingsSectionTitle(stringResource(R.string.settings_appearance)) }
        item {
            ChipRow(
                title = stringResource(R.string.settings_theme),
                options = listOf(
                    AppTheme.SYSTEM to stringResource(R.string.settings_theme_system),
                    AppTheme.DARK to stringResource(R.string.settings_theme_dark),
                    AppTheme.LIGHT to stringResource(R.string.settings_theme_light),
                ),
                selected = settings.theme,
                onSelect = { value -> viewModel.setTheme(value as AppTheme) },
            )
        }
        item {
            SwitchRow(
                title = stringResource(R.string.settings_dynamic_color),
                subtitle = stringResource(R.string.settings_dynamic_color_desc),
                checked = settings.dynamicColor,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                onCheckedChange = viewModel::setDynamicColor,
            )
        }
        item {
            ChipRow(
                title = stringResource(R.string.settings_language),
                options = listOf(
                    AppLanguage.SYSTEM to stringResource(R.string.settings_language_system),
                    AppLanguage.EN to "English",
                    AppLanguage.RU to "Русский",
                ),
                selected = settings.language,
                onSelect = { value -> viewModel.setLanguage(value as AppLanguage) },
            )
        }

        item { SettingsSectionTitle(stringResource(R.string.settings_playback)) }
        item {
            ChoiceRow(
                title = stringResource(R.string.settings_stream_quality),
                current = qualityLabel(settings.streamQuality),
                options = StreamQuality.entries.map { it.name to qualityLabel(it) },
                onSelect = { name -> viewModel.setStreamQuality(StreamQuality.valueOf(name)) },
            )
        }
        item {
            ChoiceRow(
                title = stringResource(R.string.settings_download_quality),
                current = downloadQualityLabel(settings.downloadQuality),
                options = DownloadQuality.entries.map { it.name to downloadQualityLabel(it) },
                onSelect = { name -> viewModel.setDownloadQuality(DownloadQuality.valueOf(name)) },
            )
        }
        item {
            ChoiceRow(
                title = stringResource(R.string.settings_crossfade),
                current = if (settings.crossfadeSeconds == 0) {
                    stringResource(R.string.settings_crossfade_off)
                } else {
                    stringResource(R.string.settings_crossfade_value, settings.crossfadeSeconds)
                },
                options = listOf(0, 3, 5, 10).map {
                    it.toString() to if (it == 0) {
                        stringResource(R.string.settings_crossfade_off)
                    } else {
                        stringResource(R.string.settings_crossfade_value, it)
                    }
                },
                onSelect = { viewModel.setCrossfadeSeconds(it.toIntOrNull() ?: 0) },
            )
        }
        item {
            SwitchRow(
                title = stringResource(R.string.settings_replay_gain),
                subtitle = stringResource(R.string.settings_replay_gain_desc),
                checked = settings.replayGainEnabled,
                onCheckedChange = viewModel::setReplayGain,
            )
        }
        item {
            SwitchRow(
                title = stringResource(R.string.settings_scrobble),
                subtitle = stringResource(R.string.settings_scrobble_desc),
                checked = settings.scrobbleEnabled,
                onCheckedChange = viewModel::setScrobble,
            )
        }

        item { SettingsSectionTitle(stringResource(R.string.settings_storage)) }
        item {
            ChipRow(
                title = stringResource(R.string.settings_cache_limit),
                options = listOf(
                    GB to "1 GB",
                    2 * GB to "2 GB",
                    4 * GB to "4 GB",
                    8 * GB to "8 GB",
                ),
                selected = settings.cacheLimitBytes,
                onSelect = { value -> viewModel.setCacheLimit(value as Long) },
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_cache_size, cacheBytes.toSizeLabel()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_cache_restart),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = viewModel::clearCache) {
                    Text(stringResource(R.string.settings_clear_cache))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = pluralStringResource(R.plurals.settings_downloads_summary, downloadedCount, downloadedCount, downloadedBytes.toSizeLabel()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(onClick = { removeDialog = true }, enabled = downloadedCount > 0) {
                    Text(stringResource(R.string.settings_remove_downloads))
                }
            }
        }
        item {
            SwitchRow(
                title = stringResource(R.string.settings_allow_mobile_downloads),
                subtitle = stringResource(R.string.settings_allow_mobile_downloads_desc),
                checked = !settings.wifiOnlyDownloads,
                onCheckedChange = { allowed -> viewModel.setWifiOnly(!allowed) },
            )
        }
        item {
            SwitchRow(
                title = stringResource(R.string.settings_precache),
                subtitle = stringResource(R.string.settings_precache_desc),
                checked = settings.precacheEnabled,
                onCheckedChange = viewModel::setPrecacheEnabled,
            )
        }
        item {
            ActionRow(stringResource(R.string.settings_precache_now)) { viewModel.precacheNow() }
        }

        item { SettingsSectionTitle(stringResource(R.string.settings_backup)) }
        item {
            ActionRow(stringResource(R.string.settings_export)) { exportLauncher.launch("moss-settings.txt") }
        }
        item {
            ActionRow(stringResource(R.string.settings_import)) { importLauncher.launch(arrayOf("text/plain")) }
        }

        item { SettingsSectionTitle(stringResource(R.string.settings_updates)) }
        item {
            UpdateSection(
                state = updateState,
                feedUrl = settings.updateFeedUrl,
                onConfigureFeed = { feedInput = settings.updateFeedUrl; feedDialog = true },
                onCheck = {
                    if (settings.updateFeedUrl.isBlank()) {
                        feedInput = ""
                        feedDialog = true
                    } else {
                        viewModel.checkForUpdates()
                    }
                },
                onDownload = viewModel::downloadUpdate,
                onCancel = viewModel::cancelUpdate,
                onInstall = { file ->
                    if (!canInstallPackages(context)) {
                        installPermissionDialog = true
                    } else {
                        installApk(context, file)
                    }
                },
                onReset = viewModel::resetUpdate,
            )
        }

        item { SettingsSectionTitle(stringResource(R.string.settings_about)) }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.settings_version, appVersion), style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = stringResource(R.string.settings_about_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }

    if (logoutDialog) {
        AlertDialog(
            onDismissRequest = { logoutDialog = false },
            title = { Text(stringResource(R.string.settings_logout)) },
            text = { Text(stringResource(R.string.settings_logout_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    logoutDialog = false
                    viewModel.logout()
                }) { Text(stringResource(R.string.settings_logout)) }
            },
            dismissButton = {
                TextButton(onClick = { logoutDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (removeDialog) {
        AlertDialog(
            onDismissRequest = { removeDialog = false },
            title = { Text(stringResource(R.string.settings_remove_downloads)) },
            text = { Text(stringResource(R.string.settings_remove_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeDialog = false
                        viewModel.removeAllDownloads()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { removeDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (feedDialog) {
        AlertDialog(
            onDismissRequest = { feedDialog = false },
            title = { Text(stringResource(R.string.settings_update_feed_dialog)) },
            text = {
                OutlinedTextField(
                    value = feedInput,
                    onValueChange = { feedInput = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.settings_update_feed_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setUpdateFeedUrl(feedInput)
                    feedDialog = false
                }) { Text(stringResource(R.string.settings_update_save)) }
            },
            dismissButton = {
                TextButton(onClick = { feedDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (installPermissionDialog) {
        AlertDialog(
            onDismissRequest = { installPermissionDialog = false },
            title = { Text(stringResource(R.string.settings_update_permission_title)) },
            text = { Text(stringResource(R.string.settings_update_permission_message)) },
            confirmButton = {
                TextButton(onClick = {
                    installPermissionDialog = false
                    openInstallPermissionSettings(context)
                }) { Text(stringResource(R.string.settings_update_permission_open)) }
            },
            dismissButton = {
                TextButton(onClick = { installPermissionDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun UpdateSection(
    state: UpdateState,
    feedUrl: String,
    onConfigureFeed: () -> Unit,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onInstall: (File) -> Unit,
    onReset: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onConfigureFeed)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_update_feed), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = feedUrl.ifBlank { stringResource(R.string.settings_update_feed_not_set) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
        }
        when (state) {
            UpdateState.Idle -> OutlinedButton(onClick = onCheck) {
                Text(stringResource(R.string.settings_check_updates))
            }
            UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.settings_update_checking), style = MaterialTheme.typography.bodyMedium)
            }
            UpdateState.UpToDate -> Text(
                text = stringResource(R.string.settings_update_up_to_date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            is UpdateState.Available -> Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.settings_update_available, state.info.versionName),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    state.info.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (state.info.sha256.isNullOrBlank()) {
                        Text(
                            text = stringResource(R.string.settings_update_no_sha),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onDownload) { Text(stringResource(R.string.settings_update_download)) }
                        TextButton(onClick = onReset) { Text(stringResource(R.string.action_cancel)) }
                    }
                }
            }
            is UpdateState.Downloading -> Column {
                Text(
                    text = stringResource(R.string.settings_update_downloading, (state.progress * 100).toInt()),
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                )
                TextButton(onClick = onCancel) { Text(stringResource(R.string.settings_update_cancel)) }
            }
            is UpdateState.ReadyToInstall -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.settings_update_ready),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (state.file.exists()) onInstall(state.file) else onReset()
                    },
                ) {
                    Text(stringResource(R.string.settings_update_install))
                }
            }
            is UpdateState.Failed -> Column {
                Text(
                    text = stringResource(R.string.settings_update_failed_generic),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onCheck) { Text(stringResource(R.string.action_retry)) }
            }
        }
    }
}



@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun ChipRow(
    title: String,
    options: List<Pair<Any, String>>,
    selected: Any,
    onSelect: (Any) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()),
        ) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(label) },
                )
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    current: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = current,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ActionRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
    }
}

@Composable
private fun qualityLabel(quality: StreamQuality): String = stringResource(
    when (quality) {
        StreamQuality.ORIGINAL -> R.string.settings_quality_original
        StreamQuality.HIGH -> R.string.settings_quality_high
        StreamQuality.MEDIUM -> R.string.settings_quality_medium
        StreamQuality.LOW -> R.string.settings_quality_low
    },
)

@Composable
private fun downloadQualityLabel(quality: DownloadQuality): String = stringResource(
    when (quality) {
        DownloadQuality.ORIGINAL -> R.string.settings_quality_original
        DownloadQuality.OPUS_128 -> R.string.settings_quality_opus
        DownloadQuality.AAC_128 -> R.string.settings_quality_aac
    },
)
