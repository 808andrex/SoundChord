/**
 * Local library persistence for saved Apple Music playlists.
 * Stores user-saved Apple Music playlists in localStorage under 'soundchord:library:apple-playlists'
 * preserving original curator, animated cover, and track count.
 */

import { useSyncExternalStore } from 'react';
import type { AppleMusicPlaylist } from './types';

const STORAGE_KEY = 'soundchord:library:apple-playlists';

export interface SavedApplePlaylist {
  id: string;
  title: string;
  curator: string;
  coverUrl: string | null;
  animatedArtworkUrl?: string | null;
  trackCount: number;
  storefront: string;
  savedAt: number;
}

const EMPTY_PLAYLISTS: SavedApplePlaylist[] = [];
let cachedPlaylists: SavedApplePlaylist[] = EMPTY_PLAYLISTS;
let cachedRaw: string | null = null;

const listeners = new Set<() => void>();

function notify(): void {
  listeners.forEach((l) => l());
}

if (typeof window !== 'undefined') {
  window.addEventListener('storage', (e) => {
    if (e.key === STORAGE_KEY) {
      cachedRaw = null; // force re-parse
      notify();
    }
  });
}

export function subscribeToSavedApplePlaylists(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

function cleanId(rawId: string): string {
  return rawId.replace(/^apple:playlist:(?:[a-z]{2}:)?/i, '').replace(/^apple:/i, '').trim();
}

/**
 * Reads all saved Apple Music playlists from localStorage with stable memory cache.
 */
export function getSavedApplePlaylists(): SavedApplePlaylist[] {
  if (typeof window === 'undefined' || !window.localStorage) {
    return EMPTY_PLAYLISTS;
  }
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (raw === cachedRaw) {
      return cachedPlaylists;
    }
    cachedRaw = raw;
    if (!raw) {
      cachedPlaylists = EMPTY_PLAYLISTS;
      return cachedPlaylists;
    }
    const parsed = JSON.parse(raw);
    if (Array.isArray(parsed)) {
      cachedPlaylists = parsed as SavedApplePlaylist[];
    } else {
      cachedPlaylists = EMPTY_PLAYLISTS;
    }
    return cachedPlaylists;
  } catch {
    cachedPlaylists = EMPTY_PLAYLISTS;
    return cachedPlaylists;
  }
}

function getSavedApplePlaylistsServer(): SavedApplePlaylist[] {
  return EMPTY_PLAYLISTS;
}

/**
 * Checks whether an Apple Music playlist is saved in the user's Library.
 */
export function isApplePlaylistSaved(id: string): boolean {
  const targetId = cleanId(id);
  const list = getSavedApplePlaylists();
  return list.some((item) => cleanId(item.id) === targetId);
}

/**
 * Saves an Apple Music playlist to the user's Library.
 */
export function saveApplePlaylist(playlist: AppleMusicPlaylist): void {
  if (typeof window === 'undefined' || !window.localStorage) return;
  const current = [...getSavedApplePlaylists()];
  const targetId = cleanId(playlist.id);

  const existingIndex = current.findIndex((item) => cleanId(item.id) === targetId);
  const entry: SavedApplePlaylist = {
    id: playlist.id,
    title: playlist.name,
    curator: playlist.curator || 'Apple Music',
    coverUrl: playlist.coverUrl,
    animatedArtworkUrl: playlist.animatedArtworkUrl,
    trackCount: playlist.trackCount || playlist.tracks.length,
    storefront: playlist.storefront || 'us',
    savedAt: Date.now(),
  };

  if (existingIndex >= 0) {
    current[existingIndex] = entry;
  } else {
    current.unshift(entry);
  }

  try {
    const raw = JSON.stringify(current);
    cachedRaw = raw;
    cachedPlaylists = current;
    window.localStorage.setItem(STORAGE_KEY, raw);
    notify();
  } catch {
    // ignore
  }
}

/**
 * Removes an Apple Music playlist from the user's Library.
 */
export function removeApplePlaylist(id: string): void {
  if (typeof window === 'undefined' || !window.localStorage) return;
  const current = getSavedApplePlaylists();
  const targetId = cleanId(id);

  const filtered = current.filter((item) => cleanId(item.id) !== targetId);
  if (filtered.length !== current.length) {
    try {
      const raw = JSON.stringify(filtered);
      cachedRaw = raw;
      cachedPlaylists = filtered;
      window.localStorage.setItem(STORAGE_KEY, raw);
      notify();
    } catch {
      // ignore
    }
  }
}

/**
 * Toggles saved status of an Apple Music playlist. Returns new saved state.
 */
export function toggleApplePlaylistSaved(playlist: AppleMusicPlaylist): boolean {
  if (isApplePlaylistSaved(playlist.id)) {
    removeApplePlaylist(playlist.id);
    return false;
  } else {
    saveApplePlaylist(playlist);
    return true;
  }
}

/**
 * Reactive hook that returns all saved Apple Music playlists in the Library.
 * Guarantees a stable array reference when underlying storage has not changed.
 */
export function useSavedApplePlaylists(): SavedApplePlaylist[] {
  return useSyncExternalStore(
    subscribeToSavedApplePlaylists,
    getSavedApplePlaylists,
    getSavedApplePlaylistsServer,
  );
}

/**
 * Reactive hook that checks if a specific Apple Music playlist is saved.
 */
export function useIsApplePlaylistSaved(id: string): boolean {
  const playlists = useSavedApplePlaylists();
  const targetId = cleanId(id);
  return playlists.some((item) => cleanId(item.id) === targetId);
}
