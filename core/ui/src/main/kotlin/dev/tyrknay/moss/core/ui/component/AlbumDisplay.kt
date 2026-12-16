package dev.tyrknay.moss.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.ui.R

/**
 * Navidrome assigns tracks without album metadata to a literal "[Unknown Album]".
 * It is a server-side bucket, not a real album, so the UI calls it singles/features.
 */
val Album.isPlaceholderAlbum: Boolean
    get() = name.isBlank() ||
        name.equals("[Unknown Album]", ignoreCase = true) ||
        name.equals("Unknown Album", ignoreCase = true)

@Composable
fun Album.displayTitle(): String =
    if (isPlaceholderAlbum) stringResource(R.string.album_unknown_title) else name
