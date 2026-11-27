/**
 * Local cache layer with TTL for Apple Music catalog, feeds, and playlists.
 * Follows SoundChord storage conventions (soundchord:apple:cache:* / soundchord:editorial:*)
 * and the 2-hour TTL requirement from AppleMusicEditorialRepository.
 */

export const DEFAULT_CACHE_TTL_MS = 2 * 60 * 60 * 1000; // 2 hours

const STORAGE_PREFIX = 'soundchord:apple:cache:';

interface CacheEntry<T> {
  data: T;
  timestamp: number;
  ttlMs: number;
}

// In-memory cache for 0ms instant retrieval and zero-flicker UI updates
const memoryCache = new Map<string, CacheEntry<unknown>>();

/**
 * Builds standard SoundChord cache key.
 */
export function buildCacheKey(namespace: string, storefront: string, identifier: string): string {
  const cleanNs = namespace.replace(/:+$/, '');
  const cleanSf = (storefront || 'us').toLowerCase();
  const cleanId = identifier.trim().toLowerCase();
  return `soundchord:${cleanNs}:${cleanSf}:${cleanId}`;
}

/**
 * Retrieves an item from cache (in-memory first, then localStorage) if within TTL.
 */
export function getCached<T>(key: string, overrideTtlMs?: number): T | null {
  const fullKey = key.startsWith('soundchord:') ? key : `${STORAGE_PREFIX}${key}`;
  const now = Date.now();

  // 1. In-memory check
  const memEntry = memoryCache.get(fullKey) as CacheEntry<T> | undefined;
  if (memEntry) {
    const ttl = overrideTtlMs ?? memEntry.ttlMs;
    if (now - memEntry.timestamp < ttl) {
      return memEntry.data;
    }
    memoryCache.delete(fullKey);
  }

  // 2. LocalStorage check
  if (typeof window === 'undefined' || !window.localStorage) {
    return null;
  }

  try {
    const raw = window.localStorage.getItem(fullKey);
    if (!raw) return null;

    const entry = JSON.parse(raw) as CacheEntry<T>;
    if (!entry || typeof entry.timestamp !== 'number') {
      window.localStorage.removeItem(fullKey);
      return null;
    }

    const ttl = overrideTtlMs ?? entry.ttlMs ?? DEFAULT_CACHE_TTL_MS;
    if (now - entry.timestamp < ttl) {
      // Warm in-memory cache for subsequent instant access
      memoryCache.set(fullKey, entry as CacheEntry<unknown>);
      return entry.data;
    }

    // Expired
    window.localStorage.removeItem(fullKey);
    return null;
  } catch {
    return null;
  }
}

/**
 * Writes an item to in-memory and localStorage cache with timestamp and TTL.
 */
export function setCached<T>(key: string, data: T, ttlMs: number = DEFAULT_CACHE_TTL_MS): void {
  const fullKey = key.startsWith('soundchord:') ? key : `${STORAGE_PREFIX}${key}`;
  const entry: CacheEntry<T> = {
    data,
    timestamp: Date.now(),
    ttlMs,
  };

  // 1. In-memory
  memoryCache.set(fullKey, entry as CacheEntry<unknown>);

  // 2. LocalStorage
  if (typeof window === 'undefined' || !window.localStorage) {
    return;
  }

  try {
    window.localStorage.setItem(fullKey, JSON.stringify(entry));
  } catch (e) {
    // If quota exceeded, prune expired entries and retry once
    pruneExpiredCache();
    try {
      window.localStorage.setItem(fullKey, JSON.stringify(entry));
    } catch {
      // Gracefully fall back to memory cache only
    }
  }
}

/**
 * Removes an entry from both caches.
 */
export function removeCached(key: string): void {
  const fullKey = key.startsWith('soundchord:') ? key : `${STORAGE_PREFIX}${key}`;
  memoryCache.delete(fullKey);
  if (typeof window !== 'undefined' && window.localStorage) {
    try {
      window.localStorage.removeItem(fullKey);
    } catch {
      // ignore
    }
  }
}

/**
 * Prunes expired entries from localStorage.
 */
export function pruneExpiredCache(): void {
  if (typeof window === 'undefined' || !window.localStorage) return;

  const now = Date.now();
  const keysToRemove: string[] = [];

  try {
    for (let i = 0; i < window.localStorage.length; i++) {
      const k = window.localStorage.key(i);
      if (!k || (!k.startsWith('soundchord:apple:') && !k.startsWith('soundchord:editorial:'))) {
        continue;
      }

      try {
        const raw = window.localStorage.getItem(k);
        if (!raw) continue;
        const entry = JSON.parse(raw) as CacheEntry<unknown>;
        const ttl = entry?.ttlMs ?? DEFAULT_CACHE_TTL_MS;
        if (entry && typeof entry.timestamp === 'number' && now - entry.timestamp >= ttl) {
          keysToRemove.push(k);
        }
      } catch {
        keysToRemove.push(k);
      }
    }

    for (const k of keysToRemove) {
      window.localStorage.removeItem(k);
      memoryCache.delete(k);
    }
  } catch {
    // ignore
  }
}

/**
 * Clears all Apple Music editorial/catalog cache.
 */
export function clearAppleCache(): void {
  memoryCache.clear();
  if (typeof window === 'undefined' || !window.localStorage) return;

  try {
    const keysToRemove: string[] = [];
    for (let i = 0; i < window.localStorage.length; i++) {
      const k = window.localStorage.key(i);
      if (k && (k.startsWith('soundchord:apple:') || k.startsWith('soundchord:editorial:'))) {
        keysToRemove.push(k);
      }
    }
    for (const k of keysToRemove) {
      window.localStorage.removeItem(k);
    }
  } catch {
    // ignore
  }
}
