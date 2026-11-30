import type { ArtistRef, MusicItem, Track } from '@/data/music/types';
import { fetchAlbum, fetchArtist, fetchPlaylist } from '@/data/music/api';
import type { QueueSource } from '@/playback/queue/timeline';
import { usePlayer } from '@/state/player';

/** A shelf or search item as a queue track. */
export function toTrack(item: Track | MusicItem, fallbackArtwork?: string | null): Track {
  if ('videoId' in item) return item.thumbnail || !fallbackArtwork ? item : { ...item, thumbnail: fallbackArtwork };
  return {
    videoId: item.id,
    title: item.title,
    artists: item.artists,
    album: item.album,
    durationSec: item.durationSec,
    explicit: item.explicit,
    thumbnail: item.thumbnail ?? fallbackArtwork ?? null,
    index: null,
    plays: null,
  };
}

/** One song on its own (Search, Home, a shelf): the queue is that song, then AutoPlay. */
export function playTrack(item: Track | MusicItem, fallbackArtwork?: string | null, source?: QueueSource) {
  const track = toTrack(item, fallbackArtwork);
  usePlayer.getState().playTrack(track, source ?? { title: track.title, type: 'other' });
}

/**
 * Plays any music item (song, video, album, playlist or artist) directly.
 * For collections (album/playlist/artist), loads the tracks and starts from track 0.
 */
export async function playMusicItem(item: MusicItem, fallbackArtwork?: string | null, source?: QueueSource) {
  if (item.kind === 'song' || item.kind === 'video') {
    playTrack(item, fallbackArtwork, source);
    return;
  }
  if (item.kind === 'album') {
    try {
      const album = await fetchAlbum(item.id);
      if (album.tracks.length > 0) {
        playList(album.tracks, 0, {
          source: source ?? { title: album.title, type: 'album', id: item.id },
          fallbackArtwork: album.thumbnail ?? item.thumbnail,
        });
        return;
      }
    } catch {
      // Fall through to playTrack
    }
    playTrack(item, fallbackArtwork, source);
    return;
  }
  if (item.kind === 'playlist') {
    try {
      const { page } = await fetchPlaylist(item.id);
      if (page.tracks.length > 0) {
        playList(page.tracks, 0, {
          source: source ?? { title: page.title, type: 'playlist', id: item.id },
          fallbackArtwork: page.thumbnail ?? item.thumbnail,
        });
        return;
      }
    } catch {
      // Fall through to playTrack
    }
    playTrack(item, fallbackArtwork, source);
    return;
  }
  if (item.kind === 'artist') {
    try {
      const artist = await fetchArtist(item.id);
      if (artist.topSongs.length > 0) {
        playList(artist.topSongs, 0, {
          source: source ?? { title: artist.name, type: 'artist', id: item.id },
          fallbackArtwork: artist.heroImage ?? item.thumbnail,
        });
        return;
      }
    } catch {
      // Fall through to playTrack
    }
    playTrack(item, fallbackArtwork, source);
    return;
  }
  playTrack(item, fallbackArtwork, source);
}

export interface ListContext {
  source: QueueSource;
  /** Album artwork, for tracks that have none of their own. */
  fallbackArtwork?: string | null | undefined;
  /** The album's artists, for tracks credited to nobody. */
  fallbackArtists?: ArtistRef[] | undefined;
}

function prepared(tracks: Track[], { fallbackArtwork, fallbackArtists }: ListContext): Track[] {
  return tracks.map((t) => {
    const withArt = toTrack(t, fallbackArtwork);
    return withArt.artists.length || !fallbackArtists ? withArt : { ...withArt, artists: fallbackArtists };
  });
}

/** An album, playlist or list of songs, from [startIndex]: the list becomes the queue's context. */
export function playList(tracks: Track[], startIndex: number, context: ListContext) {
  usePlayer.getState().playTracks(prepared(tracks, context), startIndex, context.source);
}

/** The header's Shuffle: shuffle on, and the list from a random track. */
export function shuffleList(tracks: Track[], context: ListContext) {
  if (!tracks.length) return;
  const player = usePlayer.getState();
  if (!player.shuffle) player.toggleShuffle();
  player.playTracks(prepared(tracks, context), Math.floor(Math.random() * tracks.length), context.source);
}
