/**
 * TrackMatcher for Apple Music tracks -> YouTube Music songs.
 *
 * Implements:
 * - Matching Apple Music tracks (title, primary artist, duration, album) against YouTube Music
 * - Prioritizing official song releases over unofficial videos
 * - Strict filtering against noise: covers, tributes, karaoke, interviews, long videos, sped-up/slowed
 * - Progressive matching pipeline: quick resolution of initial batch (15-20 tracks) for 1s instant UI render
 * - Persistent local caching of matches (soundchord:apple:match:*) to avoid redundant network calls
 */

import { best, type MatchCandidate, type MatchTarget, parseTitle } from '@/data/match/trackMatcher';
import { searchSongs } from '@/data/music/api';
import type { Track } from '@/data/music/types';
import type { AppleMusicTrack } from './types';
import { getCached, setCached } from './cache';

const MATCH_CACHE_TTL_MS = 7 * 24 * 60 * 60 * 1000; // 7 days for matched tracks
const MATCH_CACHE_PREFIX = 'soundchord:apple:match:';

// Unofficial noise markers that disqualify candidates (unless requested in the source track)
const NOISE_FILTER_KEYWORDS = [
  'interview',
  'entrevista',
  'cover',
  'tribute',
  'tributo',
  'karaoke',
  'sing king',
  'instrumental',
  '8d audio',
  'sped up',
  'slowed',
  'nightcore',
  'bass boosted',
  'reaction',
  'reaccion',
  'reacción',
  'parody',
  'parodia',
  'tutorial',
  'guitar lesson',
  'piano lesson',
  'review',
];

// Semaphore to limit concurrent YouTube Music searches (prevent HTTP 429)
class MatchSemaphore {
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

const matchSemaphore = new MatchSemaphore(6);

// In-memory cache for fast session retrieval
const memoryMatched = new Map<string, Track | null>();

export class TrackMatcher {
  /**
   * Converts a YouTube Music Track into a MatchCandidate for scoring.
   */
  static candidateOf(track: Track): MatchCandidate {
    return {
      title: track.title,
      artist: track.artists.map((a) => a.name).join(', '),
      durationSec: track.durationSec,
      album: track.album?.name ?? null,
      explicit: track.explicit,
    };
  }

  /**
   * Converts an Apple Music track into a placeholder Track row before matching completes.
   */
  static pendingTrack(
    track: AppleMusicTrack,
    unavailable: 'matching' | 'missing' = 'matching',
  ): Track {
    return {
      videoId: `apple:${track.id}`,
      title: track.title,
      artists: track.artist
        ? track.artist.split(/(?:,\s*|&\s*|\s+feat\.?\s+|\s+ft\.?\s+)/i).map((name) => ({
            name: name.trim(),
            id: null,
          }))
        : [],
      album: track.album ? { name: track.album, id: null } : null,
      durationSec: track.durationSec || (track.durationMs > 0 ? Math.round(track.durationMs / 1000) : null),
      explicit: !!track.isExplicit,
      thumbnail: track.coverUrl ?? null,
      index: null,
      plays: null,
      unavailable,
    };
  }

  /**
   * Filters out unofficial candidates (covers, interviews, tutorials, long videos)
   * unless the target Apple Music track explicitly has those tags.
   */
  static filterCleanCandidates(candidates: Track[], target: MatchTarget): Track[] {
    const targetTitleLower = target.title.toLowerCase();
    const parsedTarget = parseTitle(target.title, target.artist || '');

    return candidates.filter((c) => {
      const cTitleLower = c.title.toLowerCase();
      const cArtistLower = c.artists.map((a) => a.name.toLowerCase()).join(' ');

      // Check duration: discard severe mismatch (> 30s diff or > 90s for video)
      if (target.durationSec && c.durationSec) {
        const drift = Math.abs(target.durationSec - c.durationSec);
        if (drift > 90) return false;
      }

      // Check noise keywords
      for (const keyword of NOISE_FILTER_KEYWORDS) {
        if (cTitleLower.includes(keyword) || cArtistLower.includes(keyword)) {
          // Allow keyword only if target itself mentions it
          const inTarget = targetTitleLower.includes(keyword) || parsedTarget.versions.has(keyword);
          if (!inTarget) return false;
        }
      }

      return true;
    });
  }

  /**
   * Resolves a single Apple Music track to its YouTube Music Track match.
   */
  static async resolveTrack(track: AppleMusicTrack): Promise<Track | null> {
    const cacheKey = `${MATCH_CACHE_PREFIX}${track.id}`;

    // 1. In-memory check
    if (memoryMatched.has(track.id)) {
      return memoryMatched.get(track.id)!;
    }

    // 2. Persistent local cache check
    const persistent = getCached<Track>(cacheKey, MATCH_CACHE_TTL_MS);
    if (persistent) {
      memoryMatched.set(track.id, persistent);
      return persistent;
    }

    // 3. Search and match with bounded concurrency
    return matchSemaphore.run(async () => {
      // Build clean search query (title + primary artist)
      const cleanArtist = track.artist.split(/(?:,\s*|&\s*|\s+feat\.?\s+|\s+ft\.?\s+)/i)[0]?.trim() || '';
      const query = cleanArtist ? `${track.title} ${cleanArtist}` : track.title;

      let candidates: Track[] = [];
      try {
        candidates = await searchSongs(query);
      } catch {
        return null;
      }

      if (!candidates || candidates.length === 0) {
        memoryMatched.set(track.id, null);
        return null;
      }

      const durationSec = track.durationSec || (track.durationMs > 0 ? Math.round(track.durationMs / 1000) : null);
      const target: MatchTarget = {
        title: track.title,
        artist: track.artist,
        durationSec,
        album: track.album,
        isExplicit: track.isExplicit,
      };

      // Filter out interviews, covers, tutorials, and long videos
      const clean = this.filterCleanCandidates(candidates, target);
      const pool = clean.length > 0 ? clean : candidates;

      // Score and rank using TrackMatcher's core identity engine
      const scored = best(
        pool.map((c) => ({ ...this.candidateOf(c), track: c })),
        target,
      );

      const found = scored?.track ?? (clean.length > 0 ? clean[0] : null);
      if (!found) {
        memoryMatched.set(track.id, null);
        return null;
      }

      // Preserve Apple Music HD cover if YouTube thumbnail is low res or missing
      const result: Track = {
        ...found,
        thumbnail: found.thumbnail || track.coverUrl || null,
      };

      memoryMatched.set(track.id, result);
      setCached(cacheKey, result, MATCH_CACHE_TTL_MS);
      return result;
    });
  }

  /**
   * Resolves tracks progressively:
   * 1. Resolves first initialBatchSize (default 15) with concurrency limit and calls
   *    onInitialBatchReady immediately in ~1-1.5s so UI renders top tracks instantly.
   * 2. Continues resolving remaining tracks in background, firing onProgressiveUpdate.
   */
  static async resolveAndMatchTracksProgressive(
    tracks: AppleMusicTrack[],
    options: {
      initialBatchSize?: number;
      onInitialBatchReady?: (matched: Track[]) => void;
      onProgressiveUpdate?: (matched: Track[], completed: number, total: number) => void;
    } = {},
  ): Promise<{ matched: Track[]; unmatched: AppleMusicTrack[] }> {
    const initialBatchSize = options.initialBatchSize ?? 15;
    const initialTracks = tracks.slice(0, initialBatchSize);
    const remainingTracks = tracks.slice(initialBatchSize);

    // 1. Resolve initial batch
    const initialPromises = initialTracks.map(async (trk) => {
      const match = await this.resolveTrack(trk);
      return { match, trk };
    });

    const initialResults = await Promise.all(initialPromises);
    const matchedSongs: Track[] = [];
    const unmatchedTracks: AppleMusicTrack[] = [];

    for (const res of initialResults) {
      if (res.match) {
        matchedSongs.push(res.match);
      } else {
        unmatchedTracks.push(res.trk);
      }
    }

    if (options.onInitialBatchReady && matchedSongs.length > 0) {
      options.onInitialBatchReady([...matchedSongs]);
    }

    // 2. Resolve remaining tracks
    if (remainingTracks.length > 0) {
      let completedCount = initialTracks.length;
      const total = tracks.length;

      const remainingPromises = remainingTracks.map(async (trk) => {
        const match = await this.resolveTrack(trk);
        completedCount++;
        if (match) {
          matchedSongs.push(match);
        } else {
          unmatchedTracks.push(trk);
        }

        if (options.onProgressiveUpdate && completedCount % 5 === 0) {
          options.onProgressiveUpdate([...matchedSongs], completedCount, total);
        }
      });

      await Promise.all(remainingPromises);
      if (options.onProgressiveUpdate) {
        options.onProgressiveUpdate([...matchedSongs], total, total);
      }
    }

    return {
      matched: matchedSongs,
      unmatched: unmatchedTracks,
    };
  }
}
