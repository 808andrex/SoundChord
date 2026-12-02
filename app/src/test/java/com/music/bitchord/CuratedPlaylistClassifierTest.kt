package com.music.bitchord

import com.music.bitchord.data.CuratedPlaylistClassifier
import com.music.bitchord.data.CuratedPlaylistKind
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.canvas.PlaylistMotionEntry
import com.music.bitchord.data.model.UserPlaylist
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

    // ---- Add-to-Playlist Picker Filtering (Ticket #95) ----------------------

    @Test
    fun `filterEditableUserPlaylists excludes Apple Music editorial playlists`() {
        val motion = mapOf(
            "PLytSavedRnbBest" to PlaylistMotionEntry(
                applePlaylistId = "pl.rnb_best_2026",
                storefront = "us",
                author = "Apple Music R&B",
            ),
            "PLytSavedRnbNow" to PlaylistMotionEntry(
                applePlaylistId = "pl.rnb_now",
                storefront = "us",
                author = "Apple Music R&B",
            ),
        )
        val input = listOf(
            UserPlaylist("PLytSavedRnbBest", "R&B Now: Best of 2026", "50 canciones", null),
            UserPlaylist("PLytSavedRnbNow", "R&B Now", "50 canciones", null),
            UserPlaylist("am_editorial_top", "Top Editorial", "", null),
            UserPlaylist("apple_hits_2026", "Hits 2026", "", null),
            UserPlaylist("pl.f4d106fed2bd41149aaacabb233eb5eb", "INDIE + CHILL", "", null),
            UserPlaylist("PLcuratorSubtitleOnly", "Pop Rising", "Apple Music Pop • 50 canciones", null),
            UserPlaylist("PLuserOwn001", "Mi lista R&B", "Andrés • 18 canciones", null),
        )

        val result = CuratedPlaylistClassifier.filterEditableUserPlaylists(
            playlists = input,
            localPlaylists = emptyList(),
            motionEntries = motion,
            ownedPlaylists = emptyMap(),
        )

        assertEquals(listOf("PLuserOwn001"), result.map { it.playlistId })
    }

    @Test
    fun `filterEditableUserPlaylists excludes annual Replay playlists`() {
        val localReplay = LocalPlaylist(
            id = "replay_year_2026",
            title = "Replay ’26",
            songs = emptyList(),
            author = "SoundChord",
        )
        val input = listOf(
            UserPlaylist("replay_year_2026", "Replay ’26", "50 canciones", null),
            UserPlaylist("local:playlist:replay_year_2026", "Replay ’26", "SoundChord • 50 canciones", null),
            UserPlaylist("replay_2025", "Replay ’25", "SoundChord • 50 canciones", null),
            UserPlaylist("PLuserOwn002", "Gym 2026", "Andrés • 24 canciones", null),
        )

        val result = CuratedPlaylistClassifier.filterEditableUserPlaylists(
            playlists = input,
            localPlaylists = listOf(localReplay),
            motionEntries = emptyMap(),
            ownedPlaylists = emptyMap(),
        )

        assertEquals(listOf("PLuserOwn002"), result.map { it.playlistId })
    }

    @Test
    fun `filterEditableUserPlaylists excludes automatic, system, and non-owned playlists`() {
        val input = listOf(
            UserPlaylist("LM", "Música que me gusta", "Lista automática", null),
            UserPlaylist("VLLM", "Liked Music", "Auto playlist", null),
            UserPlaylist("SE", "Nuevos episodios", "Lista automática", null),
            UserPlaylist("PLweirdEpisodesId", "Nuevos episodios", "12 episodios", null),
            UserPlaylist(OfflinePlaylists.LIKED_ID, "Música que me gusta", "15 canciones", null),
            UserPlaylist("${OfflinePlaylists.PREFIX}${OfflinePlaylists.LIKED_ID}", "Liked songs", "15 canciones", null),
            UserPlaylist("RDCLAK5uy_mix01", "Supermix", "YouTube Music", null),
            UserPlaylist("PLytCurated01", "Top 50 Global", "YouTube Music • 50 canciones", null),
            UserPlaylist("PLotherUser99", "Lo-Fi Beats", "Lofi Girl • 100 canciones", null),
            UserPlaylist("PLuserOwn001", "Favoritas noche", "Andrés • 30 canciones", null),
            UserPlaylist("a1b2c3d4-e5f6-7890-abcd-ef1234567890", "Offline viaje", "12 canciones", null),
        )

        val result = CuratedPlaylistClassifier.filterEditableUserPlaylists(
            playlists = input,
            localPlaylists = emptyList(),
            motionEntries = emptyMap(),
            ownedPlaylists = mapOf(
                "VLPLotherUser99" to false,
                "VLPLuserOwn001" to true,
            ),
        )

        assertEquals(
            listOf("PLuserOwn001", "a1b2c3d4-e5f6-7890-abcd-ef1234567890"),
            result.map { it.playlistId },
        )
    }

    @Test
    fun `normalizePlaylistKey strips VL combined with local prefixes`() {
        assertEquals("replay_year_2026", CuratedPlaylistClassifier.normalizePlaylistKey("VLlocal:playlist:replay_year_2026"))
        assertEquals("liked", CuratedPlaylistClassifier.normalizePlaylistKey("VLlocal:offline:liked"))
        assertEquals("PLuser123", CuratedPlaylistClassifier.normalizePlaylistKey("local:playlist:VLPLuser123"))
        assertTrue(CuratedPlaylistClassifier.isAppleEditorialId("VLapple:playlist:us:pl.12345"))
    }
}
