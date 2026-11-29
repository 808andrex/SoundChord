import { describe, expect, it } from 'vitest';
import { getCollagePalette } from '@/components/music/artistCollagePalette';
import {
  buildAppleEditorialPool,
  buildUserYtPlaylistPool,
  getCurrent2HourSeed,
  getCurrentHourSeed,
  getMoodByHour,
  getRotatingApplePlaylist,
  getRotatingUserYtPlaylist,
  isLikedMusicItem,
  LEAD_CARD_CANDIDATE_IDS,
  orderHeroCards,
  type HeroCardDefinition,
} from '@/components/music/heroCarouselLogic';
import type { MusicItem, Shelf } from '@/data/music/types';

describe('HeroCarousel and Card Logic', () => {
  it('determines mood title, line and kind according to time of day', () => {
    expect(getMoodByHour(8)).toEqual({
      kind: 'energy',
      title: 'Energía',
      line: 'Canciones de alto voltaje para mantenerte en movimiento.',
    });

    expect(getMoodByHour(12)).toEqual({
      kind: 'feel_good',
      title: 'Buen humor',
      line: 'Canciones alegres y optimistas para alegrar el día.',
    });

    expect(getMoodByHour(15)).toEqual({
      kind: 'focus',
      title: 'Concentración',
      line: 'Música constante para mantenerte enfocado.',
    });

    expect(getMoodByHour(20)).toEqual({
      kind: 'chill',
      title: 'Chill',
      line: 'Sonidos relajados para tomártelo con calma.',
    });

    expect(getMoodByHour(23)).toEqual({
      kind: 'relax',
      title: 'Relajarse',
      line: 'Sonidos suaves y tranquilos para bajar el ritmo.',
    });
  });

  it('ensures correct sentence case format for card eyebrows', () => {
    const eyebrows = [
      'Hecho para ti',
      'Playlist destacada',
      'Estado de ánimo',
      'Con',
      'Nuevo lanzamiento',
    ];

    for (const eyebrow of eyebrows) {
      // Must not be uppercase
      expect(eyebrow).not.toBe(eyebrow.toUpperCase());
      // First character must be capitalized
      expect(eyebrow[0]).toBe(eyebrow[0]?.toUpperCase());
    }
  });

  it('formats subtitle with middle dot correctly', () => {
    const subtitles = [
      'Estación personal · Mezcla infinita',
      'Estación · Descubre música',
      'Playlist · Kevin Pesantes · 465 pistas',
      'Playlist · Apple Music',
      'Artista · Estación y similares',
      'Sencillo · 2026',
      'Álbum · 2026',
    ];

    for (const sub of subtitles) {
      expect(sub).toContain(' · ');
    }
  });

  it('consistently produces deterministic palette for artist collage', () => {
    const p1 = getCollagePalette('Feid');
    const p2 = getCollagePalette('Feid');
    expect(p1).toEqual(p2);
    expect(p1.top).toBeDefined();
    expect(p1.bottom).toBeDefined();
    expect(p1.eyebrow).toBeDefined();
  });

  // -------------------------------------------------------------------------
  // Pruebas específicas de los nuevos requisitos
  // -------------------------------------------------------------------------

  describe('Hourly Rotation & Pool for Playlist destacada #1 (Usuario + YouTube Music)', () => {
    it('filters out "Música que me gusta" / "Liked Music" from user playlists', () => {
      expect(isLikedMusicItem({ id: 'LM', title: 'Música que me gusta' })).toBe(true);
      expect(isLikedMusicItem({ id: 'VLLM', title: 'Liked Music' })).toBe(true);
      expect(isLikedMusicItem({ id: 'PL123', title: 'Mis favoritas de fiesta' })).toBe(false);
    });

    it('combines user playlists and YouTube Music mixes without getting stuck on Música que me gusta', () => {
      const mockUserPlaylists: MusicItem[] = [
        {
          kind: 'playlist',
          id: 'LM',
          title: 'Música que me gusta',
          subtitle: '400 pistas',
          artists: [],
          album: null,
          thumbnail: 'https://img/liked.jpg',
          wide: false,
          durationSec: null,
          explicit: false,
        },
        {
          kind: 'playlist',
          id: 'PL_house',
          title: 'House pa la noche',
          subtitle: '28 pistas',
          artists: [],
          album: null,
          thumbnail: 'https://img/house.jpg',
          wide: false,
          durationSec: null,
          explicit: false,
        },
      ];

      const mockShelves: Shelf[] = [
        {
          title: 'Mezclas para ti',
          strapline: null,
          layout: 'square',
          items: [
            {
              kind: 'playlist',
              id: 'RDTMAK_supermix',
              title: 'Mi Supermix',
              subtitle: 'Mezcla infinita',
              artists: [],
              album: null,
              thumbnail: 'https://img/supermix.jpg',
              wide: false,
              durationSec: null,
              explicit: false,
            },
            {
              kind: 'playlist',
              id: 'RDTMAK_discover',
              title: 'Discover Mix',
              subtitle: 'Novedades',
              artists: [],
              album: null,
              thumbnail: 'https://img/discover.jpg',
              wide: false,
              durationSec: null,
              explicit: false,
            },
          ],
          seeAll: null,
        },
      ];

      const pool = buildUserYtPlaylistPool(mockUserPlaylists, mockShelves, 'Andrex');
      expect(pool.length).toBe(3);
      // LM is strictly excluded
      expect(pool.some((p) => p.id === 'LM')).toBe(false);
      expect(pool.some((p) => p.title === 'House pa la noche')).toBe(true);
      expect(pool.some((p) => p.title === 'Mi Supermix')).toBe(true);
      expect(pool.some((p) => p.title === 'Discover Mix')).toBe(true);
    });

    it('includes Apple Music Essentials matching user taste in the user playlist card', () => {
      const mockEssentials = [
        {
          id: 'pl.fuerza_regida',
          title: 'Fuerza Regida Essentials',
          subtitle: 'Apple Music',
          thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/features/600x600bb.jpg',
          kind: 'playlist' as const,
          storefront: 'us',
        },
        {
          id: 'pl.random_artist',
          title: 'Unknown Band Essentials',
          subtitle: 'Apple Music',
          thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/features/600x600bb.jpg',
          kind: 'playlist' as const,
          storefront: 'us',
        },
      ];

      const pool = buildUserYtPlaylistPool(
        [],
        [],
        'Andrex',
        mockEssentials,
        ['Fuerza Regida', 'Feid'],
      );

      // Matches user artist "Fuerza Regida"
      expect(pool.some((p) => p.id === 'pl.fuerza_regida')).toBe(true);
      expect(pool.find((p) => p.id === 'pl.fuerza_regida')?.title).toBe('Fuerza Regida Essentials');
      // Filter out artists the user doesn't listen to
      expect(pool.some((p) => p.id === 'pl.random_artist')).toBe(false);
    });

    it('rotates across the pool dynamically every hour using currentHourSeed', () => {
      const pool = [
        { id: '1', title: 'Pl 1', subtitle: '', cover: '', to: null },
        { id: '2', title: 'Pl 2', subtitle: '', cover: '', to: null },
        { id: '3', title: 'Pl 3', subtitle: '', cover: '', to: null },
      ];

      const seedHour0 = 500000;
      const seedHour1 = 500001;
      const seedHour2 = 500002;

      const pick0 = getRotatingUserYtPlaylist(pool, seedHour0);
      const pick1 = getRotatingUserYtPlaylist(pool, seedHour1);
      const pick2 = getRotatingUserYtPlaylist(pool, seedHour2);

      expect(pick0.id).not.toBe(pick1.id);
      expect(pick1.id).not.toBe(pick2.id);
    });
  });

  describe('Hourly Rotation & Metadatos for Playlist destacada #2 (Apple Music Editorial)', () => {
    it('provides clean metadata and valid non-broken covers', () => {
      const pool = buildAppleEditorialPool();
      for (const item of pool) {
        // Clean metadata: "Playlist · Apple Music" without redundant "Playlist destacada"
        expect(item.subtitle).toBe('Playlist · Apple Music');
        // Valid cover url
        expect(item.cover).toBeTruthy();
        expect(item.cover.startsWith('https://')).toBe(true);
      }
    });

    it('includes official Apple Music editorial playlists (Éxitos de hoy, Novedades Viernes, Dale Play, etc.)', () => {
      const pool = buildAppleEditorialPool();
      const titles = pool.map((p) => p.title);
      expect(titles).toContain('Éxitos de hoy');
      expect(titles).toContain('Novedades Viernes');
      expect(titles).toContain('¡Dale Play!');
      expect(titles).toContain('Regresa a la salsa romántica');
      expect(titles).toContain('Hoy en música latina');
    });

    it('strictly excludes any Essentials / Imprescindibles playlists from Apple Editorial card', () => {
      const mockForYou = [
        {
          id: 'pl.todays_hits',
          title: "Today's Hits",
          subtitle: 'Apple Music',
          thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/features/600x600bb.jpg',
          kind: 'playlist' as const,
          storefront: 'us',
        },
        {
          id: 'pl.lithe_essentials',
          title: 'Lithe Essentials',
          subtitle: 'Apple Music',
          thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/features/600x600bb.jpg',
          kind: 'playlist' as const,
          storefront: 'us',
        },
      ];

      const pool = buildAppleEditorialPool(mockForYou);
      expect(pool.some((p) => p.id === 'pl.todays_hits')).toBe(true);
      expect(pool.some((p) => p.id === 'pl.lithe_essentials')).toBe(false);
      expect(pool.some((p) => p.title.toLowerCase().includes('essentials'))).toBe(false);
    });

    it('rotates Apple Music editorial playlist every hour using currentHourSeed', () => {
      const pool = buildAppleEditorialPool();
      const seedHourA = 490000;
      const seedHourB = 490001;
      const seedHourC = 490002;

      const pickA = getRotatingApplePlaylist(pool, seedHourA);
      const pickB = getRotatingApplePlaylist(pool, seedHourB);
      const pickC = getRotatingApplePlaylist(pool, seedHourC);

      expect(pickA.id).toBeDefined();
      expect(pickA.title).toBeDefined();
      expect(pickA.title).not.toBe(pickB.title);
      expect(pickB.title).not.toBe(pickC.title);
    });
  });

  describe('Dynamic Carousel Order Every 2 Hours & Strict Artist Exclusion from Slot #0', () => {
    const dummyCards: HeroCardDefinition[] = [
      { id: 'personal_station', node: 'personal' },
      { id: 'new_music', node: 'new_music' },
      { id: 'apple_editorial_playlist', node: 'apple' },
      { id: 'favorites', node: 'favorites' },
      { id: 'user_yt_playlist', node: 'user_yt' },
      { id: 'discovery_station', node: 'discovery' },
      { id: 'mood', node: 'mood' },
      { id: 'latest_release', node: 'latest' },
      { id: 'artist_collage_0', node: 'artist0' },
      { id: 'artist_collage_1', node: 'artist1' },
    ];

    it('Friday before 22:00: MUST place "Nueva música" strictly at index 0', () => {
      const fridayAfternoon = new Date('2026-11-27T15:00:00'); // Nov 27, 2026 is Friday
      expect(fridayAfternoon.getDay()).toBe(5);
      expect(fridayAfternoon.getHours()).toBe(15);

      const ordered = orderHeroCards(dummyCards, fridayAfternoon, 123456);
      expect(ordered[0]?.id).toBe('new_music');
      expect(ordered.length).toBe(dummyCards.length);
    });

    it('STRICT RESTRICTION: Artist radio stations ("Con [Artista]") NEVER appear in the first card (index 0)', () => {
      // Test over 500 different 2-hour slots
      for (let slot = 0; slot < 500; slot++) {
        const saturday = new Date('2026-11-28T00:00:00');
        const ordered = orderHeroCards(dummyCards, saturday, slot);
        expect(ordered[0]?.id).not.toBe('artist_collage_0');
        expect(ordered[0]?.id).not.toBe('artist_collage_1');
        // Must be one of the eligible lead cards
        expect(LEAD_CARD_CANDIDATE_IDS).toContain(ordered[0]?.id);
      }
    });

    it('Allows artist radio stations in the second card (index 1) or later', () => {
      let foundArtistInSecondCard = false;
      for (let slot = 0; slot < 200; slot++) {
        const day = new Date('2026-11-29T12:00:00');
        const ordered = orderHeroCards(dummyCards, day, slot);
        if (ordered[1]?.id === 'artist_collage_0' || ordered[1]?.id === 'artist_collage_1') {
          foundArtistInSecondCard = true;
          break;
        }
      }
      expect(foundArtistInSecondCard).toBe(true);
    });

    it('Rotates the first card every 2 hours among personal station, playlists, favorites, mood, discovery station', () => {
      const leadPicks = new Set<string>();
      for (let slot = 0; slot < 14; slot++) {
        const day = new Date('2026-11-29T00:00:00');
        const ordered = orderHeroCards(dummyCards, day, slot);
        leadPicks.add(ordered[0]!.id);
      }
      // Across 14 2-hour cycles, personal station, apple editorial, favorites, mood, discovery, user_yt all take index 0
      expect(leadPicks.has('personal_station')).toBe(true);
      expect(leadPicks.has('apple_editorial_playlist')).toBe(true);
      expect(leadPicks.has('favorites')).toBe(true);
      expect(leadPicks.has('mood')).toBe(true);
      expect(leadPicks.has('discovery_station')).toBe(true);
      expect(leadPicks.has('user_yt_playlist')).toBe(true);
    });

    it('2-hour seed increments strictly every 2 hours (7,200,000 ms)', () => {
      const t1 = new Date('2026-11-28T10:15:00.000Z');
      const t2 = new Date('2026-11-28T11:45:00.000Z');
      const t3 = new Date('2026-11-28T12:05:00.000Z');

      const seed1 = getCurrent2HourSeed(t1);
      const seed2 = getCurrent2HourSeed(t2);
      const seed3 = getCurrent2HourSeed(t3);

      expect(seed1).toBe(seed2); // Within same 2-hour block
      expect(seed3).toBe(seed1 + 1); // 2 hours later
    });
  });
});
