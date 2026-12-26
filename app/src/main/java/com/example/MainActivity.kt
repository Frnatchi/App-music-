package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AudioTrack
import com.example.model.PlaylistSummary
import com.example.playback.PlaybackCommands
import com.example.ui.MusicViewModel
import com.example.ui.components.AddToPlaylistBottomSheet
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.EqualizerBottomSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.SleepTimerBottomSheet
import com.example.ui.components.SortDialog
import com.example.ui.components.TrackInfoDialog
import com.example.ui.components.TrackOptionsBottomSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.SawtMusicTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()

            LaunchedEffect(libraryState.isDarkTheme) {
                if (libraryState.isDarkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
                        navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            Color.Transparent.toArgb(),
                            Color.Transparent.toArgb(),
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            Color.Transparent.toArgb(),
                            Color.Transparent.toArgb(),
                        ),
                    )
                }
            }

            SawtMusicTheme(darkTheme = libraryState.isDarkTheme) {
                MusicPlayerRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(PlaybackCommands.EXTRA_OPEN_NOW_PLAYING, false)) {
            viewModel.setNowPlayingVisible(true)
        }
        if (intent.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.importPickedAudioUris(listOf(uri), autoPlayFirst = true)
            }
        }
    }
}

@Composable
private fun MusicPlayerRoot(viewModel: MusicViewModel) {
    val context = LocalContext.current
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val currentPlaylistDetail by viewModel.currentPlaylistDetail.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    // Audio read permission (API 33+ uses READ_MEDIA_AUDIO, older uses READ_EXTERNAL_STORAGE)
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionStatusChanged(granted)
    }

    // Notification permission on Android 13+ so system playback notification & lock screen controls appear
    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
    }

    // Zero-permission SAF multi-audio picker
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            viewModel.importPickedAudioUris(uris, autoPlayFirst = true)
        }
    }

    // Check initial audio permission on launch
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionStatusChanged(granted)
    }

    // Show snackbars for errors and info messages
    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.playbackController.clearError()
        }
    }
    LaunchedEffect(libraryState.infoMessage) {
        libraryState.infoMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearInfoMessage()
        }
    }

    // Sheet & dialog states
    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingTrackForNewPlaylist by remember { mutableStateOf<Long?>(null) }
    var renamingPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var optionsTarget by remember { mutableStateOf<Pair<AudioTrack, Long?>?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var infoTrack by remember { mutableStateOf<AudioTrack?>(null) }

    val showNotificationBanner = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !hasNotificationPermission

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (isExpanded) {
            // Canonical side-by-side adaptive layout for tablets / foldables
            Row(modifier = Modifier.fillMaxSize()) {
                LibraryScreen(
                    libraryState = libraryState,
                    playbackState = playbackState,
                    currentPlaylistDetail = currentPlaylistDetail,
                    showNotificationBanner = showNotificationBanner,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onRequestAudioPermission = { audioPermissionLauncher.launch(audioPermission) },
                    onPickAudioFiles = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    onRefreshLibrary = { viewModel.refreshLibrary() },
                    onSelectTab = viewModel::selectTab,
                    onOpenDetail = viewModel::openDetail,
                    onCloseDetail = viewModel::closeDetail,
                    onToggleSearch = viewModel::setSearchActive,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onOpenSortDialog = { showSortDialog = true },
                    onToggleTheme = viewModel::toggleDarkTheme,
                    onOpenEqualizer = { showEqualizer = true },
                    onCreatePlaylistClick = {
                        pendingTrackForNewPlaylist = null
                        showCreatePlaylistDialog = true
                    },
                    onRenamePlaylistClick = { renamingPlaylist = it },
                    onDeletePlaylistClick = { viewModel.deletePlaylist(it.id) },
                    onPlayTracks = { tracks, idx, shuffle ->
                        viewModel.playTracks(tracks, idx, shuffle)
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onTrackMoreClick = { track, plId -> optionsTarget = track to plId },
                    modifier = Modifier.weight(1.1f),
                )

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                NowPlayingScreen(
                    playbackState = playbackState,
                    isFavorite = playbackState.currentTrack?.id in libraryState.favoriteIds,
                    showDismissButton = false,
                    onDismiss = {},
                    onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                    onNext = viewModel.playbackController::next,
                    onPrevious = viewModel.playbackController::previous,
                    onSeekTo = viewModel.playbackController::seekTo,
                    onToggleShuffle = viewModel.playbackController::toggleShuffle,
                    onCycleRepeat = viewModel.playbackController::cycleRepeatMode,
                    onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                    onAddToPlaylist = { addToPlaylistTrack = it },
                    onOpenEqualizer = { showEqualizer = true },
                    onOpenSleepTimer = { showSleepTimer = true },
                    onShowTrackInfo = { infoTrack = it },
                    onSkipToQueueIndex = viewModel.playbackController::skipToQueueIndex,
                    onRemoveFromQueue = viewModel.playbackController::removeFromQueue,
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight(),
                )
            }
        } else {
            // Compact handheld layout with floating MiniPlayer and slide-up Full NowPlaying screen
            Box(modifier = Modifier.fillMaxSize()) {
                LibraryScreen(
                    libraryState = libraryState,
                    playbackState = playbackState,
                    currentPlaylistDetail = currentPlaylistDetail,
                    showNotificationBanner = showNotificationBanner,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onRequestAudioPermission = { audioPermissionLauncher.launch(audioPermission) },
                    onPickAudioFiles = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                    onRefreshLibrary = { viewModel.refreshLibrary() },
                    onSelectTab = viewModel::selectTab,
                    onOpenDetail = viewModel::openDetail,
                    onCloseDetail = viewModel::closeDetail,
                    onToggleSearch = viewModel::setSearchActive,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onOpenSortDialog = { showSortDialog = true },
                    onToggleTheme = viewModel::toggleDarkTheme,
                    onOpenEqualizer = { showEqualizer = true },
                    onCreatePlaylistClick = {
                        pendingTrackForNewPlaylist = null
                        showCreatePlaylistDialog = true
                    },
                    onRenamePlaylistClick = { renamingPlaylist = it },
                    onDeletePlaylistClick = { viewModel.deletePlaylist(it.id) },
                    onPlayTracks = { tracks, idx, shuffle ->
                        viewModel.playTracks(tracks, idx, shuffle)
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onTrackMoreClick = { track, plId -> optionsTarget = track to plId },
                )

                // Floating Mini Player docked above navigation bar
                AnimatedVisibility(
                    visible = playbackState.currentTrack != null && !libraryState.isNowPlayingVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    MiniPlayerBar(
                        playbackState = playbackState,
                        onOpenPlayer = { viewModel.setNowPlayingVisible(true) },
                        onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                        onNext = viewModel.playbackController::next,
                    )
                }

                // Full-screen Now Playing overlay
                AnimatedVisibility(
                    visible = libraryState.isNowPlayingVisible && playbackState.currentTrack != null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    NowPlayingScreen(
                        playbackState = playbackState,
                        isFavorite = playbackState.currentTrack?.id in libraryState.favoriteIds,
                        showDismissButton = true,
                        onDismiss = { viewModel.setNowPlayingVisible(false) },
                        onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                        onNext = viewModel.playbackController::next,
                        onPrevious = viewModel.playbackController::previous,
                        onSeekTo = viewModel.playbackController::seekTo,
                        onToggleShuffle = viewModel.playbackController::toggleShuffle,
                        onCycleRepeat = viewModel.playbackController::cycleRepeatMode,
                        onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                        onAddToPlaylist = { addToPlaylistTrack = it },
                        onOpenEqualizer = { showEqualizer = true },
                        onOpenSleepTimer = { showSleepTimer = true },
                        onShowTrackInfo = { infoTrack = it },
                        onSkipToQueueIndex = viewModel.playbackController::skipToQueueIndex,
                        onRemoveFromQueue = viewModel.playbackController::removeFromQueue,
                    )
                }
            }
        }

        // Snackbar host positioned above mini player / bottom safe area
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if (playbackState.currentTrack != null && !libraryState.isNowPlayingVisible) 88.dp else 16.dp),
        )
    }

    // Modal Sheets & Dialogs
    if (showEqualizer) {
        EqualizerBottomSheet(
            playbackState = playbackState,
            onSelectPreset = viewModel::selectEqPreset,
            onBandChange = viewModel::updateEqBand,
            onBassBoostChange = viewModel::updateBassBoost,
            onDismiss = { showEqualizer = false },
        )
    }

    if (showSleepTimer) {
        SleepTimerBottomSheet(
            playbackState = playbackState,
            onSelectMinutes = viewModel::setSleepTimer,
            onDismiss = { showSleepTimer = false },
        )
    }

    if (showSortDialog) {
        SortDialog(
            current = libraryState.sortOption,
            onSelect = viewModel::setSortOption,
            onDismiss = { showSortDialog = false },
        )
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onConfirm = { name ->
                viewModel.createPlaylist(name, pendingTrackForNewPlaylist)
                pendingTrackForNewPlaylist = null
            },
            onDismiss = {
                showCreatePlaylistDialog = false
                pendingTrackForNewPlaylist = null
            },
        )
    }

    renamingPlaylist?.let { pl ->
        CreatePlaylistDialog(
            initialName = pl.name,
            title = "إعادة تسمية القائمة",
            confirmLabel = "حفظ",
            onConfirm = { newName -> viewModel.renamePlaylist(pl.id, newName) },
            onDismiss = { renamingPlaylist = null },
        )
    }

    optionsTarget?.let { (track, plId) ->
        TrackOptionsBottomSheet(
            track = track,
            isFromPlaylist = plId != null,
            onPlayNow = {
                viewModel.playTracks(listOf(track), 0, false)
                viewModel.setNowPlayingVisible(true)
            },
            onAddToQueue = { viewModel.addTrackToQueue(track) },
            onAddToPlaylist = { addToPlaylistTrack = track },
            onRemoveFromPlaylist = {
                if (plId != null) viewModel.removeTrackFromPlaylist(plId, track.id)
            },
            onShowInfo = { infoTrack = track },
            onDismiss = { optionsTarget = null },
        )
    }

    addToPlaylistTrack?.let { track ->
        AddToPlaylistBottomSheet(
            playlists = libraryState.playlists,
            onSelectPlaylist = { plId -> viewModel.addTrackToPlaylist(plId, track.id) },
            onCreateNew = {
                pendingTrackForNewPlaylist = track.id
                showCreatePlaylistDialog = true
            },
            onDismiss = { addToPlaylistTrack = null },
        )
    }

    infoTrack?.let { track ->
        TrackInfoDialog(track = track, onDismiss = { infoTrack = null })
    }
}
