package dev.tyrknay.moss.core.data.update

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tyrknay.moss.core.data.prefs.SettingsRepository
import dev.tyrknay.moss.core.network.PrivateAddressGuard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Update manifest served at the configured feed URL:
 * {"versionCode":2,"versionName":"1.1.0","apkUrl":"https://…/Moss.apk","sha256":"…","notes":"…"}
 */
@Serializable
data class UpdateManifest(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String? = null,
    val notes: String? = null,
)

data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String?,
    val notes: String?,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val progress: Float, val bytes: Long, val total: Long?) : UpdateState
    data class ReadyToInstall(val file: File, val info: UpdateInfo) : UpdateState
    data class Failed(val message: String) : UpdateState
}

@Singleton
class UpdateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
    private val settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun currentVersionCode(): Long = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.longVersionCode
    }.getOrDefault(0L)

    fun currentVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()

    suspend fun check(): UpdateState = withContext(Dispatchers.IO) {
        val feedUrl = settingsRepository.settings.first().updateFeedUrl
        if (feedUrl.isBlank()) {
            return@withContext fail("Update feed is not configured")
        }
        val url = feedUrl.toHttpUrlOrNull() ?: return@withContext fail("Invalid update feed URL")
        PrivateAddressGuard.validate(url)?.let { return@withContext fail(it) }

        _state.value = UpdateState.Checking
        try {
            client.newCall(
                Request.Builder().url(url).header("Accept", "application/json").build(),
            ).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                val manifest = parseUpdateManifest(body)
                val state = if (isNewer(manifest.versionCode, currentVersionCode())) {
                    UpdateState.Available(manifest.toInfo())
                } else {
                    UpdateState.UpToDate
                }
                _state.value = state
                settingsRepository.markUpdateChecked()
                state
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.i(e, "Update check failed")
            fail(e.message ?: "Update check failed")
        }
    }

    fun download(info: UpdateInfo) {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val part = File(dir, "moss-${info.versionCode}.apk.part")
            val target = File(dir, "moss-${info.versionCode}.apk")
            if (target.exists()) {
                val valid = info.sha256.isNullOrBlank() || sha256(target).equals(info.sha256, ignoreCase = true)
                if (valid) {
                    _state.value = UpdateState.ReadyToInstall(target, info)
                    return@launch
                }
                target.delete()
            }
            try {
                val url = info.apkUrl.toHttpUrlOrNull() ?: error("Invalid APK URL")
                PrivateAddressGuard.validate(url)?.let { error(it) }
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    val body = response.body ?: error("Empty response")
                    val total = body.contentLength().takeIf { it > 0 }
                    var written = 0L
                    var lastReport = 0L
                    part.outputStream().use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                written += read
                                if (written - lastReport > 256 * 1024) {
                                    lastReport = written
                                    _state.value = UpdateState.Downloading(
                                        progress = if (total != null) written.toFloat() / total else 0f,
                                        bytes = written,
                                        total = total,
                                    )
                                }
                            }
                        }
                    }
                    if (total != null && written != total) error("Incomplete download")
                    if (!info.sha256.isNullOrBlank()) {
                        val actual = sha256(part)
                        if (!actual.equals(info.sha256, ignoreCase = true)) {
                            part.delete()
                            error("Checksum mismatch")
                        }
                    }
                    if (!part.renameTo(target)) {
                        target.delete()
                        if (!part.renameTo(target)) error("Cannot finalize update")
                    }
                    _state.value = UpdateState.ReadyToInstall(target, info)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.i(e, "Update download failed")
                _state.value = UpdateState.Failed(e.message ?: "Download failed")
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = UpdateState.Idle
    }

    fun reset() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = UpdateState.Idle
    }

    private fun fail(message: String): UpdateState = UpdateState.Failed(message).also { _state.value = it }

    companion object {
        internal fun isNewer(remote: Long, current: Long): Boolean = remote > current
    }
}

internal fun parseUpdateManifest(text: String): UpdateManifest =
    Json { ignoreUnknownKeys = true }.decodeFromString(UpdateManifest.serializer(), text)

private fun UpdateManifest.toInfo() = UpdateInfo(
    versionCode = versionCode,
    versionName = versionName,
    apkUrl = apkUrl,
    sha256 = sha256,
    notes = notes,
)

internal fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
