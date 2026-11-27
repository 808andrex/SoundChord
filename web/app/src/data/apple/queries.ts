/**
 * Progressive loading job and React hooks for Apple Music playlists.
 * Replicates Spotify PlaylistJob / mobile AppleMusicPlaylistRepository:
 * - Immediately renders playlist header, curator, and animated cover
 * - Displays pending placeholder rows
 * - Resolves tracks with bounded concurrency (up to 6 parallel)
 * - Persists and caches job state for instant return visits
 */

import { useQuery } from '@tanstack/react-query';
import { useSyncExternalStore } from 'react';
import type { Shelf, Track } from '@/data/music/types';
import { AppleMusicService } from './AppleMusicService';
import { toAppleMusicItem } from './editorialSearch';
import { TrackMatcher } from './TrackMatcher';
import type { AppleMusicEditorialFeed, AppleMusicEditorialItem, AppleMusicPlaylist, AppleMusicTrack } from './types';

const MATCH_PARALLELISM = 6;

export interface ApplePlaylistRows {
  status: 'loading' | 'ready' | 'error';
  error: unknown;
  playlist: AppleMusicPlaylist | null;
  /** Playlist rows, each replaced by its YouTube Music song as matches arrive. */
  rows: Track[];
  total: number;
  /** How many rows still wait on a match. */
  matching: number;
}

class ApplePlaylistJob {
  state: ApplePlaylistRows = {
    status: 'loading',
    error: null,
    playlist: null,
    rows: [],
    total: 0,
    matching: 0,
  };

  private source: AppleMusicTrack[] = [];
  private readonly listeners = new Set<() => void>();
  private fetching = false;
  private readonly inFlight = new Set<number>();

  constructor(private readonly playlistIdOrUrl: string) {}

  subscribe = (listener: () => void) => {
    this.listeners.add(listener);
    this.start();
    return () => void this.listeners.delete(listener);
  };

  private emit(change: Partial<ApplePlaylistRows>) {
    const rows = change.rows ?? this.state.rows;
    this.state = {
      ...this.state,
      ...change,
      matching: rows.filter((r) => r.unavailable === 'matching').length,
    };
    this.listeners.forEach((l) => l());
  }

  retry() {
    if (this.state.status !== 'error') return;
    this.emit({ status: 'loading', error: null });
    this.start();
  }

  private start() {
    if (this.state.status === 'loading' && !this.fetching && !this.source.length) {
      this.fetching = true;
      AppleMusicService.fetchPlaylist(this.playlistIdOrUrl)
        .then((playlist) => {
          this.source = playlist.tracks;
          const rows = playlist.tracks.map((t, i) => this.state.rows[i] ?? TrackMatcher.pendingTrack(t, 'matching'));
          this.emit({
            status: 'ready',
            playlist,
            rows,
            total: playlist.trackCount || playlist.tracks.length,
          });
          this.pump();
        })
        .catch((error: unknown) => {
          this.emit({
            status: this.source.length ? 'ready' : 'error',
            error,
          });
        })
        .finally(() => {
          this.fetching = false;
        });
      return;
    }
    this.pump();
  }

  /**
   * Pumps up to MATCH_PARALLELISM lookups in parallel while subscribers are active.
   */
  private pump() {
    while (this.inFlight.size < MATCH_PARALLELISM && this.listeners.size > 0) {
      const index = this.state.rows.findIndex((r, i) => r.unavailable === 'matching' && !this.inFlight.has(i));
      if (index < 0) return;

      this.inFlight.add(index);
      const track = this.source[index];
      if (!track) {
        this.inFlight.delete(index);
        continue;
      }

      void TrackMatcher.resolveTrack(track)
        .catch(() => null)
        .then((found) => {
          const rows = [...this.state.rows];
          rows[index] = found ?? TrackMatcher.pendingTrack(track, 'missing');
          this.emit({ rows });
        })
        .finally(() => {
          this.inFlight.delete(index);
          this.pump();
        });
    }
  }
}

const jobs = new Map<string, ApplePlaylistJob>();

/**
 * Hook to retrieve and subscribe to progressive matching of an Apple Music playlist.
 */
export function useApplePlaylistRows(playlistIdOrUrl: string): ApplePlaylistRows & { retry: () => void } {
  const cleanKey = playlistIdOrUrl.trim().toLowerCase();
  let job = jobs.get(cleanKey);
  if (!job) {
    job = new ApplePlaylistJob(playlistIdOrUrl);
    jobs.set(cleanKey, job);
  }

  const current = job;
  const state = useSyncExternalStore(current.subscribe, () => current.state);
  return { ...state, retry: () => current.retry() };
}

/**
 * Hook to quickly fetch playlist metadata (for previews, skeletons, headers).
 */
export function useApplePlaylistInfo(playlistIdOrUrl: string) {
  return useQuery({
    queryKey: ['apple', 'playlist-info', playlistIdOrUrl],
    queryFn: () => AppleMusicService.fetchPlaylist(playlistIdOrUrl),
    staleTime: 30 * 60_000,
    enabled: !!playlistIdOrUrl.trim(),
  });
}

/**
 * Hook to search editorial playlists in Apple Music catalog.
 * Runs in parallel with search queries and caches results.
 */
export function useAppleMusicSearchPlaylists(query: string) {
  const clean = query.trim();
  return useQuery({
    queryKey: ['apple', 'search-playlists', clean],
    queryFn: () => AppleMusicService.searchPlaylists(clean),
    staleTime: 30 * 60_000,
    enabled: clean.length > 0,
  });
}

/**
 * Converts Apple Music editorial playlists into a styled horizontal Shelf.
 * Guarantees zero grey cards (only items with valid artwork are included).
 */
export function toEditorialShelf(
  title: string,
  items: AppleMusicEditorialItem[],
  badge?: string,
): Shelf | null {
  const valid = items.filter((it) => AppleMusicService.isValidArtworkUrl(it.thumbnailUrl));
  if (valid.length === 0) return null;
  return {
    title,
    strapline: null,
    layout: 'square',
    items: valid.map((it) => {
      const musicItem = toAppleMusicItem(it);
      if (badge) musicItem.badge = badge;
      return musicItem;
    }),
    seeAll: null,
  };
}

/**
 * Hook to retrieve full Apple Music editorial feed (Hero, Top 100, City Charts, updated playlists).
 * Backed by in-memory & disk cache with 2-hour TTL.
 */
export function useAppleEditorialFeed(storefront = AppleMusicService.defaultStorefront()) {
  return useQuery<AppleMusicEditorialFeed>({
    queryKey: ['apple', 'editorial-feed', storefront],
    queryFn: () => AppleMusicService.getEditorialFeed(storefront),
    staleTime: 60 * 60_000,
  });
}

/**
 * Hook to retrieve Apple Music Daily Top 100 charts for the current storefront.
 */
export function useAppleDailyTop100(storefront = AppleMusicService.defaultStorefront()) {
  return useQuery<AppleMusicEditorialItem[]>({
    queryKey: ['apple', 'daily-top-100', storefront],
    queryFn: () => AppleMusicService.getDailyTop100(storefront),
    staleTime: 60 * 60_000,
  });
}

/**
 * Hook to retrieve Apple Music City Charts for the current storefront.
 */
export function useAppleCityCharts(storefront = AppleMusicService.defaultStorefront()) {
  return useQuery<AppleMusicEditorialItem[]>({
    queryKey: ['apple', 'city-charts', storefront],
    queryFn: () => AppleMusicService.getCityCharts(storefront),
    staleTime: 60 * 60_000,
  });
}
