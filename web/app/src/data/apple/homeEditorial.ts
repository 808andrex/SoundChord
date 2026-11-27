/**
 * Personalized Apple Music Editorial Shelves for HomePage:
 * - "Imprescindibles": Essentials playlists for artists found in the user's history/library
 * - "Playlists para ti": Editorial selections tailored to the user's tastes
 * - Persistent daily cache in localStorage (soundchord:home:editorial-personalized)
 */

import { useQuery } from '@tanstack/react-query';
import { AppleMusicService } from './AppleMusicService';
import type { AppleMusicEditorialItem } from './types';

export const HOME_EDITORIAL_CACHE_KEY = 'soundchord:home:editorial-personalized';

export const FALLBACK_ESSENTIAL_ARTISTS = [
  'Bad Bunny',
  'Taylor Swift',
  'Daft Punk',
  'Billie Eilish',
  'The Weeknd',
  'Coldplay',
];

export interface HomeEditorialCacheData {
  date: string;
  timestamp: number;
  essentials: AppleMusicEditorialItem[];
  forYou: AppleMusicEditorialItem[];
}

/**
 * Reads personalized home editorial cache from localStorage.
 * Enforces strict daily expiration (same YYYY-MM-DD and < 24h).
 */
export function getDailyCachedEditorial(): {
  essentials: AppleMusicEditorialItem[];
  forYou: AppleMusicEditorialItem[];
} | null {
  if (typeof window === 'undefined' || !window.localStorage) return null;
  try {
    const raw = localStorage.getItem(HOME_EDITORIAL_CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as HomeEditorialCacheData;
    const today = new Date().toISOString().slice(0, 10);
    const isToday = parsed.date === today;
    const isRecent = Date.now() - (parsed.timestamp || 0) < 24 * 60 * 60 * 1000;
    if (isToday && isRecent && Array.isArray(parsed.essentials) && parsed.essentials.length > 0) {
      return { essentials: parsed.essentials, forYou: parsed.forYou ?? [] };
    }
  } catch {
    // Ignore storage parse error
  }
  return null;
}

/**
 * Saves personalized home editorial items to localStorage with today's date stamp.
 */
export function setDailyCachedEditorial(
  essentials: AppleMusicEditorialItem[],
  forYou: AppleMusicEditorialItem[],
): void {
  if (typeof window === 'undefined' || !window.localStorage) return;
  try {
    const data: HomeEditorialCacheData = {
      date: new Date().toISOString().slice(0, 10),
      timestamp: Date.now(),
      essentials,
      forYou,
    };
    localStorage.setItem(HOME_EDITORIAL_CACHE_KEY, JSON.stringify(data));
  } catch {
    // Ignore storage quota error
  }
}

/**
 * Extracts top unique artists from history / library.
 * Sorts by frequency of appearance and returns up to limit.
 */
export function extractTopArtists(historyArtists: string[], limit = 6): string[] {
  const counts = new Map<string, number>();
  for (const name of historyArtists) {
    const clean = name.trim();
    if (!clean) continue;
    counts.set(clean, (counts.get(clean) ?? 0) + 1);
  }
  const sorted = [...counts.entries()]
    .sort((a, b) => b[1] - a[1])
    .map(([name]) => name);

  if (sorted.length >= limit) return sorted.slice(0, limit);

  // Supplement with fallback artists if user has few or no history
  const combined = [...sorted];
  for (const fallback of FALLBACK_ESSENTIAL_ARTISTS) {
    if (!combined.some((a) => a.toLowerCase() === fallback.toLowerCase())) {
      combined.push(fallback);
      if (combined.length >= limit) break;
    }
  }
  return combined;
}

/**
 * Fetches personalized editorial content for Home:
 * 1. "Imprescindibles": Essentials playlists for user's top artists (max 1 per artist).
 * 2. "Playlists para ti": Curated editorial playlists tailored to tastes and storefront.
 */
export async function fetchHomeEditorial(
  historyArtists: string[],
  storefront = AppleMusicService.defaultStorefront(),
): Promise<{ essentials: AppleMusicEditorialItem[]; forYou: AppleMusicEditorialItem[] }> {
  // Check daily cache first
  const cached = getDailyCachedEditorial();
  if (cached && cached.essentials.length > 0) {
    return cached;
  }

  const artists = extractTopArtists(historyArtists, 6);

  // 1. Fetch Essentials playlists in parallel for each artist
  const essentialsPromises = artists.map(async (artist) => {
    try {
      const results = await AppleMusicService.searchPlaylists(`${artist} Essentials`, 6, storefront);
      // Pick best match: official Essentials / Imprescindibles
      const match =
        results.find((it) => {
          const title = it.title.toLowerCase();
          const curator = (it.subtitle || '').toLowerCase();
          const hasEssentials = title.includes('essentials') || title.includes('imprescindibles');
          const hasArtist = title.includes(artist.toLowerCase());
          const isApple = curator.includes('apple');
          return hasEssentials && (hasArtist || isApple);
        }) ?? results[0];

      if (match && AppleMusicService.isValidArtworkUrl(match.thumbnailUrl)) {
        return {
          ...match,
          badge: 'ESSENTIALS',
        };
      }
    } catch {
      // search failed for this artist
    }
    return null;
  });

  // 2. Fetch Editorial feed for "Playlists para ti"
  const feedPromise = AppleMusicService.getEditorialFeed(storefront).catch(() => null);

  // 3. Search vibe / mix playlists for top 2 artists
  const topArtistQueries = artists.slice(0, 2).map((a) => `${a} Next Steps`);
  const vibePromises = topArtistQueries.map((q) =>
    AppleMusicService.searchPlaylists(q, 4, storefront).catch(() => []),
  );

  const [essentialsResults, feed, ...vibeResultsArray] = await Promise.all([
    Promise.all(essentialsPromises),
    feedPromise,
    ...vibePromises,
  ]);

  // Clean and filter Essentials (ensure max 1 per artist and valid artwork)
  const seenArtistEssentials = new Set<string>();
  const essentials: AppleMusicEditorialItem[] = [];
  for (const item of essentialsResults) {
    if (!item || !AppleMusicService.isValidArtworkUrl(item.thumbnailUrl)) continue;
    if (seenArtistEssentials.has(item.id)) continue;
    seenArtistEssentials.add(item.id);
    essentials.push(item);
  }

  // Build "Playlists para ti"
  const forYouPool: AppleMusicEditorialItem[] = [];
  if (feed?.updatedPlaylists?.length) {
    forYouPool.push(...feed.updatedPlaylists);
  }
  if (feed?.heroItems?.length) {
    for (const h of feed.heroItems) {
      if (h.kind === 'playlist') forYouPool.push(h);
    }
  }
  for (const vibeList of vibeResultsArray) {
    if (Array.isArray(vibeList)) forYouPool.push(...vibeList);
  }

  // Deduplicate and filter for You
  const seenForYou = new Set<string>();
  const essentialsIds = new Set(essentials.map((e) => e.id));
  const forYou: AppleMusicEditorialItem[] = [];

  for (const item of forYouPool) {
    if (!AppleMusicService.isValidArtworkUrl(item.thumbnailUrl)) continue;
    if (essentialsIds.has(item.id)) continue;
    const normTitle = item.title.trim().toLowerCase();
    if (seenForYou.has(item.id) || seenForYou.has(normTitle)) continue;
    seenForYou.add(item.id);
    seenForYou.add(normTitle);
    forYou.push({
      ...item,
      badge: item.badge || 'EDITORIAL',
    });
    if (forYou.length >= 12) break;
  }

  if (essentials.length > 0 || forYou.length > 0) {
    setDailyCachedEditorial(essentials, forYou);
  }

  return { essentials, forYou };
}

/**
 * Hook providing personalized "Imprescindibles" and "Playlists para ti" with daily caching.
 */
export function useHomeEditorial(historyArtists: string[]) {
  const storefront = AppleMusicService.defaultStorefront();
  const topArtists = extractTopArtists(historyArtists, 6);
  const cacheKey = ['apple', 'home-editorial', storefront, topArtists.join(',')];

  const query = useQuery({
    queryKey: cacheKey,
    queryFn: () => fetchHomeEditorial(historyArtists, storefront),
    initialData: () => getDailyCachedEditorial() ?? undefined,
    staleTime: 12 * 60 * 60_000,
  });

  return {
    essentials: query.data?.essentials ?? [],
    forYou: query.data?.forYou ?? [],
    isLoading: query.isLoading,
  };
}
