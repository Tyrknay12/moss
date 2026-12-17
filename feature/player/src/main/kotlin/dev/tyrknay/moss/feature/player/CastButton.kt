package dev.tyrknay.moss.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory

@Composable
fun CastButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            // MediaRouteButton computes contrast from the theme background; the
            // Compose window theme can be translucent, so give it a solid one.
            val themed = android.view.ContextThemeWrapper(ctx, dev.tyrknay.moss.feature.player.R.style.Theme_Moss_Cast)
            MediaRouteButton(themed).apply {
                CastButtonFactory.setUpMediaRouteButton(themed, this)
            }
        },
    )
}
