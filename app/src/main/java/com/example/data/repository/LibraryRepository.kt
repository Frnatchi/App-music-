package com.example.data.repository

import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.MusicDao
import com.example.data.local.PlayerPreferences
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.RecentTrackEntity
import com.example.data.local.SavedPreferences
import com.example.model.AudioTrack
import com.example.model.PlaylistSummary
import com.example.model.SortOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class LibraryRepository(
    private val mediaStoreRepository: MediaStoreRepository,
    private val musicDao: MusicDao,
    private val preferences: PlayerPreferences,
) {
    val savedPreferences: Flow<SavedPreferences> = preferences.preferencesFlow
    val favoriteIds: Flow<List<Long>> = musicDao.observeFavoriteIds()
    val recentTracks: Flow<List<RecentTrackEntity>> = musicDao.observeRecentTracks()

    val playlists: Flow<List<PlaylistSummary>> = combine(
        musicDao.observePlaylists(),
        musicDao.observeAllPlaylistRefs(),
    ) { entities, refs ->
        val refsByPlaylist = refs.groupBy { it.playlistId }
        entities.map { entity ->
            PlaylistSummary(
                id = entity.id,
                name = entity.name,
                createdAt = entity.createdAt,
                trackIds = refsByPlaylist[entity.id].orEmpty().map { it.trackId },
                coverUri = null,
            )
        }
    }

    suspend fun scanDeviceTracks(): List<AudioTrack> = mediaStoreRepository.scanDeviceTracks()

    suspend fun resolvePickedUri(uri: android.net.Uri): AudioTrack? =
        mediaStoreRepository.resolvePickedUri(uri)

    suspend fun setFavorite(trackId: Long, isFavorite: Boolean) {
        if (isFavorite) {
            musicDao.addFavorite(FavoriteTrackEntity(trackId))
        } else {
            musicDao.removeFavorite(trackId)
        }
    }

    suspend fun toggleFavorite(trackId: Long, currentlyFavorite: Boolean) {
        setFavorite(trackId, !currentlyFavorite)
    }

    suspend fun createPlaylist(name: String): Long =
        musicDao.insertPlaylist(PlaylistEntity(name = name.trim()))

    suspend fun renamePlaylist(playlistId: Long, newName: String) =
        musicDao.renamePlaylist(playlistId, newName.trim())

    suspend fun deletePlaylist(playlistId: Long) =
        musicDao.deletePlaylist(playlistId)

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) =
        musicDao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId))

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) =
        musicDao.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)

    suspend fun recordTrackPlayed(trackId: Long) {
        val existing = musicDao.getRecentTrack(trackId)
        musicDao.upsertRecentTrack(
            RecentTrackEntity(
                trackId = trackId,
                lastPlayedAt = System.currentTimeMillis(),
                playCount = (existing?.playCount ?: 0) + 1,
            )
        )
    }

    suspend fun setDarkTheme(darkTheme: Boolean) = preferences.setDarkTheme(darkTheme)

    suspend fun setSortOption(sortOption: SortOption) = preferences.setSortOption(sortOption)

    suspend fun saveEqualizer(presetId: String, bands: List<Float>, bassBoost: Float) =
        preferences.saveEqualizer(presetId, bands, bassBoost)
}
