/**
 * Apple Music Catalog & Editorial Client (TypeScript port of AppleMusicEditorialRepository
 * and AppleMusicPlaylistClient from SoundChord mobile).
 *
 * Implements:
 * - Editorial playlist searching and catalog lookups
 * - Playlist detail with metadata, curator, songs, and animated covers
 * - Dynamic storefronts (ec, mx, us, es, etc.)
 * - Daily Top 100 and City Charts
 * - Anti-CORS proxy integration with local dev & production fallbacks
 * - 2-hour persistent local cache with 0ms in-memory reads
 */

import { lyricsGet } from '@/lyrics/http';
import { buildCacheKey, getCached, setCached, DEFAULT_CACHE_TTL_MS } from './cache';
import type {
  AppleMusicEditorialFeed,
  AppleMusicEditorialItem,
  AppleMusicEditorialSong,
  AppleMusicPlaylist,
  AppleMusicTrack,
  EditorialItemKind,
} from './types';
import { appleWebToken, invalidateAppleToken } from './webToken';

const API_BASE = 'https://amp-api.music.apple.com/v1/catalog';
const USER_AGENT =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36';

const PLAYLIST_URL_REGEX = /^(?:https?:\/\/)?music\.apple\.com\/([a-z]{2})\/playlist\/(?:[^/?#]+\/)?([a-z0-9.-]+)/i;

const MOTION_KEYS = [
  'motionDetailSquare',
  'motionSquareVideo1x1',
  'motionArtworkSquare1x1',
  'motionDetailTall',
  'motionTallVideo3x4',
  'motionArtworkTall3x4',
  'motionArtistSquare1x1',
  'motionArtistFullscreen16x9',
  'motionArtistWide16x9',
  'motionArtworkWide16x9',
  'motionDetailWide',
  'motionDetailRaw',
];

// Simple concurrency semaphore (max 4 concurrent requests, matching mobile repository)
class Semaphore {
  private active = 0;
  private queue: (() => void)[] = [];

  constructor(private readonly max: number) {}

  async acquire(): Promise<void> {
    if (this.active < this.max) {
      this.active++;
      return;
    }
    return new Promise<void>((resolve) => {
      this.queue.push(() => {
        this.active++;
        resolve();
      });
    });
  }

  release(): void {
    this.active--;
    if (this.queue.length > 0) {
      const next = this.queue.shift();
      if (next) next();
    }
  }

  async run<T>(fn: () => Promise<T>): Promise<T> {
    await this.acquire();
    try {
      return await fn();
    } finally {
      this.release();
    }
  }
}

const apiSemaphore = new Semaphore(4);

let customStorefront: string | null = null;

export class AppleMusicService {
  /**
   * Returns current default storefront based on navigator.language or fallback to 'us'.
   */
  static defaultStorefront(): string {
    if (customStorefront) return customStorefront;
    if (typeof navigator === 'undefined') return 'us';
    const parts = (navigator.language || '').split('-');
    const country = (parts[1] || parts[0] || '').toLowerCase();
    return country.length === 2 ? country : 'us';
  }

  /**
   * Sets custom storefront preference (e.g. 'ec', 'mx', 'us', 'es').
   */
  static setStorefront(storefront: string): void {
    if (storefront && /^[a-z]{2}$/i.test(storefront)) {
      customStorefront = storefront.toLowerCase();
    }
  }

  /**
   * Formats raw Apple Music artwork template URL replacing {w}, {h}, {f}, {c}.
   */
  static formatAppleArtworkUrl(
    rawUrl: string | null | undefined,
    width = 600,
    height = 600,
    format = 'jpg',
  ): string | null {
    if (!rawUrl || !rawUrl.trim()) return null;
    const formatted = rawUrl
      .replace('{w}', String(width))
      .replace('{h}', String(height))
      .replace('{f}', format)
      .replace('{c}', '');

    if (formatted.startsWith('https://') && !formatted.includes('{') && !formatted.includes('}')) {
      return formatted;
    }
    if (rawUrl.startsWith('https://') && !rawUrl.includes('{') && !rawUrl.includes('}')) {
      return rawUrl;
    }
    return null;
  }

  /**
   * Validates artwork URL strictly to prevent grey/broken cards (Golden Rule: Zero Grey Cards).
   */
  static isValidArtworkUrl(url: string | null | undefined): boolean {
    if (!url || !url.trim()) return false;
    if (!url.startsWith('https://')) return false;
    if (url.includes('{') || url.includes('}')) return false;
    return true;
  }

  /**
   * Extracts animated artwork streams (HLS/video and preview frame) from editorialVideo attribute.
   */
  static extractMotionArtwork(editorialVideo: Record<string, unknown> | null | undefined): {
    videoUrl: string | null;
    previewUrl: string | null;
  } {
    if (!editorialVideo || typeof editorialVideo !== 'object') {
      return { videoUrl: null, previewUrl: null };
    }

    let videoUrl: string | null = null;
    let previewUrl: string | null = null;

    for (const key of MOTION_KEYS) {
      const entry = editorialVideo[key] as Record<string, unknown> | undefined;
      if (!entry || typeof entry !== 'object') continue;

      if (!videoUrl) {
        const v = entry.video || entry.videoUrl || entry.hlsUrl || entry.url;
        if (typeof v === 'string' && v.trim()) {
          videoUrl = v.trim();
        }
      }

      if (!previewUrl) {
        const preview = entry.previewFrame as Record<string, unknown> | undefined;
        const frameUrl = preview?.url;
        if (typeof frameUrl === 'string' && frameUrl.trim()) {
          const height = key.includes('Tall') || key.includes('3x4') ? '1440' : '1080';
          previewUrl = frameUrl.replace('{w}', '1080').replace('{h}', height);
        }
      }

      if (videoUrl && previewUrl) break;
    }

    return { videoUrl, previewUrl };
  }

  /**
   * Parses an Apple Music playlist URL or raw playlist ID.
   * Returns { storefront, playlistId } or null if invalid.
   */
  static parsePlaylistUrl(input: string): { storefront: string; playlistId: string } | null {
    const trimmed = (input || '').trim();
    if (!trimmed) return null;

    const match = trimmed.match(PLAYLIST_URL_REGEX);
    if (match && match[1] && match[2]) {
      return {
        storefront: match[1].toLowerCase(),
        playlistId: match[2],
      };
    }

    let clean = trimmed;
    if (clean.startsWith('apple:playlist:')) clean = clean.slice('apple:playlist:'.length);
    else if (clean.startsWith('apple:')) clean = clean.slice('apple:'.length);

    const colonIdx = clean.indexOf(':');
    if (colonIdx > 0 && clean.slice(colonIdx + 1).startsWith('pl.')) {
      return {
        storefront: clean.slice(0, colonIdx).toLowerCase(),
        playlistId: clean.slice(colonIdx + 1),
      };
    }

    // Direct playlist id (pl.xxx or pl.u-xxx)
    if (clean.startsWith('pl.') && clean.length >= 5) {
      return {
        storefront: this.defaultStorefront(),
        playlistId: clean,
      };
    }

    return null;
  }

  /**
   * Low-level executor for Apple Music catalog requests.
   * Resolves CORS by trying:
   * 1. Local/Vercel proxy: /api/apple/{path}
   * 2. Direct / Extension fallback via lyricsGet
   */
  private static async executeGet(
    path: string,
    bearer: string,
    attempt = 1,
  ): Promise<Record<string, unknown> | null> {
    return apiSemaphore.run(async () => {
      const cleanPath = path.replace(/^\/+/, '');
      const proxyUrl = `/api/apple/${cleanPath}`;
      const directUrl = `${API_BASE}/${cleanPath}`;

      // 1. Try proxy first (solves CORS in localhost dev & production serverless)
      if (typeof window !== 'undefined') {
        try {
          const res = await fetch(proxyUrl, {
            headers: {
              Authorization: `Bearer ${bearer}`,
              Accept: 'application/json',
            },
            signal: AbortSignal.timeout(10_000),
          });

          if (res.status === 401 && attempt === 1) {
            invalidateAppleToken();
            const freshToken = await appleWebToken();
            if (freshToken) return this.executeGet(path, freshToken, 2);
          }

          if (res.ok) {
            return (await res.json()) as Record<string, unknown>;
          }
        } catch {
          // Dev proxy failed or not reachable, try extension/direct fallback
        }
      }

      // 2. Fallback via lyricsGet (handles extension route if available)
      try {
        const body = await lyricsGet(directUrl, {
          route: 'extension',
          headers: {
            Authorization: `Bearer ${bearer}`,
            Origin: 'https://music.apple.com',
            Referer: 'https://music.apple.com/',
            'User-Agent': USER_AGENT,
          },
        });

        if (body) {
          return JSON.parse(body) as Record<string, unknown>;
        }
      } catch {
        // failed
      }

      return null;
    });
  }

  /**
   * Searches editorial playlists in Apple Music catalog.
   * Prioritizes official Apple Music curated playlists (Essentials, Imprescindibles, genres),
   * and excludes non-music audio commentary / video tracks.
   */
  static async searchPlaylists(
    query: string,
    limit = 12,
    storefront = this.defaultStorefront(),
  ): Promise<AppleMusicEditorialItem[]> {
    const cleanQuery = query.trim();
    if (!cleanQuery) return [];

    const cacheKey = buildCacheKey('editorial:search', storefront, `${cleanQuery}:${limit}`);
    const cached = getCached<AppleMusicEditorialItem[]>(cacheKey);
    if (cached && cached.length > 0) return cached;

    const token = await appleWebToken();
    if (!token) return [];

    const candidateStorefronts = [...new Set([storefront, 'us', 'mx', 'es', 'ec'])];
    let matchedItems: AppleMusicEditorialItem[] = [];

    for (const sf of candidateStorefronts) {
      const encoded = encodeURIComponent(cleanQuery);
      const path = `${sf}/search?term=${encoded}&types=playlists&limit=${limit}&extend=editorialArtwork,editorialVideo`;
      const data = await this.executeGet(path, token);

      if (data) {
        const parsed = this.parsePlaylistSearchResults(data, sf);
        if (parsed.length > 0) {
          matchedItems = parsed;
          break;
        }
      }
    }

    const prioritized = this.prioritizeEditorialPlaylists(matchedItems).slice(0, limit);
    if (prioritized.length > 0) {
      setCached(cacheKey, prioritized, DEFAULT_CACHE_TTL_MS);
    }
    return prioritized;
  }

  /**
   * Searches albums in Apple Music catalog.
   */
  static async searchAlbums(
    query: string,
    limit = 5,
    storefront = this.defaultStorefront(),
  ): Promise<AppleMusicEditorialItem[]> {
    const cleanQuery = query.trim();
    if (!cleanQuery) return [];
    const cacheKey = buildCacheKey('editorial:album-search', storefront, `${cleanQuery}:${limit}`);
    const cached = getCached<AppleMusicEditorialItem[]>(cacheKey);
    if (cached) return cached;

    const token = await appleWebToken();
    if (!token) return [];

    const encoded = encodeURIComponent(cleanQuery);
    const sfCandidates = [...new Set([storefront, 'us', 'mx', 'ec', 'es'])];

    for (const sf of sfCandidates) {
      const path = `${sf}/search?term=${encoded}&types=albums&limit=${limit}&extend=editorialArtwork,editorialVideo`;
      const data = await this.executeGet(path, token);
      const results = (data?.results as Record<string, any>) ?? {};
      const albumsObj = results.albums as Record<string, any> | undefined;
      if (albumsObj?.data) {
        const rawAlbums = (albumsObj.data as Record<string, unknown>[]) || [];
        const parsed: AppleMusicEditorialItem[] = [];
        for (const elem of rawAlbums) {
          const item = this.parseEditorialItem(elem, sf, 'album');
          if (item && this.isValidArtworkUrl(item.thumbnailUrl)) {
            parsed.push(item);
          }
        }
        if (parsed.length > 0) {
          setCached(cacheKey, parsed, DEFAULT_CACHE_TTL_MS);
          return parsed;
        }
      }
    }
    return [];
  }

  /**
   * Fetches full playlist metadata and all tracks from Apple Music AMP API.
   * Supports pagination through tracks.next.
   */
  static async fetchPlaylist(
    playlistIdOrUrl: string,
    storefront = this.defaultStorefront(),
  ): Promise<AppleMusicPlaylist> {
    const parsed = this.parsePlaylistUrl(playlistIdOrUrl);
    const resolvedId = parsed ? parsed.playlistId : playlistIdOrUrl.trim();
    const resolvedSf = parsed ? parsed.storefront : storefront;

    const cacheKey = buildCacheKey('editorial:playlist', resolvedSf, resolvedId);
    const cached = getCached<AppleMusicPlaylist>(cacheKey);
    if (cached && cached.tracks.length > 0) return cached;

    const token = await appleWebToken();
    if (!token) throw new Error('Could not obtain Apple Music authorization token');

    const candidateStorefronts = [...new Set([resolvedSf, 'us', 'mx', 'es', 'ec'])];
    let playlistJson: Record<string, unknown> | null = null;
    let finalSf = resolvedSf;

    for (const sf of candidateStorefronts) {
      const path = `${sf}/playlists/${resolvedId}?include=tracks&extend=editorialArtwork,editorialVideo`;
      const res = await this.executeGet(path, token);
      if (res && res.data) {
        playlistJson = res;
        finalSf = sf;
        break;
      }
    }

    if (!playlistJson || !Array.isArray(playlistJson.data) || !playlistJson.data[0]) {
      throw new Error(`Failed to load Apple Music playlist ${resolvedId}`);
    }

    const playlistObj = playlistJson.data[0] as Record<string, unknown>;
    const attributes = (playlistObj.attributes as Record<string, unknown>) || {};
    const name = String(attributes.name || 'Imported Apple Music Playlist').trim();

    // Clean HTML tags from description
    const editorialNotes = attributes.editorialNotes as Record<string, unknown> | undefined;
    const descriptionNotes = attributes.description as Record<string, unknown> | string | undefined;
    const rawDescription = String(
      editorialNotes?.standard ||
        editorialNotes?.short ||
        (typeof descriptionNotes === 'object'
          ? descriptionNotes?.standard || descriptionNotes?.short
          : descriptionNotes) ||
        '',
    );
    const cleanDescription = rawDescription.replace(/<[^>]+>/g, '').trim();

    const curator = String(attributes.curatorName || 'Apple Music').trim();

    // Artwork and Motion
    const rawArtwork = (attributes.artwork as Record<string, unknown>)?.url as string | undefined;
    const coverUrl = this.formatAppleArtworkUrl(rawArtwork, 1000, 1000, 'jpg');
    const editorialVideo = attributes.editorialVideo as Record<string, unknown> | undefined;
    const { videoUrl: motionVideoUrl, previewUrl: motionPreviewUrl } =
      this.extractMotionArtwork(editorialVideo);

    // Initial tracks
    const allTracks: AppleMusicTrack[] = [];
    const relationships = playlistObj.relationships as Record<string, unknown> | undefined;
    const tracksRelationship = relationships?.tracks as Record<string, unknown> | undefined;
    const initialTracks = (tracksRelationship?.data as Record<string, unknown>[]) || [];

    for (const elem of initialTracks) {
      const trk = this.parseTrack(elem);
      if (trk) allTracks.push(trk);
    }

    // Pagination through tracks.next
    let nextUrl = tracksRelationship?.next as string | undefined;
    let pagesLoaded = 0;
    while (nextUrl && pagesLoaded < 10) {
      pagesLoaded++;
      // Format next path: strip leading https://amp-api.music.apple.com/v1/catalog/ or leading /v1/catalog/
      const nextPath = nextUrl.replace(/^https?:\/\/amp-api\.music\.apple\.com(?:\/v1\/catalog)?\/?/, '').replace(/^\/v1\/catalog\/?/, '');
      const nextData = await this.executeGet(nextPath, token);
      if (!nextData || !Array.isArray(nextData.data) || nextData.data.length === 0) break;

      for (const elem of nextData.data as Record<string, unknown>[]) {
        const trk = this.parseTrack(elem);
        if (trk) allTracks.push(trk);
      }
      nextUrl = nextData.next as string | undefined;
    }

    const playlistResult: AppleMusicPlaylist = {
      id: resolvedId,
      name,
      description: cleanDescription,
      curator,
      coverUrl,
      animatedArtworkUrl: motionVideoUrl,
      motionVideoUrl,
      motionPreviewUrl,
      tracks: allTracks,
      storefront: finalSf,
      trackCount: (attributes.trackCount as number) || allTracks.length,
    };

    setCached(cacheKey, playlistResult, DEFAULT_CACHE_TTL_MS);
    return playlistResult;
  }

  /**
   * Builds full editorial feed matching AppleMusicEditorialRepository:
   * Hero items, daily Top 100, city charts, DJ mixes, trending songs, updated playlists, etc.
   */
  static async getEditorialFeed(
    storefront = this.defaultStorefront(),
    forceRefresh = false,
  ): Promise<AppleMusicEditorialFeed> {
    const cacheKey = buildCacheKey('editorial:feed', storefront, 'full');
    if (!forceRefresh) {
      const cached = getCached<AppleMusicEditorialFeed>(cacheKey);
      if (cached && (cached.heroItems.length > 0 || cached.newSongs.length > 0)) {
        return cached;
      }
    }

    const token = await appleWebToken();
    if (!token) throw new Error('Apple Music token unavailable');

    const sfCandidates = [...new Set([storefront, 'us', 'mx', 'ec', 'es'])];
    let chartsJson: Record<string, unknown> | null = null;
    let activeSf = storefront;

    for (const sf of sfCandidates) {
      const path = `${sf}/charts?types=playlists,albums,songs&limit=30&extend=editorialArtwork,editorialVideo`;
      const res = await this.executeGet(path, token);
      if (res && res.results) {
        chartsJson = res;
        activeSf = sf;
        break;
      }
    }

    if (!chartsJson) {
      throw new Error('Failed to fetch Apple Music charts');
    }

    const results = (chartsJson.results as Record<string, unknown>) || {};
    const isSpanish = (navigator.language || '').startsWith('es');

    // Extract playlists from charts
    const chartPlaylistList: AppleMusicEditorialItem[] = [];
    const plResults = (results.playlists as Record<string, unknown>[])?.[0];
    const plData = (plResults?.data as Record<string, unknown>[]) || [];
    for (const elem of plData) {
      const item = this.parseEditorialItem(elem, activeSf, 'playlist');
      if (item && this.isValidArtworkUrl(item.thumbnailUrl)) {
        chartPlaylistList.push(item);
      }
    }

    // Extract albums from charts
    const albumList: AppleMusicEditorialItem[] = [];
    const albResults = (results.albums as Record<string, unknown>[])?.[0];
    const albData = (albResults?.data as Record<string, unknown>[]) || [];
    for (const elem of albData) {
      const item = this.parseEditorialItem(elem, activeSf, 'album');
      if (item && this.isValidArtworkUrl(item.thumbnailUrl)) {
        albumList.push(item);
      }
    }

    // Build Daily Top 100
    const dailyTop100 = await this.getDailyTop100(activeSf);
    const cityCharts = await this.getCityCharts(activeSf);

    // Build Hero items (interleave top albums and playlists)
    const heroItems: AppleMusicEditorialItem[] = [];
    const albumsPool = [...albumList];
    const playlistsPool = [...chartPlaylistList];
    for (let i = 0; i < 4; i++) {
      if (albumsPool.length > 0) heroItems.push(albumsPool.shift()!);
      if (playlistsPool.length > 0) heroItems.push(playlistsPool.shift()!);
    }

    // Extract Trending Songs from chart songs
    const trendingSongsList: AppleMusicEditorialSong[] = [];
    const songResults = (results.songs as Record<string, unknown>[])?.[0];
    const songData = (songResults?.data as Record<string, unknown>[]) || [];
    for (const elem of songData) {
      const song = this.parseEditorialSong(elem);
      if (song && this.isValidArtworkUrl(song.thumbnailUrl)) {
        trendingSongsList.push(song);
      }
    }

    const feed: AppleMusicEditorialFeed = {
      heroItems: heroItems.filter((it) => this.isValidArtworkUrl(it.thumbnailUrl)),
      newSongs: trendingSongsList.slice(0, 24),
      updatedPlaylists: chartPlaylistList.slice(0, 15).map((it) => ({
        ...it,
        badge: isSpanish ? 'ACTUALIZADA' : 'UPDATED',
      })),
      dailyTop100,
      cityCharts,
      djMixes: chartPlaylistList.filter((it) => /dj mix|club|boiler/i.test(it.title)).slice(0, 10),
      comingSoon: albumList.slice(0, 10),
      trendingSongs: trendingSongsList.slice(0, 20),
      momentSongs: trendingSongsList.slice(0, 16),
      decadeHits: [],
      roadTrip: [],
      timestamp: Date.now(),
    };

    setCached(cacheKey, feed, DEFAULT_CACHE_TTL_MS);
    return feed;
  }

  /**
   * Fetches official Daily Top 100 playlists from Apple Music.
   */
  static async getDailyTop100(storefront = this.defaultStorefront()): Promise<AppleMusicEditorialItem[]> {
    const cacheKey = buildCacheKey('editorial:top100', storefront, 'list');
    const cached = getCached<AppleMusicEditorialItem[]>(cacheKey);
    if (cached && cached.length > 0) return cached;

    const token = await appleWebToken();
    if (!token) return [];

    const top100Storefronts = [...new Set([storefront, 'us', 'mx', 'es', 'gb', 'ec'])];
    const top100List: AppleMusicEditorialItem[] = [];

    for (const sf of top100Storefronts) {
      const path = `${sf}/search?term=Top+100%3A&types=playlists&limit=25&extend=editorialArtwork,editorialVideo`;
      const res = await this.executeGet(path, token);
      if (!res) continue;

      const playlists = (res.results as Record<string, unknown>)?.playlists as Record<string, unknown> | undefined;
      const data = (playlists?.data as Record<string, unknown>[]) || [];

      for (const elem of data) {
        const attributes = (elem.attributes as Record<string, unknown>) || {};
        const curator = String(attributes.curatorName || '').trim();
        const title = String(attributes.name || '').trim();

        if (curator.toLowerCase() !== 'apple music') continue;
        if (!title.toLowerCase().startsWith('top 100')) continue;

        const item = this.parseEditorialItem(elem, sf, 'playlist');
        if (item && this.isValidArtworkUrl(item.thumbnailUrl)) {
          top100List.push(item);
        }
      }
      if (top100List.length >= 25) break;
    }

    const uniqueTop100 = top100List.filter((it, idx, self) =>
      self.findIndex((other) => other.title.toLowerCase() === it.title.toLowerCase()) === idx,
    );

    if (uniqueTop100.length > 0) {
      setCached(cacheKey, uniqueTop100, DEFAULT_CACHE_TTL_MS);
    }
    return uniqueTop100;
  }

  /**
   * Fetches official City Charts (Top 25: [City]) from Apple Music.
   */
  static async getCityCharts(storefront = this.defaultStorefront()): Promise<AppleMusicEditorialItem[]> {
    const cacheKey = buildCacheKey('editorial:citycharts', storefront, 'list');
    const cached = getCached<AppleMusicEditorialItem[]>(cacheKey);
    if (cached && cached.length > 0) return cached;

    const token = await appleWebToken();
    if (!token) return [];

    const cityStorefronts = [...new Set([storefront, 'us', 'mx', 'es', 'gb'])];
    const cityList: AppleMusicEditorialItem[] = [];

    for (const sf of cityStorefronts) {
      const path = `${sf}/search?term=Top+25&types=playlists&limit=25&extend=editorialArtwork,editorialVideo`;
      const res = await this.executeGet(path, token);
      if (!res) continue;

      const playlists = (res.results as Record<string, unknown>)?.playlists as Record<string, unknown> | undefined;
      const data = (playlists?.data as Record<string, unknown>[]) || [];

      for (const elem of data) {
        const attributes = (elem.attributes as Record<string, unknown>) || {};
        const title = String(attributes.name || '').trim();

        if (!title.toLowerCase().startsWith('top 25')) continue;

        const item = this.parseEditorialItem(elem, sf, 'playlist');
        if (item && this.isValidArtworkUrl(item.thumbnailUrl)) {
          cityList.push(item);
        }
      }
      if (cityList.length >= 25) break;
    }

    const uniqueCities = cityList.filter((it, idx, self) =>
      self.findIndex((other) => other.id === it.id) === idx,
    );

    if (uniqueCities.length > 0) {
      setCached(cacheKey, uniqueCities, DEFAULT_CACHE_TTL_MS);
    }
    return uniqueCities;
  }

  // ── Helper Parsers ────────────────────────────────────────────────────────

  private static parsePlaylistSearchResults(
    data: Record<string, unknown>,
    storefront: string,
  ): AppleMusicEditorialItem[] {
    const results = data.results as Record<string, unknown> | undefined;
    const playlists = results?.playlists as Record<string, unknown> | undefined;
    const items = (playlists?.data as Record<string, unknown>[]) || [];

    const out: AppleMusicEditorialItem[] = [];
    for (const elem of items) {
      const attributes = (elem.attributes as Record<string, unknown>) || {};
      const title = String(attributes.name || '').trim();
      const lower = title.toLowerCase();

      // Discard non-music playlists
      if (
        lower.includes('video essentials') ||
        lower.includes('track by track') ||
        lower.includes('audio commentary') ||
        lower.includes('comentario de audio') ||
        lower.includes('videoclips')
      ) {
        continue;
      }

      const item = this.parseEditorialItem(elem, storefront, 'playlist');
      if (item && this.isValidArtworkUrl(item.thumbnailUrl)) {
        out.push(item);
      }
    }
    return out;
  }

  private static prioritizeEditorialPlaylists(items: AppleMusicEditorialItem[]): AppleMusicEditorialItem[] {
    return [...items].sort((a, b) => {
      const aCurator = a.subtitle.toLowerCase();
      const bCurator = b.subtitle.toLowerCase();
      const aIsOfficial = aCurator.includes('apple music') || aCurator === 'apple';
      const bIsOfficial = bCurator.includes('apple music') || bCurator === 'apple';

      if (aIsOfficial !== bIsOfficial) return aIsOfficial ? -1 : 1;

      const aTitle = a.title.toLowerCase();
      const bTitle = b.title.toLowerCase();
      const aIsKey = aTitle.includes('essentials') || aTitle.includes('imprescindibles') || aTitle.includes('setlist');
      const bIsKey = bTitle.includes('essentials') || bTitle.includes('imprescindibles') || bTitle.includes('setlist');

      if (aIsKey !== bIsKey) return aIsKey ? -1 : 1;
      return 0;
    });
  }

  private static parseEditorialItem(
    obj: Record<string, unknown>,
    storefront: string,
    defaultKind: EditorialItemKind,
  ): AppleMusicEditorialItem | null {
    const id = obj.id as string | undefined;
    if (!id) return null;

    const type = (obj.type as string) || '';
    const attributes = (obj.attributes as Record<string, unknown>) || {};
    const title = String(attributes.name || '').trim();
    if (!title) return null;

    const artist = attributes.artistName as string | undefined;
    const curator = attributes.curatorName as string | undefined;
    const subtitle = (artist || curator || 'Apple Music').trim();

    const editorialNotes = attributes.editorialNotes as Record<string, unknown> | undefined;
    const rawDescription = String(editorialNotes?.short || editorialNotes?.standard || '');
    const cleanDescription = rawDescription.replace(/<[^>]+>/g, '').trim();

    const kind: EditorialItemKind = type === 'albums' ? 'album' : defaultKind;

    // Artwork
    const rawArtwork = (attributes.artwork as Record<string, unknown>)?.url as string | undefined;
    const thumbnailUrl = this.formatAppleArtworkUrl(rawArtwork, 600, 600, 'jpg');
    if (!thumbnailUrl) return null;

    const editorialArtwork = attributes.editorialArtwork as Record<string, unknown> | undefined;
    const wideObj =
      (editorialArtwork?.bannerUber as Record<string, unknown>) ||
      (editorialArtwork?.subscriptionHero as Record<string, unknown>) ||
      (editorialArtwork?.staticDetailUber as Record<string, unknown>);
    const wideUrl = wideObj?.url as string | undefined;
    const wideImageUrl = this.formatAppleArtworkUrl(wideUrl || rawArtwork, 1200, 675, 'jpg') || thumbnailUrl;

    // Motion Artwork
    const editorialVideo = attributes.editorialVideo as Record<string, unknown> | undefined;
    const { videoUrl: animatedArtworkUrl } = this.extractMotionArtwork(editorialVideo);

    const isExplicit = String(attributes.contentRating || '').toLowerCase() === 'explicit';

    return {
      id,
      title,
      subtitle,
      description: cleanDescription || null,
      thumbnailUrl,
      wideImageUrl,
      badge: null,
      kind,
      isExplicit,
      storefront,
      animatedArtworkUrl,
    };
  }

  private static parseTrack(elem: Record<string, unknown>): AppleMusicTrack | null {
    const id = elem.id as string | undefined;
    if (!id) return null;

    const attributes = (elem.attributes as Record<string, unknown>) || {};
    const title = String(attributes.name || '').trim();
    if (!title) return null;

    const artist = String(attributes.artistName || 'Various Artists').trim();
    const album = (attributes.albumName as string | undefined) || null;
    const durationMs = Number(attributes.durationInMillis) || 0;
    const isrc = (attributes.isrc as string | undefined)?.trim() || null;
    const rawArtwork = (attributes.artwork as Record<string, unknown>)?.url as string | undefined;
    const coverUrl = this.formatAppleArtworkUrl(rawArtwork, 600, 600, 'jpg');
    const isExplicit = String(attributes.contentRating || '').toLowerCase() === 'explicit';

    return {
      id,
      title,
      artist,
      album,
      durationMs,
      durationSec: durationMs > 0 ? Math.round(durationMs / 1000) : 0,
      isrc,
      coverUrl,
      isExplicit,
    };
  }

  private static parseEditorialSong(elem: Record<string, unknown>): AppleMusicEditorialSong | null {
    const trk = this.parseTrack(elem);
    if (!trk) return null;
    return {
      id: trk.id,
      title: trk.title,
      artist: trk.artist,
      album: trk.album,
      thumbnailUrl: trk.coverUrl || null,
      isExplicit: !!trk.isExplicit,
      durationMs: trk.durationMs,
      durationSec: trk.durationSec,
      isrc: trk.isrc,
    };
  }
}
