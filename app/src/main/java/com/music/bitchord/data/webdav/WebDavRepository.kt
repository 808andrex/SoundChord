package com.music.bitchord.data.webdav

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.remote.RemoteArtReader
import com.music.bitchord.data.remote.RemoteTags
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLDecoder
import java.util.Locale

/**
 * WebDAV library as [Song] rows, shaped like the on-device library so the
 * same Songs / Artists / Albums view can draw it.
 *
 * Stateless apart from [AppSettings]: every load re-lists the server. The
 * album of a track is its parent folder, which groups a "Music/Artist/Album"
 * remote layout back into releases without any tags.
 */
object WebDavRepository {

    private const val MAX_TAG_FETCH_TRACKS = 150
    private const val TAG_FETCH_CONCURRENCY = 8
    private const val TAG_FETCH_TIMEOUT_MS = 4_000L

    fun isConfigured(): Boolean =
        WebDavConfig.isConfigured(AppSettings.webdavUrl.value)

    suspend fun getSongs(): List<Song> = withContext(Dispatchers.IO) {
        val url = AppSettings.webdavUrl.value
        if (!WebDavConfig.isConfigured(url)) return@withContext emptyList()
        val username = AppSettings.webdavUsername.value
        val password = AppSettings.webdavPassword.value
        WebDavAuth.update(url, username, password)
        val listing = WebDavClient.listLibrary(
            baseUrl = url,
            username = username,
            password = password,
        ).getOrThrow()
        val artByDir = listing.images.groupBy { dirKey(it.url) }
        val shouldReadTags = listing.audio.size <= MAX_TAG_FETCH_TRACKS
        if (!shouldReadTags) {
            return@withContext listing.audio.map { entry ->
                entry.toSong(
                    artworkUrl = artworkFor(entry.url, artByDir[dirKey(entry.url)].orEmpty()),
                    readTags = false,
                )
            }
        }
        val semaphore = Semaphore(TAG_FETCH_CONCURRENCY)
        listing.audio.map { entry ->
            async {
                semaphore.withPermit {
                    val artworkUrl = artworkFor(entry.url, artByDir[dirKey(entry.url)].orEmpty())
                    val tags = withTimeoutOrNull(TAG_FETCH_TIMEOUT_MS) { readTags(entry.url) }
                    entry.toSongWithTags(artworkUrl = artworkUrl, tags = tags)
                }
            }
        }.awaitAll()
    }

    suspend fun testConnection(
        url: String,
        username: String,
        password: String,
    ): Result<Unit> = WebDavClient.testConnection(url, username, password)

    fun WebDavClient.Entry.toSong(
        artworkUrl: String? = null,
        readTags: Boolean = true,
    ): Song = toSongWithTags(
        artworkUrl = artworkUrl,
        tags = if (readTags) readTags(url) else null,
    )

    private fun WebDavClient.Entry.toSongWithTags(
        artworkUrl: String?,
        tags: RemoteTags.Tags?,
    ): Song {
        val folderAlbum = parentFolderName(url)
        val base = WebDavConfig.songFor(url, albumName = tags?.album ?: folderAlbum)
        return base.copy(
            title = tags?.title ?: base.title,
            artist = tags?.artist ?: base.artist,
            albumName = tags?.album ?: base.albumName,
            thumbnailUrl = artworkUrl,
        )
    }

    private fun readTags(streamUrl: String): RemoteTags.Tags? {
        val reader = RemoteArtReader.http(streamUrl)
        return try {
            RemoteTags.extract(reader)
        } finally {
            runCatching { reader.close() }
        }
    }

    /**
     * The cover for a track: a picture filed beside it. Embedded pictures
     * inside the audio itself are not read — that would be a ranged fetch per
     * track at list time. See [RemoteArtwork][com.music.bitchord.data.remote.RemoteArtwork].
     */
    fun artworkFor(fileUrl: String, siblings: List<WebDavClient.Entry>): String? =
        com.music.bitchord.data.remote.RemoteArtwork.pick(siblings.map { it.url })

    private fun dirKey(fileUrl: String): String = runCatching {
        val uri = java.net.URI(fileUrl)
        "${uri.host.orEmpty()}${uri.path.orEmpty().trimEnd('/').substringBeforeLast('/', "")}"
    }.getOrDefault(fileUrl.substringBeforeLast('/')).lowercase(Locale.ROOT)

    internal fun parentFolderName(fileUrl: String): String? = runCatching {
        val path = java.net.URI(fileUrl).path.orEmpty().trimEnd('/')
        val parent = path.substringBeforeLast('/', "").substringAfterLast('/').trim()
        URLDecoder.decode(parent, "UTF-8").takeIf { it.isNotBlank() }
    }.getOrNull()
}
