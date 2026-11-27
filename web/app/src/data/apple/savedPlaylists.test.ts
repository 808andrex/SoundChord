// @vitest-environment happy-dom
import { describe, expect, it, beforeEach } from 'vitest';
import {
  getSavedApplePlaylists,
  isApplePlaylistSaved,
  removeApplePlaylist,
  saveApplePlaylist,
  toggleApplePlaylistSaved,
} from './savedPlaylists';
import type { AppleMusicPlaylist } from './types';

describe('savedPlaylists', () => {
  beforeEach(() => {
    if (typeof window !== 'undefined' && window.localStorage) {
      window.localStorage.clear();
    }
  });

  const samplePlaylist: AppleMusicPlaylist = {
    id: 'pl.2b0e6e332fdf4b7a91164da3162127b5',
    name: 'New Music Daily',
    description: 'Fresh tracks daily',
    curator: 'Apple Music',
    coverUrl: 'https://is1.mzstatic.com/art.jpg',
    animatedArtworkUrl: 'https://mvod.apple.com/square.m3u8',
    tracks: [],
    storefront: 'us',
    trackCount: 50,
  };

  it('saves an Apple Music playlist to the library preserving curator and motion cover', () => {
    saveApplePlaylist(samplePlaylist);
    expect(isApplePlaylistSaved(samplePlaylist.id)).toBe(true);

    const saved = getSavedApplePlaylists();
    expect(saved.length).toBe(1);
    expect(saved[0]!.title).toBe('New Music Daily');
    expect(saved[0]!.curator).toBe('Apple Music');
    expect(saved[0]!.animatedArtworkUrl).toBe('https://mvod.apple.com/square.m3u8');
    expect(saved[0]!.trackCount).toBe(50);
  });

  it('removes a saved Apple Music playlist from the library', () => {
    saveApplePlaylist(samplePlaylist);
    expect(isApplePlaylistSaved(samplePlaylist.id)).toBe(true);

    removeApplePlaylist(samplePlaylist.id);
    expect(isApplePlaylistSaved(samplePlaylist.id)).toBe(false);
    expect(getSavedApplePlaylists().length).toBe(0);
  });

  it('toggles saved status', () => {
    const newState1 = toggleApplePlaylistSaved(samplePlaylist);
    expect(newState1).toBe(true);
    expect(isApplePlaylistSaved(samplePlaylist.id)).toBe(true);

    const newState2 = toggleApplePlaylistSaved(samplePlaylist);
    expect(newState2).toBe(false);
    expect(isApplePlaylistSaved(samplePlaylist.id)).toBe(false);
  });

  it('handles ID prefixes cleanly (e.g. apple:playlist:us:pl.xxx)', () => {
    saveApplePlaylist(samplePlaylist);
    expect(isApplePlaylistSaved('apple:playlist:us:pl.2b0e6e332fdf4b7a91164da3162127b5')).toBe(true);
    expect(isApplePlaylistSaved('apple:pl.2b0e6e332fdf4b7a91164da3162127b5')).toBe(true);
  });

  it('guarantees referential stability for useSyncExternalStore (prevents infinite re-render loops)', () => {
    const ref1 = getSavedApplePlaylists();
    const ref2 = getSavedApplePlaylists();
    expect(ref1).toBe(ref2);

    saveApplePlaylist(samplePlaylist);
    const ref3 = getSavedApplePlaylists();
    const ref4 = getSavedApplePlaylists();
    expect(ref3).toBe(ref4);
    expect(ref3).not.toBe(ref1);
  });
});
