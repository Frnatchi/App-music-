package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.R
import com.example.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreRepository(private val context: Context) {

    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    suspend fun scanDeviceTracks(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        val unknownArtist = context.getString(R.string.unknown_artist)
        val unknownAlbum = context.getString(R.string.unknown_album)

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "مقطع صوتي" }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") unknownArtist else rawArtist
                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") unknownAlbum else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol)
                    val dateAdded = cursor.getLong(dateCol)
                    val sizeBytes = cursor.getLong(sizeCol)
                    val trackNum = cursor.getInt(trackCol) % 1000
                    val mimeType = cursor.getString(mimeCol).orEmpty().ifBlank { "audio/*" }

                    val rawData = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val rawRelPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""

                    val folderPath = when {
                        rawRelPath.isNotBlank() -> rawRelPath.trimEnd('/')
                        rawData.isNotBlank() -> File(rawData).parent.orEmpty()
                        else -> "Music"
                    }
                    val folderName = folderPath.substringAfterLast('/').ifBlank { "الموسيقى" }

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId)
                    } else {
                        null
                    }

                    if (durationMs > 0L || sizeBytes > 0L) {
                        tracks.add(
                            AudioTrack(
                                id = id,
                                title = title,
                                artist = artist,
                                album = album,
                                albumId = albumId,
                                albumArtUri = artUri,
                                folderName = folderName,
                                folderPath = folderPath,
                                durationMs = durationMs,
                                contentUri = contentUri,
                                dateAddedSec = dateAdded,
                                sizeBytes = sizeBytes,
                                trackNumber = trackNum,
                                mimeType = mimeType,
                            )
                        )
                    }
                }
            }
        }
        tracks
    }

    suspend fun resolvePickedUri(uri: Uri): AudioTrack? = withContext(Dispatchers.IO) {
        runCatching {
            val unknownArtist = context.getString(R.string.unknown_artist)
            val unknownAlbum = context.getString(R.string.unknown_album)

            var displayName = ""
            var sizeBytes = 0L
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx).orEmpty()
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val retriever = MediaMetadataRetriever()
            var title = displayName.substringBeforeLast('.').ifBlank { "ملف صوتي" }
            var artist = unknownArtist
            var album = unknownAlbum
            var durationMs = 0L
            var mimeType = context.contentResolver.getType(uri).orEmpty().ifBlank { "audio/*" }

            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { durationMs = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                    ?.takeIf { it.isNotBlank() }?.let { mimeType = it }
            } finally {
                runCatching { retriever.release() }
            }

            // Use a stable negative hash ID so picked SAF URIs never collide with positive MediaStore IDs
            val syntheticId = -(uri.toString().hashCode().toLong() and 0x7FFFFFFFL).coerceAtLeast(1L)

            AudioTrack(
                id = syntheticId,
                title = title,
                artist = artist,
                album = album,
                albumId = 0L,
                albumArtUri = null,
                folderName = "ملفات مختارة",
                folderPath = "Picked",
                durationMs = durationMs,
                contentUri = uri,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                sizeBytes = sizeBytes,
                trackNumber = 0,
                mimeType = mimeType,
            )
        }.getOrNull()
    }
}
