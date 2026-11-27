// @vitest-environment happy-dom
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AppleMusicService } from './AppleMusicService';
import {
  extractTopArtists,
  FALLBACK_ESSENTIAL_ARTISTS,
  fetchHomeEditorial,
  getDailyCachedEditorial,
  HOME_EDITORIAL_CACHE_KEY,
  setDailyCachedEditorial,
} from './homeEditorial';
import { toEditorialShelf } from './queries';
import type { AppleMusicEditorialItem } from './types';

describe('Home Editorial & Personalization', () => {
  beforeEach(() => {
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.clear();
    }
    vi.restoreAllMocks();
  });

  describe('extractTopArtists', () => {
    it('ranks artists by frequency in history', () => {
      const history = ['Feid', 'Bad Bunny', 'Feid', 'Rosalía', 'Feid', 'Bad Bunny'];
      const top = extractTopArtists(history, 3);
      expect(top[0]).toBe('Feid');
      expect(top[1]).toBe('Bad Bunny');
      expect(top[2]).toBe('Rosalía');
      expect(top.length).toBe(3);
    });

    it('falls back to default essentials artists when history is empty', () => {
      const top = extractTopArtists([], 4);
      expect(top.length).toBe(4);
      expect(FALLBACK_ESSENTIAL_ARTISTS).toContain(top[0]);
    });

    it('supplements short history with unique fallback artists without duplicates', () => {
      const history = ['Daft Punk'];
      const top = extractTopArtists(history, 4);
      expect(top[0]).toBe('Daft Punk');
      expect(top.length).toBe(4);
      const unique = new Set(top.map((a) => a.toLowerCase()));
      expect(unique.size).toBe(4);
    });
  });

  describe('Daily localStorage Cache', () => {
    const mockItem: AppleMusicEditorialItem = {
      id: 'pl.test1234',
      title: 'Bad Bunny: Imprescindibles',
      subtitle: 'Apple Music',
      thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/Features/600x600jpg.jpg',
      kind: 'playlist',
      storefront: 'us',
    };

    it('saves and reads valid daily cache', () => {
      setDailyCachedEditorial([mockItem], [mockItem]);
      const cached = getDailyCachedEditorial();
      expect(cached).not.toBeNull();
      expect(cached?.essentials).toHaveLength(1);
      expect(cached?.essentials[0]?.id).toBe('pl.test1234');
      expect(cached?.forYou).toHaveLength(1);
    });

    it('invalidates cache from previous date', () => {
      const expiredData = {
        date: '2020-01-01',
        timestamp: Date.now() - 48 * 3600_000,
        essentials: [mockItem],
        forYou: [mockItem],
      };
      window.localStorage.setItem(HOME_EDITORIAL_CACHE_KEY, JSON.stringify(expiredData));
      expect(getDailyCachedEditorial()).toBeNull();
    });

    it('invalidates cache with timestamp older than 24h even if date string matched', () => {
      const oldTimestamp = {
        date: new Date().toISOString().slice(0, 10),
        timestamp: Date.now() - 25 * 3600_000,
        essentials: [mockItem],
        forYou: [mockItem],
      };
      window.localStorage.setItem(HOME_EDITORIAL_CACHE_KEY, JSON.stringify(oldTimestamp));
      expect(getDailyCachedEditorial()).toBeNull();
    });

    it('handles malformed localStorage data gracefully', () => {
      window.localStorage.setItem(HOME_EDITORIAL_CACHE_KEY, '{invalidJson');
      expect(getDailyCachedEditorial()).toBeNull();
    });
  });

  describe('fetchHomeEditorial', () => {
    it('returns cached data immediately if available', async () => {
      const mockItem: AppleMusicEditorialItem = {
        id: 'pl.cached1',
        title: 'Cached Essentials',
        subtitle: 'Apple Music',
        thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/Features/600x600jpg.jpg',
        kind: 'playlist',
        storefront: 'us',
      };
      setDailyCachedEditorial([mockItem], []);

      const searchSpy = vi.spyOn(AppleMusicService, 'searchPlaylists');
      const result = await fetchHomeEditorial(['Taylor Swift']);

      expect(searchSpy).not.toHaveBeenCalled();
      expect(result.essentials[0]?.id).toBe('pl.cached1');
    });

    it('fetches essentials for artists and excludes invalid artwork', async () => {
      const validItem: AppleMusicEditorialItem = {
        id: 'pl.valid1',
        title: 'Feid Essentials',
        subtitle: 'Apple Music',
        thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/Features/600x600jpg.jpg',
        kind: 'playlist',
        storefront: 'us',
      };
      const invalidItem: AppleMusicEditorialItem = {
        id: 'pl.invalid1',
        title: 'Broken Cover',
        subtitle: 'Apple Music',
        thumbnailUrl: 'https://example.com/unresolved/{w}x{h}.jpg',
        kind: 'playlist',
        storefront: 'us',
      };

      vi.spyOn(AppleMusicService, 'searchPlaylists').mockImplementation(async (query) => {
        if (query.includes('Feid')) return [validItem, invalidItem];
        return [];
      });
      vi.spyOn(AppleMusicService, 'getEditorialFeed').mockResolvedValue({
        heroItems: [],
        newSongs: [],
        updatedPlaylists: [],
        dailyTop100: [],
        cityCharts: [],
        djMixes: [],
        comingSoon: [],
        trendingSongs: [],
        momentSongs: [],
        decadeHits: [],
        roadTrip: [],
        timestamp: Date.now(),
      });

      const result = await fetchHomeEditorial(['Feid']);
      expect(result.essentials.some((e) => e.id === 'pl.valid1')).toBe(true);
      expect(result.essentials.some((e) => e.id === 'pl.invalid1')).toBe(false);
      expect(result.essentials.find((e) => e.id === 'pl.valid1')?.badge).toBe('ESSENTIALS');
    });
  });

  describe('toEditorialShelf', () => {
    it('creates a square layout Shelf and discards broken artwork (zero grey cards)', () => {
      const items: AppleMusicEditorialItem[] = [
        {
          id: 'pl.1',
          title: 'Valid 1',
          subtitle: 'Apple Music',
          thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/Features/600x600jpg.jpg',
          kind: 'playlist',
          storefront: 'us',
        },
        {
          id: 'pl.2',
          title: 'Invalid 2',
          subtitle: 'Apple Music',
          thumbnailUrl: '',
          kind: 'playlist',
          storefront: 'us',
        },
      ];

      const shelf = toEditorialShelf('Imprescindibles', items, 'ESSENTIALS');
      expect(shelf).not.toBeNull();
      expect(shelf?.layout).toBe('square');
      expect(shelf?.title).toBe('Imprescindibles');
      expect(shelf?.items).toHaveLength(1);
      expect(shelf?.items[0]?.id).toBe('pl.1');
      expect(shelf?.items[0]?.isEditorial).toBe(true);
      expect(shelf?.items[0]?.badge).toBe('ESSENTIALS');
    });

    it('returns null if no items have valid artwork', () => {
      const items: AppleMusicEditorialItem[] = [
        {
          id: 'pl.broken',
          title: 'Broken',
          subtitle: 'Apple Music',
          thumbnailUrl: null,
          kind: 'playlist',
          storefront: 'us',
        },
      ];
      expect(toEditorialShelf('Test', items)).toBeNull();
    });
  });
});
