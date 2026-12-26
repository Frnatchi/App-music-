package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MusicDatabase
import com.example.data.local.PlayerPreferences
import com.example.data.repository.LibraryRepository
import com.example.data.repository.MediaStoreRepository
import com.example.model.AlbumInfo
import com.example.model.ArtistInfo
import com.example.model.AudioTrack
import com.example.model.DetailDestination
import com.example.model.EqPreset
import com.example.model.FolderInfo
import com.example.model.LibraryTab
import com.example.model.PlaybackUiState
import com.example.model.PlaylistSummary
import com.example.model.SortOption
import com.example.playback.PlaybackController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val activeTab: LibraryTab = LibraryTab.TRACKS,
    val sortOption: SortOption = SortOption.TITLE,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isDarkTheme: Boolean = true,
    val detailDestination: DetailDestination? = null,
    val isNowPlayingVisible: Boolean = false,
    val allTracks: List<AudioTrack> = emptyList(),
    val pickedTracks: List<AudioTrack> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val recentTrackIds: List<Long> = emptyList(),
    val infoMessage: String? = null,
) {
    val combinedTracks: List<AudioTrack>
        get() {
            val map = LinkedHashMap<Long, AudioTrack>()
            pickedTracks.forEach { map[it.id] = it }
            allTracks.forEach { map[it.id] = it }
            return applySort(map.values.toList(), sortOption)
        }

    val filteredTracks: List<AudioTrack>
        get() {
            val q = searchQuery.trim()
            if (q.isBlank()) return combinedTracks
            return combinedTracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true) ||
                    it.folderName.contains(q, ignoreCase = true)
            }
        }

    val favoriteTracks: List<AudioTrack>
        get() = filteredTracks.filter { it.id in favoriteIds }

    val albums: List<AlbumInfo>
        get() = filteredTracks
            .groupBy { it.albumId to it.album }
            .map { (key, tracks) ->
                AlbumInfo(
                    id = key.first,
                    name = key.second,
                    artist = tracks.firstOrNull()?.artist.orEmpty(),
                    artUri = tracks.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                    trackCount = tracks.size,
                    tracks = tracks.sortedBy { it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE },
                )
            }
            .sortedBy { it.name.lowercase() }

    val artists: List<ArtistInfo>
        get() = filteredTracks
            .groupBy { it.artist }
            .map { (artistName, tracks) ->
                ArtistInfo(
                    name = artistName,
                    albumCount = tracks.map { it.album }.distinct().size,
                    trackCount = tracks.size,
                    artUri = tracks.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                    tracks = tracks,
                )
            }
            .sortedBy { it.name.lowercase() }

    val folders: List<FolderInfo>
        get() = filteredTracks
            .groupBy { it.folderPath }
            .map { (path, tracks) ->
                FolderInfo(
                    name = tracks.firstOrNull()?.folderName ?: "الموسيقى",
                    path = path,
                    trackCount = tracks.size,
                    tracks = tracks,
                )
            }
            .sortedBy { it.name.lowercase() }

    val recentTracks: List<AudioTrack>
        get() {
            val byId = combinedTracks.associateBy { it.id }
            return recentTrackIds.mapNotNull { byId[it] }
        }

    private fun applySort(list: List<AudioTrack>, sort: SortOption): List<AudioTrack> = when (sort) {
        SortOption.TITLE -> list.sortedBy { it.title.lowercase() }
        SortOption.ARTIST -> list.sortedBy { it.artist.lowercase() }
        SortOption.DATE_ADDED -> list.sortedByDescending { it.dateAddedSec }
        SortOption.DURATION -> list.sortedByDescending { it.durationMs }
    }
}

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MusicDatabase.getInstance(application)
    private val preferences = PlayerPreferences(application)
    private val repository = LibraryRepository(
        mediaStoreRepository = MediaStoreRepository(application),
        musicDao = database.musicDao(),
        preferences = preferences,
    )

    val playbackController = PlaybackController(
        context = application,
        onTrackStarted = { track ->
            viewModelScope.launch { repository.recordTrackPlayed(track.id) }
        },
    )

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    private val _libraryState = MutableStateFlow(LibraryUiState())
    val libraryState: StateFlow<LibraryUiState> = _libraryState.asStateFlow()

    val currentPlaylistDetail: StateFlow<PlaylistSummary?> = combine(
        _libraryState,
        repository.playlists,
    ) { state, playlists ->
        val dest = state.detailDestination as? DetailDestination.Playlist ?: return@combine null
        playlists.firstOrNull { it.id == dest.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        playbackController.connect()
        observePersistence()
    }

    private fun observePersistence() {
        viewModelScope.launch {
            val prefs = repository.savedPreferences.first()
            playbackController.applyEqualizer(prefs.eqPresetId, prefs.eqBands, prefs.bassBoost)
        }
        viewModelScope.launch {
            repository.savedPreferences.collect { prefs ->
                _libraryState.update {
                    it.copy(
                        isDarkTheme = prefs.isDarkTheme,
                        sortOption = prefs.sortOption,
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.favoriteIds.collect { ids ->
                _libraryState.update { it.copy(favoriteIds = ids.toSet()) }
            }
        }
        viewModelScope.launch {
            repository.playlists.collect { playlists ->
                _libraryState.update { it.copy(playlists = playlists) }
            }
        }
        viewModelScope.launch {
            repository.recentTracks.collect { recents ->
                _libraryState.update { it.copy(recentTrackIds = recents.map { r -> r.trackId }) }
            }
        }
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        val wasGranted = _libraryState.value.hasAudioPermission
        _libraryState.update { it.copy(hasAudioPermission = granted) }
        if (granted && (!wasGranted || _libraryState.value.allTracks.isEmpty())) {
            refreshLibrary()
        }
    }

    fun refreshLibrary() {
        if (!_libraryState.value.hasAudioPermission) return
        viewModelScope.launch {
            _libraryState.update { it.copy(isScanning = true) }
            val tracks = repository.scanDeviceTracks()
            _libraryState.update {
                it.copy(
                    allTracks = tracks,
                    isScanning = false,
                )
            }
        }
    }

    fun importPickedAudioUris(uris: List<Uri>, autoPlayFirst: Boolean = true) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _libraryState.update { it.copy(isScanning = true) }
            val resolved = uris.mapNotNull { uri ->
                repository.resolvePickedUri(uri)
            }
            if (resolved.isNotEmpty()) {
                _libraryState.update { curr ->
                    val merged = (resolved + curr.pickedTracks).distinctBy { it.id }
                    curr.copy(pickedTracks = merged, isScanning = false)
                }
                if (autoPlayFirst) {
                    playbackController.playTracks(resolved, 0)
                    setNowPlayingVisible(true)
                }
            } else {
                _libraryState.update {
                    it.copy(
                        isScanning = false,
                        infoMessage = "تعذّر قراءة الملف الصوتي المختار",
                    )
                }
            }
        }
    }

    fun selectTab(tab: LibraryTab) {
        _libraryState.update { it.copy(activeTab = tab, detailDestination = null) }
    }

    fun openDetail(destination: DetailDestination) {
        _libraryState.update { it.copy(detailDestination = destination) }
    }

    fun closeDetail() {
        _libraryState.update { it.copy(detailDestination = null) }
    }

    fun setNowPlayingVisible(visible: Boolean) {
        _libraryState.update { it.copy(isNowPlayingVisible = visible) }
    }

    fun setSearchActive(active: Boolean) {
        _libraryState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else it.searchQuery,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _libraryState.update { it.copy(searchQuery = query) }
    }

    fun setSortOption(option: SortOption) {
        viewModelScope.launch { repository.setSortOption(option) }
    }

    fun toggleDarkTheme() {
        val next = !_libraryState.value.isDarkTheme
        viewModelScope.launch { repository.setDarkTheme(next) }
    }

    fun toggleFavorite(trackId: Long) {
        val currentlyFav = trackId in _libraryState.value.favoriteIds
        viewModelScope.launch { repository.toggleFavorite(trackId, currentlyFav) }
    }

    fun playTracks(tracks: List<AudioTrack>, startIndex: Int, shuffle: Boolean = false) {
        playbackController.playTracks(tracks, startIndex, shuffle)
    }

    fun addTrackToQueue(track: AudioTrack) {
        playbackController.addToQueue(track)
        _libraryState.update { it.copy(infoMessage = "تمت إضافة \"${track.title}\" إلى قائمة الانتظار") }
    }

    fun createPlaylist(name: String, initialTrackId: Long? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(clean)
            if (initialTrackId != null) {
                repository.addTrackToPlaylist(id, initialTrackId)
            }
            _libraryState.update { it.copy(infoMessage = "تم إنشاء قائمة \"$clean\"") }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { repository.renamePlaylist(playlistId, clean) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if ((_libraryState.value.detailDestination as? DetailDestination.Playlist)?.id == playlistId) {
                closeDetail()
            }
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, trackId)
            _libraryState.update { it.copy(infoMessage = "تمت الإضافة إلى قائمة التشغيل") }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun selectEqPreset(preset: EqPreset) {
        val bands = if (preset == EqPreset.CUSTOM) {
            playbackState.value.eqBands
        } else {
            preset.bandLevelsNormalized
        }
        val bass = if (preset == EqPreset.CUSTOM) {
            playbackState.value.bassBoost
        } else {
            preset.bassBoost
        }
        playbackController.applyEqualizer(preset.id, bands, bass)
        viewModelScope.launch { repository.saveEqualizer(preset.id, bands, bass) }
    }

    fun updateEqBand(bandIndex: Int, value: Float) {
        val updated = playbackState.value.eqBands.toMutableList()
        if (bandIndex in updated.indices) {
            updated[bandIndex] = value.coerceIn(-1f, 1f)
            val bass = playbackState.value.bassBoost
            playbackController.applyEqualizer(EqPreset.CUSTOM.id, updated, bass)
            viewModelScope.launch { repository.saveEqualizer(EqPreset.CUSTOM.id, updated, bass) }
        }
    }

    fun updateBassBoost(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        val bands = playbackState.value.eqBands
        playbackController.applyEqualizer(EqPreset.CUSTOM.id, bands, clamped)
        viewModelScope.launch { repository.saveEqualizer(EqPreset.CUSTOM.id, bands, clamped) }
    }

    fun setSleepTimer(minutes: Int) {
        playbackController.setSleepTimer(minutes)
        val msg = when (minutes) {
            0 -> "تم إيقاف مؤقت النوم"
            -1 -> "سيتوقف التشغيل عند نهاية الأغنية الحالية"
            else -> "تم ضبط مؤقت النوم بعد $minutes دقيقة"
        }
        _libraryState.update { it.copy(infoMessage = msg) }
    }

    fun clearInfoMessage() {
        _libraryState.update { it.copy(infoMessage = null) }
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
