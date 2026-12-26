package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AlbumInfo
import com.example.model.ArtistInfo
import com.example.model.AudioTrack
import com.example.model.DetailDestination
import com.example.model.FolderInfo
import com.example.model.LibraryTab
import com.example.model.PlaybackUiState
import com.example.model.PlaylistSummary
import com.example.ui.LibraryUiState
import com.example.ui.components.AlbumArtImage
import com.example.ui.components.TrackListItem

@Composable
fun LibraryScreen(
    libraryState: LibraryUiState,
    playbackState: PlaybackUiState,
    currentPlaylistDetail: PlaylistSummary?,
    showNotificationBanner: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenDetail: (DetailDestination) -> Unit,
    onCloseDetail: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSortDialog: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylistClick: (PlaylistSummary) -> Unit,
    onDeletePlaylistClick: (PlaylistSummary) -> Unit,
    onPlayTracks: (List<AudioTrack>, Int, Boolean) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onTrackMoreClick: (AudioTrack, Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = libraryState.detailDestination
    if (detail != null) {
        BackHandler { onCloseDetail() }
        DetailContentScreen(
            detail = detail,
            libraryState = libraryState,
            playbackState = playbackState,
            currentPlaylistDetail = currentPlaylistDetail,
            onBack = onCloseDetail,
            onPlayTracks = onPlayTracks,
            onToggleFavorite = onToggleFavorite,
            onTrackMoreClick = onTrackMoreClick,
            onRenamePlaylist = onRenamePlaylistClick,
            onDeletePlaylist = onDeletePlaylistClick,
            modifier = modifier,
        )
        return
    }

    val bottomClearance = if (playbackState.currentTrack != null) 96.dp else 20.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Header bar (Samsung Music One UI style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (libraryState.combinedTracks.isNotEmpty()) {
                    Text(
                        text = "${libraryState.combinedTracks.size} مقطع صوتي جاهز للتشغيل",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(
                onClick = { onToggleSearch(!libraryState.isSearchActive) },
                modifier = Modifier.testTag("header_search_button"),
            ) {
                Icon(
                    imageVector = if (libraryState.isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = onOpenEqualizer,
                modifier = Modifier.testTag("header_equalizer_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Equalizer,
                    contentDescription = stringResource(R.string.action_equalizer),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("header_theme_button"),
            ) {
                Icon(
                    imageVector = if (libraryState.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "تبديل المظهر",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = onPickAudioFiles,
                modifier = Modifier.testTag("header_import_audio"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = stringResource(R.string.action_pick_audio),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Expandable live search bar
        AnimatedVisibility(visible = libraryState.isSearchActive) {
            OutlinedTextField(
                value = libraryState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (libraryState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("search_input"),
            )
        }

        // Optional notification permission banner for Android 13+ lock-screen / shade controls
        AnimatedVisibility(visible = showNotificationBanner) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.notification_permission_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.testTag("enable_notifications_button"),
                    ) {
                        Text(stringResource(R.string.enable_notifications))
                    }
                }
            }
        }

        // Scrollable Samsung Music category tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTab.entries.forEach { tab ->
                val selected = libraryState.activeTab == tab
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Tab content
        Box(modifier = Modifier.weight(1f)) {
            if (libraryState.isScanning) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (!libraryState.hasAudioPermission && libraryState.pickedTracks.isEmpty()) {
                PermissionOrEmptyCard(
                    imageRes = R.drawable.img_empty_library,
                    title = stringResource(R.string.permission_title),
                    subtitle = stringResource(R.string.permission_subtitle),
                    primaryLabel = stringResource(R.string.action_grant_permission),
                    onPrimaryClick = onRequestAudioPermission,
                    secondaryLabel = stringResource(R.string.action_pick_audio),
                    onSecondaryClick = onPickAudioFiles,
                )
            } else if (libraryState.combinedTracks.isEmpty() && libraryState.activeTab != LibraryTab.PLAYLISTS) {
                PermissionOrEmptyCard(
                    imageRes = R.drawable.img_empty_library,
                    title = stringResource(R.string.empty_library_title),
                    subtitle = stringResource(R.string.empty_library_subtitle),
                    primaryLabel = stringResource(R.string.action_pick_audio),
                    onPrimaryClick = onPickAudioFiles,
                    secondaryLabel = stringResource(R.string.action_refresh),
                    onSecondaryClick = onRefreshLibrary,
                )
            } else {
                when (libraryState.activeTab) {
                    LibraryTab.FAVORITES -> TracksListView(
                        tracks = libraryState.favoriteTracks,
                        playbackState = playbackState,
                        favoriteIds = libraryState.favoriteIds,
                        emptyText = "لم تقم بإضافة أي أغنية إلى المفضلة بعد.",
                        bottomClearance = bottomClearance,
                        onOpenSortDialog = onOpenSortDialog,
                        onRefresh = onRefreshLibrary,
                        onPlayTracks = onPlayTracks,
                        onToggleFavorite = onToggleFavorite,
                        onMoreClick = { onTrackMoreClick(it, null) },
                    )

                    LibraryTab.TRACKS -> TracksListView(
                        tracks = libraryState.filteredTracks,
                        playbackState = playbackState,
                        favoriteIds = libraryState.favoriteIds,
                        emptyText = "لا توجد أغاني مطابقة لبحثك.",
                        bottomClearance = bottomClearance,
                        onOpenSortDialog = onOpenSortDialog,
                        onRefresh = onRefreshLibrary,
                        onPlayTracks = onPlayTracks,
                        onToggleFavorite = onToggleFavorite,
                        onMoreClick = { onTrackMoreClick(it, null) },
                    )

                    LibraryTab.PLAYLISTS -> PlaylistsTabView(
                        playlists = libraryState.playlists,
                        recentCount = libraryState.recentTracks.size,
                        favoriteCount = libraryState.favoriteTracks.size,
                        bottomClearance = bottomClearance,
                        onCreatePlaylist = onCreatePlaylistClick,
                        onOpenPlaylist = { onOpenDetail(DetailDestination.Playlist(it.id)) },
                        onPlayFavorites = {
                            if (libraryState.favoriteTracks.isNotEmpty()) {
                                onPlayTracks(libraryState.favoriteTracks, 0, false)
                            }
                        },
                        onPlayRecent = {
                            if (libraryState.recentTracks.isNotEmpty()) {
                                onPlayTracks(libraryState.recentTracks, 0, false)
                            }
                        },
                        onRename = onRenamePlaylistClick,
                        onDelete = onDeletePlaylistClick,
                    )

                    LibraryTab.ALBUMS -> AlbumsGridView(
                        albums = libraryState.albums,
                        bottomClearance = bottomClearance,
                        onAlbumClick = { onOpenDetail(DetailDestination.Album(it)) },
                    )

                    LibraryTab.ARTISTS -> ArtistsListView(
                        artists = libraryState.artists,
                        bottomClearance = bottomClearance,
                        onArtistClick = { onOpenDetail(DetailDestination.Artist(it)) },
                    )

                    LibraryTab.FOLDERS -> FoldersListView(
                        folders = libraryState.folders,
                        bottomClearance = bottomClearance,
                        onFolderClick = { onOpenDetail(DetailDestination.Folder(it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TracksListView(
    tracks: List<AudioTrack>,
    playbackState: PlaybackUiState,
    favoriteIds: Set<Long>,
    emptyText: String,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onOpenSortDialog: () -> Unit,
    onRefresh: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int, Boolean) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onMoreClick: (AudioTrack) -> Unit,
) {
    if (tracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomClearance),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { onPlayTracks(tracks, 0, false) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("play_all_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_play_all))
                }
                OutlinedButton(
                    onClick = { onPlayTracks(tracks, tracks.indices.random(), true) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("shuffle_all_button"),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_shuffle_all))
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenSortDialog) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = stringResource(R.string.action_sort),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
            TrackListItem(
                track = track,
                isCurrent = playbackState.currentTrack?.id == track.id,
                isPlaying = playbackState.isPlaying,
                isFavorite = track.id in favoriteIds,
                onClick = { onPlayTracks(tracks, idx, false) },
                onFavoriteClick = { onToggleFavorite(track.id) },
                onMoreClick = { onMoreClick(track) },
            )
        }
    }
}

@Composable
private fun PlaylistsTabView(
    playlists: List<PlaylistSummary>,
    recentCount: Int,
    favoriteCount: Int,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onPlayFavorites: () -> Unit,
    onPlayRecent: () -> Unit,
    onRename: (PlaylistSummary) -> Unit,
    onDelete: (PlaylistSummary) -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_playlist_hero)
    } else {
        painterResource(R.drawable.img_playlist_hero)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            // Hero banner card for Playlists
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .clickable(onClick = onCreatePlaylist)
                    .testTag("create_playlist_hero"),
            ) {
                AsyncImage(
                    model = R.drawable.img_playlist_hero,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xCC070B14),
                                    Color(0x880F172A),
                                    Color(0x441E1B4B),
                                )
                            )
                        )
                        .padding(20.dp),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                    ) {
                        Text(
                            text = "قوائم التشغيل الخاصة بك",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "نظّم أغانيك المفضلة حسب المزاج أو الرحلة",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_create_playlist),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmartPlaylistTile(
                    title = "المفضلة",
                    subtitle = "$favoriteCount أغنية",
                    icon = Icons.Rounded.Favorite,
                    accent = MaterialTheme.colorScheme.error,
                    onClick = onPlayFavorites,
                    modifier = Modifier.weight(1f),
                )
                SmartPlaylistTile(
                    title = "شُغّلت مؤخراً",
                    subtitle = "$recentCount أغنية",
                    icon = Icons.Rounded.PlayArrow,
                    accent = MaterialTheme.colorScheme.tertiary,
                    onClick = onPlayRecent,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (playlists.isEmpty()) {
            item {
                Text(
                    text = "اضغط على \"قائمة جديدة\" لإنشاء أول قائمة تشغيل خاصة بك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                )
            }
        } else {
            items(playlists, key = { it.id }) { pl ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenPlaylist(pl) },
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pl.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${pl.trackIds.size} أغنية",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onRename(pl) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "إعادة تسمية",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { onDelete(pl) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف القائمة",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartPlaylistTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AlbumsGridView(
    albums: List<AlbumInfo>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onAlbumClick: (AlbumInfo) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(albums, key = { "${it.id}_${it.name}" }) { album ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onAlbumClick(album) }
                    .padding(bottom = 6.dp),
            ) {
                AlbumArtImage(
                    artUri = album.artUri,
                    contentDescription = album.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    cornerRadius = 20.dp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Text(
                    text = "${album.artist} · ${album.trackCount} أغنية",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ArtistsListView(
    artists: List<ArtistInfo>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onArtistClick: (ArtistInfo) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomClearance, top = 6.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(artists, key = { it.name }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onArtistClick(artist) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artist.artUri != null) {
                        AlbumArtImage(
                            artUri = artist.artUri,
                            contentDescription = artist.name,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 26.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${artist.albumCount} ألبوم · ${artist.trackCount} أغنية",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldersListView(
    folders: List<FolderInfo>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onFolderClick: (FolderInfo) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomClearance, top = 6.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(folders, key = { it.path }) { folder ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onFolderClick(folder) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${folder.trackCount} أغنية  ·  ${folder.path}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailContentScreen(
    detail: DetailDestination,
    libraryState: LibraryUiState,
    playbackState: PlaybackUiState,
    currentPlaylistDetail: PlaylistSummary?,
    onBack: () -> Unit,
    onPlayTracks: (List<AudioTrack>, Int, Boolean) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onTrackMoreClick: (AudioTrack, Long?) -> Unit,
    onRenamePlaylist: (PlaylistSummary) -> Unit,
    onDeletePlaylist: (PlaylistSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tracksById = libraryState.combinedTracks.associateBy { it.id }
    val title: String
    val subtitle: String
    val tracks: List<AudioTrack>
    val artUri: android.net.Uri?
    val playlistId: Long?

    when (detail) {
        is DetailDestination.Album -> {
            title = detail.info.name
            subtitle = "${detail.info.artist} · ${detail.info.tracks.size} أغنية"
            tracks = detail.info.tracks
            artUri = detail.info.artUri
            playlistId = null
        }
        is DetailDestination.Artist -> {
            title = detail.info.name
            subtitle = "${detail.info.albumCount} ألبوم · ${detail.info.tracks.size} أغنية"
            tracks = detail.info.tracks
            artUri = detail.info.artUri
            playlistId = null
        }
        is DetailDestination.Folder -> {
            title = detail.info.name
            subtitle = detail.info.path
            tracks = detail.info.tracks
            artUri = detail.info.tracks.firstOrNull { it.albumArtUri != null }?.albumArtUri
            playlistId = null
        }
        is DetailDestination.Playlist -> {
            val pl = currentPlaylistDetail
            title = pl?.name ?: "قائمة التشغيل"
            tracks = pl?.trackIds.orEmpty().mapNotNull { tracksById[it] }
            subtitle = "${tracks.size} أغنية"
            artUri = tracks.firstOrNull { it.albumArtUri != null }?.albumArtUri
            playlistId = pl?.id
        }
    }

    val bottomClearance = if (playbackState.currentTrack != null) 96.dp else 20.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (currentPlaylistDetail != null) {
                IconButton(onClick = { onRenamePlaylist(currentPlaylistDetail) }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "إعادة تسمية")
                }
                IconButton(onClick = { onDeletePlaylist(currentPlaylistDetail) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف")
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = bottomClearance),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumArtImage(
                        artUri = artUri,
                        contentDescription = title,
                        modifier = Modifier.size(96.dp),
                        cornerRadius = 22.dp,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (tracks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onPlayTracks(tracks, 0, false) },
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تشغيل")
                                }
                                FilledTonalIconButton(
                                    onClick = { onPlayTracks(tracks, tracks.indices.random(), true) },
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = "خلط")
                                }
                            }
                        }
                    }
                }
            }

            if (tracks.isEmpty()) {
                item {
                    Text(
                        text = "لا توجد أغاني في هذا القسم بعد.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    )
                }
            } else {
                itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
                    TrackListItem(
                        track = track,
                        isCurrent = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying,
                        isFavorite = track.id in libraryState.favoriteIds,
                        onClick = { onPlayTracks(tracks, idx, false) },
                        onFavoriteClick = { onToggleFavorite(track.id) },
                        onMoreClick = { onTrackMoreClick(track, playlistId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionOrEmptyCard(
    imageRes: Int,
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String,
    onSecondaryClick: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(imageRes)
    } else {
        painterResource(imageRes)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = imageRes,
            contentDescription = title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(200.dp)
                .clip(RoundedCornerShape(32.dp)),
        )
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onPrimaryClick,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("empty_primary_action"),
        ) {
            Text(primaryLabel, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSecondaryClick,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("empty_secondary_action"),
        ) {
            Text(secondaryLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}
