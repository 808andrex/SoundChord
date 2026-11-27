import type { MusicItem } from '@/data/music/types';
import type { AppleMusicEditorialItem } from './types';

/**
 * Converts an Apple Music editorial playlist to a unified MusicItem.
 * Preserves the original curator (subtitle), animated cover motion URL,
 * explicit flag, and adds the editorial badge.
 */
export function toAppleMusicItem(editorial: AppleMusicEditorialItem): MusicItem {
  return {
    kind: 'playlist',
    id: editorial.id,
    title: editorial.title,
    subtitle: editorial.subtitle || 'Apple Music',
    artists: [{ name: editorial.subtitle || 'Apple Music', id: null }],
    album: null,
    thumbnail: editorial.thumbnailUrl,
    wide: false,
    durationSec: null,
    explicit: !!editorial.isExplicit,
    animatedArtworkUrl: editorial.animatedArtworkUrl,
    badge: editorial.badge || 'EDITORIAL',
    isEditorial: true,
  };
}

/**
 * Merges Apple Music editorial playlists into existing YouTube Music playlists.
 * Prioritizes official Apple Music editorial playlists without duplicating by ID or normalized title,
 * and preserves YouTube Music playlists.
 */
export function mergePlaylists(appleItems: MusicItem[], ytPlaylists: MusicItem[]): MusicItem[] {
  const seenIds = new Set<string>();
  const seenTitles = new Set<string>();
  const merged: MusicItem[] = [];

  // Prioritize Apple Music editorial playlists
  for (const item of appleItems) {
    const norm = item.title.trim().toLowerCase();
    if (!seenIds.has(item.id)) {
      seenIds.add(item.id);
      seenTitles.add(norm);
      merged.push(item);
    }
  }

  // Complement with YouTube Music playlists without duplicate titles or IDs
  for (const item of ytPlaylists) {
    const norm = item.title.trim().toLowerCase();
    if (!seenIds.has(item.id) && !seenTitles.has(norm)) {
      seenIds.add(item.id);
      seenTitles.add(norm);
      merged.push(item);
    }
  }

  return merged;
}
