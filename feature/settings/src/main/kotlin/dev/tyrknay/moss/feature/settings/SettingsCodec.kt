package dev.tyrknay.moss.feature.settings

import dev.tyrknay.moss.core.model.AppLanguage
import dev.tyrknay.moss.core.model.AppSettings
import dev.tyrknay.moss.core.model.AppTheme
import dev.tyrknay.moss.core.model.DownloadQuality
import dev.tyrknay.moss.core.model.StreamQuality

/**
 * Human readable key=value backup of user settings. Deliberately contains no
 * server address, username or secret: credentials stay in the encrypted store.
 */
object SettingsCodec {

    fun encode(settings: AppSettings): String = buildString {
        appendLine("moss-settings=1")
        appendLine("theme=${settings.theme.name}")
        appendLine("dynamicColor=${settings.dynamicColor}")
        appendLine("language=${settings.language.name}")
        appendLine("streamQuality=${settings.streamQuality.name}")
        appendLine("downloadQuality=${settings.downloadQuality.name}")
        appendLine("cacheLimitBytes=${settings.cacheLimitBytes}")
        appendLine("wifiOnlyDownloads=${settings.wifiOnlyDownloads}")
        appendLine("scrobbleEnabled=${settings.scrobbleEnabled}")
        appendLine("replayGainEnabled=${settings.replayGainEnabled}")
        appendLine("lyricsOffsetMs=${settings.lyricsOffsetMs}")
        appendLine("updateFeedUrl=${settings.updateFeedUrl}")
        appendLine("precacheEnabled=${settings.precacheEnabled}")
        appendLine("crossfadeSeconds=${settings.crossfadeSeconds}")
    }

    fun decode(text: String): AppSettings? {
        val map = text.lineSequence()
            .mapNotNull { line ->
                val index = line.indexOf('=')
                if (index <= 0) null else line.substring(0, index).trim() to line.substring(index + 1).trim()
            }
            .toMap()
        if (map["moss-settings"] == null) return null
        val defaults = AppSettings()
        return AppSettings(
            theme = map["theme"].toEnum(defaults.theme),
            dynamicColor = map["dynamicColor"]?.toBooleanStrictOrNull() ?: defaults.dynamicColor,
            language = map["language"].toEnum(defaults.language),
            streamQuality = map["streamQuality"].toEnum(defaults.streamQuality),
            downloadQuality = map["downloadQuality"].toEnum(defaults.downloadQuality),
            cacheLimitBytes = map["cacheLimitBytes"]?.toLongOrNull() ?: defaults.cacheLimitBytes,
            wifiOnlyDownloads = map["wifiOnlyDownloads"]?.toBooleanStrictOrNull() ?: defaults.wifiOnlyDownloads,
            scrobbleEnabled = map["scrobbleEnabled"]?.toBooleanStrictOrNull() ?: defaults.scrobbleEnabled,
            replayGainEnabled = map["replayGainEnabled"]?.toBooleanStrictOrNull() ?: defaults.replayGainEnabled,
            lyricsOffsetMs = map["lyricsOffsetMs"]?.toLongOrNull() ?: defaults.lyricsOffsetMs,
            updateFeedUrl = map["updateFeedUrl"].orEmpty(),
            precacheEnabled = map["precacheEnabled"]?.toBooleanStrictOrNull() ?: defaults.precacheEnabled,
            crossfadeSeconds = map["crossfadeSeconds"]?.toIntOrNull() ?: defaults.crossfadeSeconds,
        )
    }
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
