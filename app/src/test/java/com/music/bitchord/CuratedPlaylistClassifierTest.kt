package com.music.bitchord

import com.music.bitchord.data.CuratedPlaylistClassifier
import com.music.bitchord.data.CuratedPlaylistKind
import com.music.bitchord.data.canvas.PlaylistMotionEntry
import com.music.bitchord.data.spotify.LocalPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CuratedPlaylistClassifierTest {

    // ---- Replay Annual (`Replay ’26` / `ReplayYear`) ------------------------

    @Test
    fun `canonical replay year browseId is classified as REPLAY_ANNUAL`() {
        val kind = CuratedPlaylistClassifier.classify(
            browseId = "local:playlist:replay_year_2026",
            title = "Replay ’26",
            subtitle = "SoundChord • 50 canciones",
            localPlaylists = emptyList(),
            motionEntries = emptyMap(),
        )
        assertEquals(CuratedPlaylistKind.REPLAY_ANNUAL, kind)
        assertTrue(CuratedPlaylistClassifier.isCuratedNonEditable("local:playlist:replay_year_2026", localPlaylists = emptyList(), motionEntries = emptyMap()))
    }

    @Test
    fun `legacy replay id and SoundChord author in LocalPlaylistStore are classified as REPLAY_ANNUAL`() {
        val local = LocalPlaylist(
            id = "replay_2026",
            title = "Replay ’26",
            songs = emptyList(),
            author = "SoundChord",
        )
        val kind = CuratedPlaylistClassifier.classify(
            browseId = local.browseId,
            title = local.title,
            subtitle = "50 canciones",
            localPlaylists = listOf(local),
            motionEntries = emptyMap(),
        )
        assertEquals(CuratedPlaylistKind.REPLAY_ANNUAL, kind)
    }

    @Test
    fun `replay flag forces REPLAY_ANNUAL`() {
        val kind = CuratedPlaylistClassifier.classify(
            browseId = "custom_id",
            title = "My Mix",
            subtitle = "",
            localPlaylists = emptyList(),
            motionEntries = emptyMap(),
            isReplayFlag = true,
        )
        assertEquals(CuratedPlaylistKind.REPLAY_ANNUAL, kind)
    }

    @Test
    fun `user YouTube playlist named Replay 26 is NOT falsely classified as REPLAY_ANNUAL`() {
        val kind = CuratedPlaylistClassifier.classify(
            browseId = "VLPLuser123456",
            title = "Replay 26",
            subtitle = "Andrés • 20 canciones",
            localPlaylists = emptyList(),
            motionEntries = emptyMap(),
        )
        assertEquals(CuratedPlaylistKind.NONE, kind)
    }

    // ---- Apple Music Editorial Playlists ------------------------------------

    @Test
    fun `editorial Apple Music id prefixes are classified as APPLE_MUSIC_EDITORIAL`() {
        val ids = listOf(
            "apple:playlist:mx:pl.12345abc",
            "apple:pl.999",
            "am:pl.abcde",
            "am_editorial_top",
            "apple_hits_2026",
            "pl.f4d106fed2bd41149aaacabb233eb5eb",
        )
        for (id in ids) {
            assertEquals(
                "Expected APPLE_MUSIC_EDITORIAL for $id",
                CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL,
                CuratedPlaylistClassifier.classify(
                    browseId = id,
                    title = "Playlist",
                    subtitle = "",
                    localPlaylists = emptyList(),
                    motionEntries = emptyMap(),
                ),
            )
        }
    }

    @Test
    fun `saved YouTube-backed Apple Music playlist is detected via PlaylistMotionStore metadata`() {
        val motion = mapOf(
            "PLytSavedApple001" to PlaylistMotionEntry(
                applePlaylistId = "pl.f4d106fed2bd41149aaacabb233eb5eb",
                storefront = "es",
                author = "Apple Music Alternativa",
            ),
        )
        val kind = CuratedPlaylistClassifier.classify(
            browseId = "VLPLytSavedApple001",
            title = "INDIE + CHILL",
            subtitle = "50 canciones",
            localPlaylists = emptyList(),
            motionEntries = motion,
        )
        assertEquals(CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL, kind)
        assertEquals(
            "https://music.apple.com/es/playlist/pl.f4d106fed2bd41149aaacabb233eb5eb",
            CuratedPlaylistClassifier.resolveAppleShareUrl(
                browseId = "VLPLytSavedApple001",
                localPlaylists = emptyList(),
                motionEntries = motion,
            ),
        )
    }

    @Test
    fun `locally saved Apple Music playlist in LocalPlaylistStore is detected and shareable`() {
        val local = LocalPlaylist(
            id = "sp_local_abc-123",
            title = "¡Dale Play!",
            songs = emptyList(),
            applePlaylistId = "pl.2b0e6e332fdf4b7a91164da3162127b5",
            storefront = "co",
            author = "Apple Music Urbano Latino",
        )
        val kind = CuratedPlaylistClassifier.classify(
            browseId = local.browseId,
            title = local.title,
            subtitle = "Apple Music Urbano Latino • 50 canciones",
            localPlaylists = listOf(local),
            motionEntries = emptyMap(),
        )
        assertEquals(CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL, kind)
        assertEquals(
            "https://music.apple.com/co/playlist/pl.2b0e6e332fdf4b7a91164da3162127b5",
            CuratedPlaylistClassifier.resolveAppleShareUrl(
                browseId = local.browseId,
                localPlaylists = listOf(local),
                motionEntries = emptyMap(),
            ),
        )
    }

    @Test
    fun `Apple Music curator in subtitle is classified as APPLE_MUSIC_EDITORIAL`() {
        val kind = CuratedPlaylistClassifier.classify(
            browseId = "VLPLsomePlaylist",
            title = "Today's Hits",
            subtitle = "Apple Music Pop • 50 canciones",
            localPlaylists = emptyList(),
            motionEntries = emptyMap(),
        )
        assertEquals(CuratedPlaylistKind.APPLE_MUSIC_EDITORIAL, kind)
    }

    // ---- User's Own Playlists -----------------------------------------------

    @Test
    fun `user owned YouTube playlist remains NONE`() {
        val kind = CuratedPlaylistClassifier.classify(
            browseId = "VLPLmyOwnPlaylist999",
            title = "Mis favoritas",
            subtitle = "Andrés • 42 canciones",
            localPlaylists = emptyList(),
            motionEntries = emptyMap(),
        )
        assertEquals(CuratedPlaylistKind.NONE, kind)
        assertFalse(
            CuratedPlaylistClassifier.isCuratedNonEditable(
                browseId = "VLPLmyOwnPlaylist999",
                title = "Mis favoritas",
                subtitle = "Andrés • 42 canciones",
                localPlaylists = emptyList(),
                motionEntries = emptyMap(),
            ),
        )
        assertNull(
            CuratedPlaylistClassifier.resolveAppleShareUrl(
                browseId = "VLPLmyOwnPlaylist999",
                localPlaylists = emptyList(),
                motionEntries = emptyMap(),
            ),
        )
    }

    @Test
    fun `user local Spotify-imported playlist without Apple metadata remains NONE`() {
        val local = LocalPlaylist(
            id = "sp_local_user_001",
            title = "Roadtrip",
            songs = emptyList(),
            applePlaylistId = null,
            author = null,
        )
        val kind = CuratedPlaylistClassifier.classify(
            browseId = local.browseId,
            title = local.title,
            subtitle = "30 canciones",
            localPlaylists = listOf(local),
            motionEntries = emptyMap(),
        )
        assertEquals(CuratedPlaylistKind.NONE, kind)
    }
}
