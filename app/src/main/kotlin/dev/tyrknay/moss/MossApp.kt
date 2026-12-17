package dev.tyrknay.moss

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.tyrknay.moss.core.data.repository.AuthState
import dev.tyrknay.moss.core.data.update.UpdateState
import dev.tyrknay.moss.core.model.AppSettings
import dev.tyrknay.moss.core.ui.util.canInstallPackages
import dev.tyrknay.moss.core.ui.util.installApk
import dev.tyrknay.moss.core.ui.util.openInstallPermissionSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.tyrknay.moss.core.ui.component.MossMark
import dev.tyrknay.moss.feature.auth.AuthScreen
import dev.tyrknay.moss.feature.library.AlbumDetailScreen
import dev.tyrknay.moss.feature.library.DownloadsScreen
import dev.tyrknay.moss.feature.library.ArtistDetailScreen
import dev.tyrknay.moss.feature.library.ExploreScreen
import dev.tyrknay.moss.feature.library.HomeScreen
import dev.tyrknay.moss.feature.library.LibraryScreen
import dev.tyrknay.moss.feature.library.PlaylistDetailScreen
import dev.tyrknay.moss.feature.library.SearchScreen
import dev.tyrknay.moss.feature.player.LyricsScreen
import dev.tyrknay.moss.feature.player.MiniPlayer
import dev.tyrknay.moss.feature.player.PlayerScreen
import dev.tyrknay.moss.feature.settings.SettingsScreen

private object Routes {
    const val MAIN = "main"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
    const val LYRICS = "lyrics/{songId}"
    const val ALBUM = "album/{albumId}"
    const val ARTIST = "artist/{artistId}"
    const val PLAYLIST = "playlist/{playlistId}"
    const val DOWNLOADS = "downloads"

    fun lyrics(songId: String) = "lyrics/${Uri.encode(songId)}"
    fun album(albumId: String) = "album/${Uri.encode(albumId)}"
    fun artist(artistId: String) = "artist/${Uri.encode(artistId)}"
    fun playlist(playlistId: String) = "playlist/${Uri.encode(playlistId)}"
}

@Composable
fun MossApp(
    authState: AuthState,
    settings: AppSettings,
    isOnline: Boolean = true,
    updateVersion: String? = null,
    readyToInstall: UpdateState.ReadyToInstall? = null,
    onPostponeUpdate: () -> Unit = {},
) {
    when (authState) {
        AuthState.Restoring -> LoadingScreen()
        AuthState.LoggedOut -> AuthScreen()
        is AuthState.LoggedIn -> {
            MainShell(settings, isOnline, updateVersion)
            InstallUpdateDialog(readyToInstall, onPostponeUpdate)
        }
    }
}

@Composable
private fun InstallUpdateDialog(state: UpdateState.ReadyToInstall?, onPostpone: () -> Unit) {
    if (state == null) return
    val context = LocalContext.current
    var permissionDialog by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onPostpone,
        title = { Text(stringResource(R.string.update_ready_title)) },
        text = { Text(stringResource(R.string.update_ready_message, state.info.versionName)) },
        confirmButton = {
            TextButton(onClick = {
                if (canInstallPackages(context)) installApk(context, state.file) else permissionDialog = true
            }) { Text(stringResource(R.string.update_install)) }
        },
        dismissButton = {
            TextButton(onClick = onPostpone) { Text(stringResource(R.string.update_later)) }
        },
    )
    if (permissionDialog) {
        AlertDialog(
            onDismissRequest = { permissionDialog = false },
            title = { Text(stringResource(R.string.update_permission_title)) },
            text = { Text(stringResource(R.string.update_permission_message)) },
            confirmButton = {
                TextButton(onClick = {
                    permissionDialog = false
                    openInstallPermissionSettings(context)
                }) { Text(stringResource(R.string.update_permission_open)) }
            },
            dismissButton = {
                TextButton(onClick = { permissionDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MossMark()
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
            CircularProgressIndicator()
        }
    }
}

private data class TopLevelDestination(val label: Int, val icon: ImageVector)

@Composable
private fun MainShell(settings: AppSettings, isOnline: Boolean, updateVersion: String?) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val destinations = listOf(
        TopLevelDestination(R.string.nav_home, Icons.Rounded.Home),
        TopLevelDestination(R.string.nav_explore, Icons.Rounded.Explore),
        TopLevelDestination(R.string.nav_library, Icons.Rounded.LibraryMusic),
    )
    val mainPager = rememberPagerState(pageCount = { destinations.size })
    val scope = rememberCoroutineScope()
    val topLevel = currentRoute == Routes.MAIN
    val showBottomBar = currentRoute !in setOf(
        Routes.PLAYER,
        Routes.LYRICS,
        Routes.SEARCH,
        Routes.SETTINGS,
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    if (updateVersion != null) {
                        UpdateBanner(
                            version = updateVersion,
                            onClick = { navController.navigate(Routes.SETTINGS) },
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = !isOnline) {
                        OfflineBanner()
                    }
                    MiniPlayer(
                        onOpen = { navController.navigate(Routes.PLAYER) },
                        modifier = if (topLevel) Modifier else Modifier.navigationBarsPadding(),
                    )
                    if (topLevel) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            destinations.forEachIndexed { index, destination ->
                                NavigationBarItem(
                                    selected = mainPager.currentPage == index,
                                    onClick = {
                                        scope.launch { mainPager.animateScrollToPage(index) }
                                    },
                                    icon = { Icon(destination.icon, contentDescription = null) },
                                    label = { Text(stringResource(destination.label)) },
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.MAIN,
                modifier = Modifier.weight(1f),
            ) {
            composable(Routes.MAIN) {
                Box(Modifier.statusBarsPadding()) {
                    HorizontalPager(
                        state = mainPager,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        when (page) {
                            0 -> HomeScreen(
                                onAlbumClick = { navController.navigate(Routes.album(it)) },
                                onArtistClick = { navController.navigate(Routes.artist(it)) },
                                onPlaylistClick = { navController.navigate(Routes.playlist(it)) },
                                onSearch = { navController.navigate(Routes.SEARCH) },
                                onSettings = { navController.navigate(Routes.SETTINGS) },
                            )
                            1 -> ExploreScreen(
                                onAlbumClick = { navController.navigate(Routes.album(it)) },
                                onSearch = { navController.navigate(Routes.SEARCH) },
                                onArtistClick = { navController.navigate(Routes.artist(it)) },
                            )
                            else -> LibraryScreen(
                                onPlaylistClick = { navController.navigate(Routes.playlist(it)) },
                                onArtistClick = { navController.navigate(Routes.artist(it)) },
                                onAlbumClick = { navController.navigate(Routes.album(it)) },
                                onSettings = { navController.navigate(Routes.SETTINGS) },
                                onManageDownloads = { navController.navigate(Routes.DOWNLOADS) },
                            )
                        }
                    }
                }
            }
            composable(Routes.SEARCH) {
                Box(Modifier.statusBarsPadding().navigationBarsPadding()) {
                    SearchScreen(
                        onBack = { navController.popBackStack() },
                        onAlbumClick = { navController.navigate(Routes.album(it)) },
                        onArtistClick = { navController.navigate(Routes.artist(it)) },
                    )
                }
            }
            composable(Routes.DOWNLOADS) {
                Box(Modifier.statusBarsPadding()) {
                    DownloadsScreen(onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.SETTINGS) {
                Box(Modifier.statusBarsPadding().navigationBarsPadding()) {
                    SettingsScreen(
                        appVersion = BuildConfig.VERSION_NAME,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable(Routes.ALBUM) {
                Box(Modifier.statusBarsPadding()) {
                    AlbumDetailScreen(
                        onBack = { navController.popBackStack() },
                        onArtistClick = { navController.navigate(Routes.artist(it)) },
                    )
                }
            }
            composable(Routes.ARTIST) {
                Box(Modifier.statusBarsPadding()) {
                    ArtistDetailScreen(
                        onBack = { navController.popBackStack() },
                        onAlbumClick = { navController.navigate(Routes.album(it)) },
                    )
                }
            }
            composable(Routes.PLAYLIST) {
                Box(Modifier.statusBarsPadding()) {
                    PlaylistDetailScreen(
                        onBack = { navController.popBackStack() },
                        onArtistClick = { navController.navigate(Routes.artist(it)) },
                        onAlbumClick = { navController.navigate(Routes.album(it)) },
                    )
                }
            }
            composable(
                route = Routes.PLAYER,
                enterTransition = {
                    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up, tween(320))
                },
                exitTransition = {
                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Down, tween(280))
                },
            ) {
                PlayerScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLyrics = { songId -> navController.navigate(Routes.lyrics(songId)) },
                    onArtistClick = { navController.navigate(Routes.artist(it)) },
                    onAlbumClick = { navController.navigate(Routes.album(it)) },
                )
            }
            composable(
                route = Routes.LYRICS,
                enterTransition = { fadeIn(tween(200)) },
                exitTransition = { fadeOut(tween(200)) },
            ) {
                LyricsScreen(onBack = { navController.popBackStack() })
            }
            }
        }
    }
}

@Composable
private fun UpdateBanner(version: String, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.update_banner, version),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun OfflineBanner() {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.offline_banner),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
