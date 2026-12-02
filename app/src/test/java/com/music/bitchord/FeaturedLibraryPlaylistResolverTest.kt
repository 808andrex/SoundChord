package com.music.bitchord

import com.music.bitchord.data.FeaturedLibraryPlaylistResolver
import com.music.bitchord.data.LibraryFeaturedSnapshot
import com.music.bitchord.data.canvas.PlaylistMotionEntry
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.spotify.LocalPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class FeaturedLibraryPlaylistResolverTest {

    private val fixedNow = LocalDateTime.of(2026, 5, 10, 14, 0)
    private val formatSpanishTracks: (Int) -> String = { n -> if (n == 1) "1 pista" else "$n pistas" }

    private fun sampleSongs(count: Int): List<Song> = (1..count).map { i ->
        Song(
            videoId = "vid_$i",
            title = "Song $i",
            artist = "Artist $i",
            thumbnailUrl = "https://lh3.googleusercontent.com/song_cover_$i=w544-h544-l90-rj",
        )
    }

    @Test
    fun `saved Apple Music playlist uses official cover and real curator instead of collage and user name`() {
        val rnbRemote = UserPlaylist(
            playlistId = "PLrnbSaved001",
            title = "R&B Now",
            subtitle = "Kevin Pesantes • 50 songs",
            thumbnailUrl = "https://yt3.ggpht.com/yt-auto-four-song-collage=w544-h544",
        )
        val motion = mapOf(
            "PLrnbSaved001" to PlaylistMotionEntry(
                coverUrl = "https://is1-ssl.mzstatic.com/image/thumb/Features126/v4/rnb/600x600bb.jpg",
                applePlaylistId = "pl.b7ae3e0a28e84c5c96c4284b6a6c70af",
                storefront = "us",
                author = "Apple Music R&B",
            ),
        )
        val snapshot = LibraryFeaturedSnapshot(
            remotePlaylists = listOf(rnbRemote),
            localPlaylists = emptyList(),
            motionEntries = motion,
            customCovers = emptyMap(),
            listenerDisplayName = "Kevin Pesantes",
        )

        val pick = FeaturedLibraryPlaylistResolver.resolveFeaturedPick(
            snapshot = snapshot,
            now = fixedNow,
            formatTrackCount = formatSpanishTracks,
        )

        assertNotNull(pick)
        assertEquals(TopPickKind.EDITORIAL_PLAYLIST, pick!!.kind)
        assertTrue(pick.isLibraryPlaylist)
        assertEquals("R&B Now", pick.title)
        assertEquals("Apple Music R&B · 50 pistas", pick.subtitle)
        assertEquals(
            listOf("https://is1-ssl.mzstatic.com/image/thumb/Features126/v4/rnb/600x600bb.jpg"),
            pick.images,
        )
        assertFalse(pick.subtitle.contains("Kevin Pesantes", ignoreCase = true))
    }

    @Test
    fun `saved Apple Music playlist without official cover is excluded rather than showing generic 4-song collage`() {
        val rnbRemoteNoCover = UserPlaylist(
            playlistId = "PLrnbMissingArt",
            title = "R&B Now",
            subtitle = "Kevin Pesantes • 50 songs",
            thumbnailUrl = "https://yt3.ggpht.com/yt-auto-four-song-collage=w544-h544",
        )
        val motionWithoutCover = mapOf(
            "PLrnbMissingArt" to PlaylistMotionEntry(
                coverUrl = null,
                applePlaylistId = "pl.b7ae3e0a28e84c5c96c4284b6a6c70af",
                author = "Apple Music R&B",
            ),
        )
        val snapshot = LibraryFeaturedSnapshot(
            remotePlaylists = listOf(rnbRemoteNoCover),
            localPlaylists = emptyList(),
            motionEntries = motionWithoutCover,
            customCovers = emptyMap(),
            listenerDisplayName = "Kevin Pesantes",
        )

        val pick = FeaturedLibraryPlaylistResolver.resolveFeaturedPick(
            snapshot = snapshot,
            now = fixedNow,
            formatTrackCount = formatSpanishTracks,
        )

        assertNull(pick)
    }

    @Test
    fun `Replay 26 uses official cover_replay_26 and SoundChord curator`() {
        val replayLocal = LocalPlaylist(
            id = "replay_year_2026",
            title = "Replay ’26",
            songs = sampleSongs(50),
            author = "SoundChord",
        )
        val snapshot = LibraryFeaturedSnapshot(
            remotePlaylists = emptyList(),
            localPlaylists = listOf(replayLocal),
            motionEntries = emptyMap(),
            customCovers = emptyMap(),
            listenerDisplayName = "Kevin Pesantes",
        )

        val pick = FeaturedLibraryPlaylistResolver.resolveFeaturedPick(
            snapshot = snapshot,
            now = fixedNow,
            replayCoverProvider = { year -> "file:///data/user/0/app/files/playlist_covers/replay_year_$year.jpg" },
            formatTrackCount = formatSpanishTracks,
        )

        assertNotNull(pick)
        assertEquals("Replay ’26", pick!!.title)
        assertEquals("SoundChord · 50 pistas", pick.subtitle)
        assertEquals(
            listOf("file:///data/user/0/app/files/playlist_covers/replay_year_2026.jpg"),
            pick.images,
        )
    }

    @Test
    fun `user created playlist prioritizes custom cover and falls back to 4-song collage only when unassigned`() {
        val userWithCustomCover = LocalPlaylist(
            id = "sp_local_custom",
            title = "Night Drives",
            songs = sampleSongs(18),
        )
        val withCoverSnapshot = LibraryFeaturedSnapshot(
            remotePlaylists = emptyList(),
            localPlaylists = listOf(userWithCustomCover),
            motionEntries = emptyMap(),
            customCovers = mapOf("sp_local_custom" to "file:///data/user/0/app/files/playlist_covers/sp_local_custom.jpg"),
            listenerDisplayName = "Kevin Pesantes",
        )

        val pickWithCover = FeaturedLibraryPlaylistResolver.resolveFeaturedPick(
            snapshot = withCoverSnapshot,
            now = fixedNow,
            formatTrackCount = formatSpanishTracks,
        )
        assertNotNull(pickWithCover)
        assertEquals("Kevin Pesantes · 18 pistas", pickWithCover!!.subtitle)
        assertEquals(
            listOf("file:///data/user/0/app/files/playlist_covers/sp_local_custom.jpg"),
            pickWithCover.images,
        )

        val noCoverSnapshot = withCoverSnapshot.copy(customCovers = emptyMap())
        val pickCollage = FeaturedLibraryPlaylistResolver.resolveFeaturedPick(
            snapshot = noCoverSnapshot,
            now = fixedNow,
            formatTrackCount = formatSpanishTracks,
        )
        assertNotNull(pickCollage)
        assertEquals(4, pickCollage!!.images.size)
        assertEquals("Kevin Pesantes · 18 pistas", pickCollage.subtitle)
    }

    @Test
    fun `deleting featured playlist immediately replaces it with next eligible playlist or hides card`() {
        val existingPicks = listOf(
            TopPick(kind = TopPickKind.FAVORITES_MIX, title = "Tus favoritos"),
            TopPick(
                kind = TopPickKind.EDITORIAL_PLAYLIST,
                title = "R&B Now",
                subtitle = "Apple Music R&B · 50 pistas",
                images = listOf("https://is1-ssl.mzstatic.com/image/thumb/rnb/600x600bb.jpg"),
                browseId = "VLPLrnbSaved001",
                isLibraryPlaylist = true,
            ),
            TopPick(
                kind = TopPickKind.EDITORIAL_PLAYLIST,
                title = "New Music Daily",
                subtitle = "Apple Music",
                images = listOf("https://is1-ssl.mzstatic.com/image/thumb/nmd/600x600bb.jpg"),
                browseId = "apple:playlist:us:pl.2b0e6e332fdf4b7a91164da3162127b5",
                isLibraryPlaylist = false,
            ),
        )

        // Case 1: R&B Now deleted, another eligible playlist (Chill Vibes) exists -> immediately swapped
        val remainingPlaylist = UserPlaylist(
            playlistId = "PLuserChill",
            title = "Chill Vibes",
            subtitle = "Kevin Pesantes • 12 songs",
            thumbnailUrl = "https://lh3.googleusercontent.com/chill-cover=w544-h544",
        )
        val afterDeleteWithFallback = FeaturedLibraryPlaylistResolver.reconcileTopPicks(
            currentPicks = existingPicks,
            snapshot = LibraryFeaturedSnapshot(
                remotePlaylists = listOf(remainingPlaylist),
                localPlaylists = emptyList(),
                motionEntries = emptyMap(),
                customCovers = emptyMap(),
                pendingDeletedIds = setOf("PLrnbSaved001"),
                remotePlaylistsLoaded = true,
                listenerDisplayName = "Kevin Pesantes",
            ),
            now = fixedNow,
            formatTrackCount = formatSpanishTracks,
        )

        assertEquals(3, afterDeleteWithFallback.size)
        assertEquals(TopPickKind.FAVORITES_MIX, afterDeleteWithFallback[0].kind)
        assertEquals("Chill Vibes", afterDeleteWithFallback[1].title)
        assertEquals("Kevin Pesantes · 12 pistas", afterDeleteWithFallback[1].subtitle)
        assertEquals("New Music Daily", afterDeleteWithFallback[2].title)

        // Case 2: R&B Now deleted and NO eligible playlists remain -> Library card hidden, catalog card kept
        val afterDeleteEmpty = FeaturedLibraryPlaylistResolver.reconcileTopPicks(
            currentPicks = existingPicks,
            snapshot = LibraryFeaturedSnapshot(
                remotePlaylists = emptyList(),
                localPlaylists = emptyList(),
                motionEntries = emptyMap(),
                customCovers = emptyMap(),
                pendingDeletedIds = setOf("PLrnbSaved001"),
                remotePlaylistsLoaded = true,
                listenerDisplayName = "Kevin Pesantes",
            ),
            now = fixedNow,
            formatTrackCount = formatSpanishTracks,
        )

        assertEquals(2, afterDeleteEmpty.size)
        assertEquals(TopPickKind.FAVORITES_MIX, afterDeleteEmpty[0].kind)
        assertEquals("New Music Daily", afterDeleteEmpty[1].title)
    }

    @Test
    fun `stale pre-98 cached TopPick is immediately repaired on cold start before remote playlists finish loading`() {
        val staleCached = listOf(
            TopPick(
                kind = TopPickKind.EDITORIAL_PLAYLIST,
                title = "R&B Now",
                subtitle = "Kevin Pesantes • 50 songs",
                images = listOf("https://yt3.ggpht.com/stale-4-song-collage=w544-h544"),
                browseId = "VLPLrnbSaved001",
                isLibraryPlaylist = false, // legacy pre-#98 snapshot
            ),
        )
        val motion = mapOf(
            "PLrnbSaved001" to PlaylistMotionEntry(
                coverUrl = "https://is1-ssl.mzstatic.com/image/thumb/rnb/600x600bb.jpg",
                applePlaylistId = "pl.b7ae3e0a28e84c5c96c4284b6a6c70af",
                author = "Apple Music R&B",
            ),
        )

        val repaired = FeaturedLibraryPlaylistResolver.reconcileTopPicks(
            currentPicks = staleCached,
            snapshot = LibraryFeaturedSnapshot(
                remotePlaylists = emptyList(),
                localPlaylists = emptyList(),
                motionEntries = motion,
                customCovers = emptyMap(),
                remotePlaylistsLoaded = false,
                listenerDisplayName = "Kevin Pesantes",
            ),
            now = fixedNow,
            formatTrackCount = formatSpanishTracks,
        )

        assertEquals(1, repaired.size)
        assertTrue(repaired[0].isLibraryPlaylist)
        assertEquals("Apple Music R&B · 50 pistas", repaired[0].subtitle)
        assertEquals(
            listOf("https://is1-ssl.mzstatic.com/image/thumb/rnb/600x600bb.jpg"),
            repaired[0].images,
        )
    }

    @Test
    fun `system lists and duplicates of catalog editorial cards are excluded`() {
        val liked = UserPlaylist("LM", "Liked Music", "Auto playlist • 100 songs", "https://example.com/lm.jpg")
        val episodes = UserPlaylist("SE", "New Episodes", "Auto playlist • 5 songs", "https://example.com/se.jpg")
        val rnb = UserPlaylist("PLrnb01", "R&B Now", "Kevin Pesantes • 50 songs", "https://yt3.ggpht.com/collage")
        val own = UserPlaylist("PLown01", "Workout Mix", "Kevin Pesantes • 25 songs", "https://lh3.googleusercontent.com/own=w544-h544")

        val motion = mapOf(
            "PLrnb01" to PlaylistMotionEntry(
                coverUrl = "https://is1-ssl.mzstatic.com/image/thumb/rnb/600x600bb.jpg",
                applePlaylistId = "pl.b7ae3e0a28e84c5c96c4284b6a6c70af",
                author = "Apple Music R&B",
            ),
        )

        val candidates = FeaturedLibraryPlaylistResolver.resolveCandidates(
            snapshot = LibraryFeaturedSnapshot(
                remotePlaylists = listOf(liked, episodes, rnb, own),
                localPlaylists = emptyList(),
                motionEntries = motion,
                customCovers = emptyMap(),
                listenerDisplayName = "Kevin Pesantes",
            ),
            excludedCatalogKeys = setOf("pl.b7ae3e0a28e84c5c96c4284b6a6c70af", "r&b now"),
            formatTrackCount = formatSpanishTracks,
        )

        assertEquals(1, candidates.size)
        assertEquals("Workout Mix", candidates[0].title)
    }
}
