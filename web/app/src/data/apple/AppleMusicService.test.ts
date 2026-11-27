import { describe, expect, it, beforeEach } from 'vitest';
import { AppleMusicService } from './AppleMusicService';
import { clearAppleCache, getCached, setCached, buildCacheKey } from './cache';

describe('AppleMusicService', () => {
  beforeEach(() => {
    clearAppleCache();
  });

  describe('storefront', () => {
    it('returns default storefront of 2 lowercase letters or "us"', () => {
      const sf = AppleMusicService.defaultStorefront();
      expect(sf).toMatch(/^[a-z]{2}$/);
    });

    it('allows setting custom storefront', () => {
      AppleMusicService.setStorefront('mx');
      expect(AppleMusicService.defaultStorefront()).toBe('mx');

      AppleMusicService.setStorefront('ec');
      expect(AppleMusicService.defaultStorefront()).toBe('ec');
    });
  });

  describe('formatAppleArtworkUrl & isValidArtworkUrl', () => {
    it('properly formats Apple Music artwork template', () => {
      const template = 'https://is1-ssl.mzstatic.com/image/thumb/Music/v4/{w}x{h}bb.{f}';
      const formatted = AppleMusicService.formatAppleArtworkUrl(template, 600, 600, 'jpg');
      expect(formatted).toBe('https://is1-ssl.mzstatic.com/image/thumb/Music/v4/600x600bb.jpg');
    });

    it('removes {c} crop parameter when present', () => {
      const template = 'https://is1-ssl.mzstatic.com/image/thumb/Music/v4/{w}x{h}{c}.{f}';
      const formatted = AppleMusicService.formatAppleArtworkUrl(template, 1000, 1000, 'png');
      expect(formatted).toBe('https://is1-ssl.mzstatic.com/image/thumb/Music/v4/1000x1000.png');
    });

    it('returns raw url if already valid and lacks templates', () => {
      const url = 'https://is1-ssl.mzstatic.com/image/thumb/Music/v4/600x600bb.jpg';
      expect(AppleMusicService.formatAppleArtworkUrl(url)).toBe(url);
    });

    it('returns null for blank or invalid template URLs', () => {
      expect(AppleMusicService.formatAppleArtworkUrl(null)).toBeNull();
      expect(AppleMusicService.formatAppleArtworkUrl('')).toBeNull();
      expect(AppleMusicService.formatAppleArtworkUrl('http://insecure.com/{w}x{h}.jpg')).toBeNull();
      expect(AppleMusicService.formatAppleArtworkUrl('https://example.com/{unresolved}.jpg')).toBeNull();
    });

    it('validates artwork URLs strictly (Zero Grey Cards)', () => {
      expect(AppleMusicService.isValidArtworkUrl('https://is1.ssl.mzstatic.com/art.jpg')).toBe(true);
      expect(AppleMusicService.isValidArtworkUrl(null)).toBe(false);
      expect(AppleMusicService.isValidArtworkUrl('')).toBe(false);
      expect(AppleMusicService.isValidArtworkUrl('http://insecure.com/art.jpg')).toBe(false);
      expect(AppleMusicService.isValidArtworkUrl('https://example.com/{w}x{h}.jpg')).toBe(false);
    });
  });

  describe('extractMotionArtwork', () => {
    it('extracts square motion video and preview frame from editorialVideo', () => {
      const editorialVideo = {
        motionDetailSquare: {
          video: 'https://mvod.itunes.apple.com/square.m3u8',
          previewFrame: {
            url: 'https://is1.mzstatic.com/preview/{w}x{h}.jpg',
          },
        },
        motionTallVideo3x4: {
          video: 'https://mvod.itunes.apple.com/tall.m3u8',
        },
      };

      const { videoUrl, previewUrl } = AppleMusicService.extractMotionArtwork(editorialVideo);
      expect(videoUrl).toBe('https://mvod.itunes.apple.com/square.m3u8');
      expect(previewUrl).toBe('https://is1.mzstatic.com/preview/1080x1080.jpg');
    });

    it('falls back to other motion keys when square is missing', () => {
      const editorialVideo = {
        motionDetailTall: {
          hlsUrl: 'https://mvod.itunes.apple.com/tall.m3u8',
          previewFrame: {
            url: 'https://is1.mzstatic.com/tall/{w}x{h}.jpg',
          },
        },
      };

      const { videoUrl, previewUrl } = AppleMusicService.extractMotionArtwork(editorialVideo);
      expect(videoUrl).toBe('https://mvod.itunes.apple.com/tall.m3u8');
      expect(previewUrl).toBe('https://is1.mzstatic.com/tall/1080x1440.jpg');
    });

    it('returns nulls when editorialVideo is empty or missing', () => {
      expect(AppleMusicService.extractMotionArtwork(null)).toEqual({ videoUrl: null, previewUrl: null });
      expect(AppleMusicService.extractMotionArtwork({})).toEqual({ videoUrl: null, previewUrl: null });
    });
  });

  describe('parsePlaylistUrl', () => {
    it('parses full Apple Music playlist URLs with storefront', () => {
      const parsed1 = AppleMusicService.parsePlaylistUrl('https://music.apple.com/ec/playlist/dale-play/pl.075f88440e6c40e5b7222aa894458f33');
      expect(parsed1).toEqual({
        storefront: 'ec',
        playlistId: 'pl.075f88440e6c40e5b7222aa894458f33',
      });

      const parsed2 = AppleMusicService.parsePlaylistUrl('music.apple.com/us/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb');
      expect(parsed2).toEqual({
        storefront: 'us',
        playlistId: 'pl.f4d106fed2bd41149aaacabb233eb5eb',
      });
    });

    it('parses direct playlist IDs starting with pl.', () => {
      AppleMusicService.setStorefront('mx');
      const parsed = AppleMusicService.parsePlaylistUrl('pl.2b0e6e332fdf4b7a91164da3162127b5');
      expect(parsed).toEqual({
        storefront: 'mx',
        playlistId: 'pl.2b0e6e332fdf4b7a91164da3162127b5',
      });
    });

    it('returns null for invalid inputs', () => {
      expect(AppleMusicService.parsePlaylistUrl('')).toBeNull();
      expect(AppleMusicService.parsePlaylistUrl('https://youtube.com/playlist?list=123')).toBeNull();
      expect(AppleMusicService.parsePlaylistUrl('invalid_id')).toBeNull();
    });
  });

  describe('cache layer', () => {
    it('stores and retrieves cached items within TTL', () => {
      const key = buildCacheKey('editorial', 'ec', 'test-item');
      const data = { title: 'Hits Ecuador', count: 50 };

      setCached(key, data, 10_000);
      const retrieved = getCached<typeof data>(key);
      expect(retrieved).toEqual(data);
    });

    it('returns null for expired items', () => {
      const key = buildCacheKey('editorial', 'us', 'expired-item');
      setCached(key, { name: 'Old' }, -100); // negative TTL is already expired
      expect(getCached(key)).toBeNull();
    });
  });
});
