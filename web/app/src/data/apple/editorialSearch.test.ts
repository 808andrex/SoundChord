import { describe, expect, it } from 'vitest';
import { hrefFor, isAppleMusicId } from '@/components/music/links';
import { AppleMusicService } from '@/data/apple/AppleMusicService';
import type { AppleMusicEditorialItem } from '@/data/apple/types';
import type { MusicItem } from '@/data/music/types';
import { mergePlaylists, toAppleMusicItem } from './editorialSearch';

describe('editorialSearch - Ticket #72: Apple Music Editorial Playlists in Search', () => {
  const sampleEditorialItem: AppleMusicEditorialItem = {
    id: 'pl.2b0e6e332fdf4b7a91164da3162127b5',
    title: 'Éxitos Pop',
    subtitle: 'Apple Music Pop',
    description: 'Los mayores éxitos del pop en español e internacional.',
    thumbnailUrl: 'https://is1-ssl.mzstatic.com/image/thumb/Music/v4/600x600bb.jpg',
    wideImageUrl: 'https://is1-ssl.mzstatic.com/image/thumb/Music/v4/1200x675bb.jpg',
    badge: 'EDITORIAL',
    kind: 'playlist',
    isExplicit: false,
    storefront: 'us',
    animatedArtworkUrl: 'https://video-ssl.itunes.apple.com/motion/pop.m3u8',
  };

  const sampleYtPlaylist: MusicItem = {
    kind: 'playlist',
    id: 'VLPL1234567890abcdef',
    title: 'Top Hits 2026',
    subtitle: 'YouTube Music',
    artists: [{ name: 'YouTube Music', id: null }],
    album: null,
    thumbnail: 'https://lh3.googleusercontent.com/yt-thumb.jpg',
    wide: false,
    durationSec: null,
    explicit: false,
  };

  describe('toAppleMusicItem mapping', () => {
    it('correctly maps AppleMusicEditorialItem to MusicItem with curator and editorial badge', () => {
      const musicItem = toAppleMusicItem(sampleEditorialItem);

      expect(musicItem.kind).toBe('playlist');
      expect(musicItem.id).toBe(sampleEditorialItem.id);
      expect(musicItem.title).toBe('Éxitos Pop');
      expect(musicItem.subtitle).toBe('Apple Music Pop'); // original curator preserved
      expect(musicItem.artists[0]?.name).toBe('Apple Music Pop');
      expect(musicItem.thumbnail).toBe(sampleEditorialItem.thumbnailUrl);
      expect(musicItem.badge).toBe('EDITORIAL');
      expect(musicItem.isEditorial).toBe(true);
      expect(musicItem.animatedArtworkUrl).toBe(sampleEditorialItem.animatedArtworkUrl);
      expect(musicItem.explicit).toBe(false);
    });

    it('falls back to "Apple Music" if subtitle is empty', () => {
      const itemWithoutSubtitle: AppleMusicEditorialItem = {
        ...sampleEditorialItem,
        subtitle: '',
      };
      const musicItem = toAppleMusicItem(itemWithoutSubtitle);
      expect(musicItem.subtitle).toBe('Apple Music');
      expect(musicItem.artists[0]?.name).toBe('Apple Music');
    });
  });

  describe('mergePlaylists', () => {
    it('prioritizes Apple Music editorial playlists and appends YouTube playlists without breaking existing ones', () => {
      const appleItem = toAppleMusicItem(sampleEditorialItem);
      const merged = mergePlaylists([appleItem], [sampleYtPlaylist]);

      expect(merged).toHaveLength(2);
      expect(merged[0]?.id).toBe(sampleEditorialItem.id);
      expect(merged[0]?.isEditorial).toBe(true);
      expect(merged[1]?.id).toBe(sampleYtPlaylist.id);
      expect(merged[1]?.isEditorial).toBeUndefined();
    });

    it('deduplicates identical IDs', () => {
      const appleItem = toAppleMusicItem(sampleEditorialItem);
      const duplicateItem = { ...appleItem };

      const merged = mergePlaylists([appleItem, duplicateItem], []);
      expect(merged).toHaveLength(1);
    });

    it('deduplicates case-insensitive title collisions in favor of Apple Music editorial version', () => {
      const appleItem = toAppleMusicItem(sampleEditorialItem); // Title: "Éxitos Pop"
      const ytDuplicateTitle: MusicItem = {
        kind: 'playlist',
        id: 'VL_different_id_same_title',
        title: 'éxitos pop ', // same normalized title
        subtitle: 'Community Creator',
        artists: [{ name: 'Community Creator', id: null }],
        album: null,
        thumbnail: 'https://lh3.googleusercontent.com/dup.jpg',
        wide: false,
        durationSec: null,
        explicit: false,
      };

      const merged = mergePlaylists([appleItem], [ytDuplicateTitle]);
      expect(merged).toHaveLength(1);
      expect(merged[0]?.id).toBe(sampleEditorialItem.id);
      expect(merged[0]?.isEditorial).toBe(true);
    });

    it('preserves distinct YouTube Music playlists when Apple Music search returns empty', () => {
      const merged = mergePlaylists([], [sampleYtPlaylist]);
      expect(merged).toHaveLength(1);
      expect(merged[0]?.id).toBe(sampleYtPlaylist.id);
    });
  });

  describe('Navigation: isAppleMusicId & hrefFor', () => {
    it('identifies Apple Music playlist IDs (pl.xxx, apple:playlist:...)', () => {
      expect(isAppleMusicId('pl.2b0e6e332fdf4b7a91164da3162127b5')).toBe(true);
      expect(isAppleMusicId('pl.u-12345')).toBe(true);
      expect(isAppleMusicId('apple:playlist:pl.2b0e6e332fdf4b7a91164da3162127b5')).toBe(true);
      expect(isAppleMusicId('apple:pl.2b0e6e332fdf4b7a91164da3162127b5')).toBe(true);
      expect(isAppleMusicId('https://music.apple.com/us/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb')).toBe(true);
      expect(isAppleMusicId('VLPL1234567890abcdef')).toBe(false);
    });

    it('generates direct /apple/playlist/:id links for Apple Music playlists', () => {
      const appleMusicItem = toAppleMusicItem(sampleEditorialItem);
      const href = hrefFor(appleMusicItem);
      expect(href).toBe(`/apple/playlist/${encodeURIComponent(sampleEditorialItem.id)}`);
    });

    it('generates standard /playlist/:id links for YouTube Music playlists', () => {
      const href = hrefFor(sampleYtPlaylist);
      expect(href).toBe(`/playlist/${encodeURIComponent(sampleYtPlaylist.id)}`);
    });
  });

  describe('AppleMusicService.parsePlaylistUrl with extended prefixes', () => {
    it('parses direct pl.xxx ID', () => {
      const parsed = AppleMusicService.parsePlaylistUrl('pl.2b0e6e332fdf4b7a91164da3162127b5');
      expect(parsed).not.toBeNull();
      expect(parsed?.playlistId).toBe('pl.2b0e6e332fdf4b7a91164da3162127b5');
    });

    it('parses apple:playlist: prefix', () => {
      const parsed = AppleMusicService.parsePlaylistUrl('apple:playlist:pl.2b0e6e332fdf4b7a91164da3162127b5');
      expect(parsed).not.toBeNull();
      expect(parsed?.playlistId).toBe('pl.2b0e6e332fdf4b7a91164da3162127b5');
    });

    it('parses apple:playlist:storefront:id format', () => {
      const parsed = AppleMusicService.parsePlaylistUrl('apple:playlist:mx:pl.2b0e6e332fdf4b7a91164da3162127b5');
      expect(parsed).not.toBeNull();
      expect(parsed?.storefront).toBe('mx');
      expect(parsed?.playlistId).toBe('pl.2b0e6e332fdf4b7a91164da3162127b5');
    });

    it('parses full Apple Music URL', () => {
      const parsed = AppleMusicService.parsePlaylistUrl(
        'https://music.apple.com/es/playlist/éxitos-españa/pl.2b0e6e332fdf4b7a91164da3162127b5'
      );
      expect(parsed).not.toBeNull();
      expect(parsed?.storefront).toBe('es');
      expect(parsed?.playlistId).toBe('pl.2b0e6e332fdf4b7a91164da3162127b5');
    });
  });
});
