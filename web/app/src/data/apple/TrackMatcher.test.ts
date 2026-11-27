import { describe, expect, it } from 'vitest';
import { TrackMatcher } from './TrackMatcher';
import type { AppleMusicTrack } from './types';
import type { Track } from '@/data/music/types';

describe('TrackMatcher', () => {
  const sampleAppleTrack: AppleMusicTrack = {
    id: 'am_12345',
    title: 'Ojitos Lindos',
    artist: 'Bad Bunny & Bomba Estéreo',
    album: 'Un Verano Sin Ti',
    durationMs: 258000,
    durationSec: 258,
    coverUrl: 'https://is1.mzstatic.com/art.jpg',
    isExplicit: false,
  };

  it('creates pending Track placeholder with apple: id prefix', () => {
    const pending = TrackMatcher.pendingTrack(sampleAppleTrack);
    expect(pending.videoId).toBe('apple:am_12345');
    expect(pending.title).toBe('Ojitos Lindos');
    expect(pending.artists.map((a) => a.name)).toEqual(['Bad Bunny', 'Bomba Estéreo']);
    expect(pending.album?.name).toBe('Un Verano Sin Ti');
    expect(pending.durationSec).toBe(258);
    expect(pending.unavailable).toBe('matching');
  });

  it('converts YouTube Track to MatchCandidate accurately', () => {
    const ytTrack: Track = {
      videoId: 'yt_abc123',
      title: 'Ojitos Lindos',
      artists: [{ name: 'Bad Bunny', id: null }, { name: 'Bomba Estéreo', id: null }],
      album: { name: 'Un Verano Sin Ti', id: null },
      durationSec: 258,
      explicit: false,
      thumbnail: 'https://i.ytimg.com/vi/yt_abc123/hqdefault.jpg',
      index: null,
      plays: '1B plays',
    };

    const candidate = TrackMatcher.candidateOf(ytTrack);
    expect(candidate.title).toBe('Ojitos Lindos');
    expect(candidate.artist).toBe('Bad Bunny, Bomba Estéreo');
    expect(candidate.durationSec).toBe(258);
    expect(candidate.album).toBe('Un Verano Sin Ti');
  });

  it('discards unofficial noise candidates: interviews, covers, karaoke, tutorials', () => {
    const target = {
      title: 'Ojitos Lindos',
      artist: 'Bad Bunny',
      durationSec: 258,
    };

    const candidates: Track[] = [
      {
        videoId: '1',
        title: 'Bad Bunny - Ojitos Lindos (Interview on Spanish Radio)',
        artists: [{ name: 'Various', id: null }],
        album: null,
        durationSec: 600,
        explicit: false,
        thumbnail: null,
        index: null,
        plays: null,
      },
      {
        videoId: '2',
        title: 'Ojitos Lindos - Guitar Tutorial / Lesson',
        artists: [{ name: 'Guitar Master', id: null }],
        album: null,
        durationSec: 258,
        explicit: false,
        thumbnail: null,
        index: null,
        plays: null,
      },
      {
        videoId: '3',
        title: 'Ojitos Lindos (Karaoke Version - Sing King)',
        artists: [{ name: 'Sing King', id: null }],
        album: null,
        durationSec: 258,
        explicit: false,
        thumbnail: null,
        index: null,
        plays: null,
      },
      {
        videoId: '4',
        title: 'Ojitos Lindos (Official Audio)',
        artists: [{ name: 'Bad Bunny', id: null }, { name: 'Bomba Estéreo', id: null }],
        album: { name: 'Un Verano Sin Ti', id: null },
        durationSec: 258,
        explicit: false,
        thumbnail: 'https://i.ytimg.com/vi/4/hqdefault.jpg',
        index: null,
        plays: null,
      },
    ];

    const clean = TrackMatcher.filterCleanCandidates(candidates, target);
    expect(clean.length).toBe(1);
    expect(clean[0]!.videoId).toBe('4');
  });

  it('discards candidates with severe duration mismatch (> 90 seconds)', () => {
    const target = {
      title: 'As It Was',
      artist: 'Harry Styles',
      durationSec: 167,
    };

    const candidates: Track[] = [
      {
        videoId: 'long_vid',
        title: 'Harry Styles - As It Was (Extended 10-hour loop)',
        artists: [{ name: 'Harry Styles', id: null }],
        album: null,
        durationSec: 36000,
        explicit: false,
        thumbnail: null,
        index: null,
        plays: null,
      },
      {
        videoId: 'official',
        title: 'As It Was',
        artists: [{ name: 'Harry Styles', id: null }],
        album: { name: "Harry's House", id: null },
        durationSec: 167,
        explicit: false,
        thumbnail: null,
        index: null,
        plays: null,
      },
    ];

    const clean = TrackMatcher.filterCleanCandidates(candidates, target);
    expect(clean.length).toBe(1);
    expect(clean[0]!.videoId).toBe('official');
  });
});
