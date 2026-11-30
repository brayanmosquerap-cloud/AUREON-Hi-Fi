package com.example.library

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.database.TrackEntity
import com.example.metadata.AudioMetadataExtractor
import com.example.utilities.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class LocalMusicScanner(
    private val context: Context,
    private val metadataExtractor: AudioMetadataExtractor,
) {

    private val artworkCacheDir: File by lazy {
        File(context.cacheDir, "aureon_album_art").apply { mkdirs() }
    }

    /**
     * Scans local device audio via MediaStore. Only queries audio media.
     */
    suspend fun scanMediaStore(): List<TrackEntity> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<TrackEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.DISC_NUMBER)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 2000"
        val sortOrder = "${MediaStore.Audio.Media.ALBUM} ASC, ${MediaStore.Audio.Media.TRACK} ASC"

        try {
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
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }
                val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                } else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else -1
                val discCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
                } else -1

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId
                    )
                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val fileName = cursor.getString(displayNameCol).orEmpty().trim()
                    val title = rawTitle.ifBlank { fileName.substringBeforeLast('.') }

                    val artist = cursor.getString(artistCol).orEmpty().trim()
                        .takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Artista desconocido"
                    val albumArtist = if (albumArtistCol >= 0) {
                        cursor.getString(albumArtistCol).orEmpty().trim()
                            .takeIf { it.isNotBlank() && it != "<unknown>" } ?: artist
                    } else artist

                    val albumTitle = cursor.getString(albumCol).orEmpty().trim()
                        .takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Álbum desconocido"
                    val msAlbumId = cursor.getLong(albumIdCol)
                    // Stable composite ID avoids merging different albums that share the same title
                    val stableAlbumId = "ms_${msAlbumId}_${albumArtist.lowercase().hashCode()}"

                    val rawTrackNum = cursor.getInt(trackCol)
                    val encodedDisc = if (rawTrackNum >= 1000) rawTrackNum / 1000 else 1
                    val trackNum = if (rawTrackNum >= 1000) rawTrackNum % 1000 else rawTrackNum
                    val explicitDisc = if (discCol >= 0) cursor.getInt(discCol) else 0
                    val discNumber = if (explicitDisc > 0) explicitDisc else encodedDisc

                    val year = cursor.getInt(yearCol).coerceAtLeast(0)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val dateAddedSec = cursor.getLong(dateAddedCol)
                    val sizeBytes = cursor.getLong(sizeCol).takeIf { it > 0L }
                    val mimeType = cursor.getString(mimeCol)
                    val genre = if (genreCol >= 0) {
                        cursor.getString(genreCol).orEmpty().trim().ifBlank { "Sin género" }
                    } else "Sin género"

                    val folderPath = if (relPathCol >= 0) {
                        val rawPath = cursor.getString(relPathCol).orEmpty()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            rawPath.trimEnd('/').ifBlank { "Almacenamiento interno" }
                        } else {
                            File(rawPath).parent ?: "Almacenamiento interno"
                        }
                    } else "Almacenamiento interno"

                    val artworkUri = resolveMediaStoreArtwork(
                        contentUri = contentUri,
                        msAlbumId = msAlbumId,
                        stableAlbumId = stableAlbumId,
                    )

                    val formatLabel = Formatters.inferFormatLabelFromMimeOrName(mimeType, fileName)

                    tracks += TrackEntity(
                        id = "ms_$mediaId",
                        contentUri = contentUri.toString(),
                        title = title,
                        artist = artist,
                        albumArtist = albumArtist,
                        albumId = stableAlbumId,
                        albumTitle = albumTitle,
                        trackNumber = trackNum.coerceAtLeast(0),
                        discNumber = discNumber.coerceAtLeast(1),
                        year = year,
                        genre = genre,
                        durationMs = durationMs,
                        dateAddedSec = dateAddedSec,
                        fileName = fileName.ifBlank { title },
                        folderPath = folderPath,
                        artworkUri = artworkUri,
                        formatLabel = formatLabel,
                        codec = mimeType,
                        sampleRateHz = null,
                        bitDepth = null,
                        bitrateBps = null,
                        channelCount = null,
                        fileSizeBytes = sizeBytes,
                        mimeType = mimeType,
                        isAvailable = true,
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        }
        tracks
    }

    /**
     * Scans a Storage Access Framework (SAF) folder tree recursively for local audio files.
     */
    suspend fun scanSafTree(treeUriString: String): List<TrackEntity> = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(treeUriString)
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val result = mutableListOf<TrackEntity>()
        traverseDocumentTree(
            dir = root,
            folderLabel = root.name ?: "Carpeta importada",
            output = result,
        )
        result
    }

    /**
     * Scans explicitly imported individual audio file URIs picked via SAF.
     */
    suspend fun scanImportedUris(uris: List<Uri>): List<TrackEntity> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri ->
            val doc = DocumentFile.fromSingleUri(context, uri)
            val fileName = doc?.name ?: uri.lastPathSegment ?: "Pista local"
            val mime = doc?.type ?: context.contentResolver.getType(uri)
            if (mime?.startsWith("audio/") == true || Formatters.isSupportedAudioExtension(fileName)) {
                extractTrackFromUri(
                    uri = uri,
                    fileName = fileName,
                    mimeType = mime,
                    sizeBytes = doc?.length()?.takeIf { it > 0L },
                    folderPath = "Archivos importados",
                    folderCoverUri = null,
                )
            } else {
                null
            }
        }
    }

    private suspend fun traverseDocumentTree(
        dir: DocumentFile,
        folderLabel: String,
        output: MutableList<TrackEntity>,
        depth: Int = 0,
    ) {
        if (depth > 8 || !dir.isDirectory || !dir.canRead()) return
        val children = dir.listFiles()

        // Priority 3 artwork: local folder cover image if authorized
        val folderCoverUri = children.firstOrNull { child ->
            val lower = child.name?.lowercase().orEmpty()
            child.isFile && lower in setOf("cover.jpg", "cover.jpeg", "cover.png", "folder.jpg", "folder.png", "front.jpg", "album.jpg")
        }?.uri?.toString()

        for (child in children) {
            if (child.isDirectory) {
                val subPath = "$folderLabel/${child.name ?: "Subcarpeta"}"
                traverseDocumentTree(child, subPath, output, depth + 1)
            } else if (child.isFile) {
                val name = child.name ?: continue
                val mime = child.type
                if (mime?.startsWith("audio/") == true || Formatters.isSupportedAudioExtension(name)) {
                    val entity = extractTrackFromUri(
                        uri = child.uri,
                        fileName = name,
                        mimeType = mime,
                        sizeBytes = child.length().takeIf { it > 0L },
                        folderPath = folderLabel,
                        folderCoverUri = folderCoverUri,
                    )
                    if (entity != null) output += entity
                }
            }
        }
    }

    private suspend fun extractTrackFromUri(
        uri: Uri,
        fileName: String,
        mimeType: String?,
        sizeBytes: Long?,
        folderPath: String,
        folderCoverUri: String?,
    ): TrackEntity? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.')
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotBlank() } ?: "Artista desconocido"
            val albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?.trim()?.takeIf { it.isNotBlank() } ?: artist
            val albumTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotBlank() } ?: folderPath.substringAfterLast('/')
            val rawTrack = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0
            val rawDisc = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                ?.substringBefore('/')?.trim()?.toIntOrNull() ?: 1
            val year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?.take(4)?.toIntOrNull() ?: 0
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.trim()?.takeIf { it.isNotBlank() } ?: "Sin género"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            val stableAlbumId = "saf_${albumTitle.lowercase().hashCode()}_${albumArtist.lowercase().hashCode()}"
            val embeddedPicture = retriever.embeddedPicture
            val artworkUri = if (embeddedPicture != null && embeddedPicture.isNotEmpty()) {
                cacheArtworkBytes(stableAlbumId, embeddedPicture)
            } else {
                folderCoverUri
            }

            val technical = metadataExtractor.extractMetadata(
                contentUri = uri,
                fallbackMime = mimeType,
                fallbackFileName = fileName,
                fallbackSizeBytes = sizeBytes,
            )

            TrackEntity(
                id = "saf_${uri.toString().hashCode()}",
                contentUri = uri.toString(),
                title = title,
                artist = artist,
                albumArtist = albumArtist,
                albumId = stableAlbumId,
                albumTitle = albumTitle,
                trackNumber = rawTrack,
                discNumber = rawDisc.coerceAtLeast(1),
                year = year,
                genre = genre,
                durationMs = durationMs,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                fileName = fileName,
                folderPath = folderPath,
                artworkUri = artworkUri,
                formatLabel = technical.formatLabel,
                codec = technical.codec,
                sampleRateHz = technical.sampleRateHz,
                bitDepth = technical.bitDepth,
                bitrateBps = technical.bitrateBps,
                channelCount = technical.channelCount,
                fileSizeBytes = sizeBytes,
                mimeType = technical.mimeType ?: mimeType,
                isAvailable = true,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Artwork priority:
     * 1. Cached embedded artwork
     * 2. MediaStore album art URI
     */
    private fun resolveMediaStoreArtwork(
        contentUri: Uri,
        msAlbumId: Long,
        stableAlbumId: String,
    ): String? {
        val cachedFile = File(artworkCacheDir, "$stableAlbumId.jpg")
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            return Uri.fromFile(cachedFile).toString()
        }

        // Try embedded art once per album
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, contentUri)
            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) {
                val cachedUri = cacheArtworkBytes(stableAlbumId, embedded)
                if (cachedUri != null) return cachedUri
            }
        } catch (_: Exception) {
            // Fall through to MediaStore album art URI
        } finally {
            runCatching { retriever.release() }
        }

        if (msAlbumId > 0L) {
            return ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                msAlbumId,
            ).toString()
        }
        return null
    }

    private fun cacheArtworkBytes(albumId: String, bytes: ByteArray): String? {
        return runCatching {
            val file = File(artworkCacheDir, "$albumId.jpg")
            if (!file.exists() || file.length() == 0L) {
                FileOutputStream(file).use { it.write(bytes) }
            }
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    fun clearArtworkCache() {
        artworkCacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun getArtworkCacheSizeBytes(): Long {
        return artworkCacheDir.listFiles()?.sumOf { it.length() } ?: 0L
    }
}
