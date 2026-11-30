import { describe, expect, it } from 'vitest';
import {
  classifyShelf,
  organizeHomeShelves,
  isStationShelf,
  isExcludedShelf,
  CANONICAL_TITLES_ES,
} from './HomeShelves';
import type { MusicItem, Shelf, Track } from '@/data/music/types';

const mockItem = (id: string, title: string, kind: MusicItem['kind'] = 'song', subtitle = 'Artist Name'): MusicItem => ({
  id,
  title,
  kind,
  subtitle,
  artists: [{ name: 'Artist Name', id: null }],
  album: null,
  thumbnail: 'https://example.com/thumb.jpg',
  wide: false,
  durationSec: 180,
  explicit: false,
});

const mockTrack = (id: string, title: string): Track => ({
  videoId: id,
  title,
  artists: [{ name: 'Artist Name', id: null }],
  album: null,
  durationSec: 180,
  explicit: false,
  thumbnail: 'https://example.com/thumb.jpg',
  index: null,
  plays: null,
});

describe('HomeShelves logic and classification', () => {
  it('correctly classifies canonical shelves and ignores station shelves for music_videos', () => {
    // Listen again
    expect(classifyShelf({ title: 'Listen again', strapline: null, layout: 'tracks', items: [mockItem('1', 'S1')], seeAll: null })).toBe('listen_again');
    expect(classifyShelf({ title: 'Vuelve a escucharlo', strapline: null, layout: 'square', items: [mockItem('1', 'S1')], seeAll: null })).toBe('listen_again');

    // Programs / Podcasts
    expect(classifyShelf({ title: 'Programas para ti', strapline: null, layout: 'square', items: [mockItem('p1', 'Podcast 1', 'podcast')], seeAll: null })).toBe('programs');

    // Excluded shelves (e.g. De la comunidad)
    const communityShelf: Shelf = { title: 'De la comunidad', strapline: null, layout: 'square', items: [mockItem('c1', 'Community Playlist', 'playlist')], seeAll: null };
    expect(isExcludedShelf(communityShelf)).toBe(true);

    // Real Music videos shelf
    expect(classifyShelf({ title: 'Vídeos musicales nuevos', strapline: null, layout: 'video', items: [mockItem('3', 'Houdini', 'video')], seeAll: null })).toBe('music_videos');
    expect(classifyShelf({ title: 'New music videos', strapline: null, layout: 'video', items: [mockItem('3', 'Houdini', 'video')], seeAll: null })).toBe('music_videos');

    // Station shelf with EMISORA - MUST NOT BE CLASSIFIED AS MUSIC VIDEOS
    const stationShelf: Shelf = {
      title: 'Inicia una radio a partir de una canción',
      strapline: 'EMISORA',
      layout: 'video',
      items: [mockItem('st1', 'Joji - SOLARIS TOUR Station', 'unknown', 'Joji • 26 usuarios')],
      seeAll: null,
    };
    expect(isStationShelf(stationShelf)).toBe(true);
    expect(classifyShelf(stationShelf)).toBe(null);

    // Other canonical shelves
    expect(classifyShelf({ title: 'New albums & singles', strapline: null, layout: 'square', items: [mockItem('2', 'A1', 'album')], seeAll: null })).toBe('albums_singles');
    expect(classifyShelf({ title: 'Quick picks', strapline: null, layout: 'tracks', items: [mockItem('4', 'Q1')], seeAll: null })).toBe('quick_picks');
    expect(classifyShelf({ title: 'From your library', strapline: null, layout: 'square', items: [mockItem('5', 'P1', 'playlist')], seeAll: null })).toBe('from_library');
    expect(classifyShelf({ title: 'Fresh finds, old favorites', strapline: null, layout: 'square', items: [mockItem('6', 'F1')], seeAll: null })).toBe('discover_favorites');
    expect(classifyShelf({ title: 'Daily discover', strapline: null, layout: 'square', items: [mockItem('7', 'D1')], seeAll: null })).toBe('daily_discover');
    expect(classifyShelf({ title: 'Mixed for you', strapline: null, layout: 'square', items: [mockItem('8', 'M1', 'playlist')], seeAll: null })).toBe('custom_mixes');
  });

  it('orders the home shelves correctly and completely excludes De la comunidad', () => {
    const rawShelves: Shelf[] = [
      {
        title: 'Inicia una radio a partir de una canción',
        strapline: 'EMISORA',
        layout: 'video',
        items: [mockItem('st1', 'Joji Station', 'unknown', 'Joji • 26 usuarios')],
        seeAll: null,
      },
      { title: 'Vídeos musicales nuevos', strapline: null, layout: 'video', items: [mockItem('v1', 'Houdini', 'video')], seeAll: null },
      { title: 'De la comunidad', strapline: null, layout: 'square', items: [mockItem('c1', 'Intocable', 'playlist')], seeAll: null },
      { title: 'Programas para ti', strapline: null, layout: 'square', items: [mockItem('p1', 'Sin título', 'podcast')], seeAll: null },
      { title: 'Vuelve a escucharlo', strapline: 'KEVIN PESANTES', layout: 'square', items: [mockItem('r1', 'LEGACY')], seeAll: null },
      { title: 'New albums & singles', strapline: null, layout: 'square', items: [mockItem('a1', 'Album 1', 'album')], seeAll: null },
    ];

    const processed = organizeHomeShelves({
      shelves: rawShelves,
      userName: 'KEVIN PESANTES',
      isSpanish: true,
    });

    // Verify "De la comunidad" is NOT anywhere in the processed output
    expect(processed.some((p) => p.shelf.title.toLowerCase().includes('comunidad'))).toBe(false);

    // 1. Vuelve a escucharlo
    expect(processed[0].shelf.title).toBe('Vuelve a escucharlo');
    expect(processed[0].shelf.layout).toBe('square');
    expect(processed[0].subtitleOverride).toBe('KEVIN PESANTES');

    // 2. Programas para ti
    expect(processed[1].shelf.title).toBe('Programas para ti');
    expect(processed[1].shelf.layout).toBe('square');

    // 3. Vídeos musicales nuevos (NOT the station shelf!)
    expect(processed[2].shelf.title).toBe('Vídeos musicales nuevos');
    expect(processed[2].shelf.layout).toBe('video');
    expect(processed[2].shelf.items[0].id).toBe('v1');
    expect(processed[2].subtitleOverride).toBe(null);

    // 4. Álbumes y singles
    expect(processed[3].shelf.title).toBe('Álbumes y singles');

    // 5. The station shelf is preserved in remaining with its original title and EMISORA strapline!
    expect(processed[4].shelf.title).toBe('Inicia una radio a partir de una canción');
    expect(processed[4].shelf.strapline).toBe('EMISORA');
  });

  it('uses fallbacks for Vuelve a escuchar and De tu biblioteca when not present in feed', () => {
    const rawShelves: Shelf[] = [
      { title: 'New albums & singles', strapline: null, layout: 'square', items: [mockItem('2', 'Album 1', 'album')], seeAll: null },
    ];

    const recentTracks: Track[] = [mockTrack('r1', 'Recent Song 1')];
    const userPlaylists: MusicItem[] = [mockItem('p1', 'My Playlist 1', 'playlist')];

    const processed = organizeHomeShelves({
      shelves: rawShelves,
      recentTracks,
      userPlaylists,
      userName: 'Kevin Pesantes',
      isSpanish: true,
    });

    expect(processed[0].shelf.title).toBe('Vuelve a escuchar');
    expect(processed[0].shelf.layout).toBe('square');
    expect(processed[0].subtitleOverride).toBe('Kevin Pesantes');
    expect(processed[0].shelf.items[0].id).toBe('r1');

    expect(processed[1].shelf.title).toBe('Álbumes y singles');

    expect(processed[2].shelf.title).toBe('De tu biblioteca');
    expect(processed[2].shelf.items[0].id).toBe('p1');
  });
});
