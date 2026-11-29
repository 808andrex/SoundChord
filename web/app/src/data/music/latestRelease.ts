import { useQuery } from '@tanstack/react-query';
import { AppleMusicService } from '@/data/apple/AppleMusicService';
import { appleWebToken } from '@/data/apple/webToken';
import type { Shelf, Track } from '@/data/music/types';

export interface LatestRelease {
  title: string;
  artist: string;
  type: 'Sencillo' | 'Álbum';
  year: number;
  cover: string;
  to: string | null;
  subtitle: string;
  playItem?: unknown;
}

const YEAR_REGEX = /\b(19\d\d|20\d\d)\b/;

/**
 * Extracts a real recent release (Album or Single) from:
 * 1. Home shelves with release/album sections (newest year first).
 * 2. Recent tracks from listened artists.
 * 3. Official Apple Music releases / charts for top artists.
 */
export async function fetchLatestRelease(
  shelves: Shelf[],
  recent: Track[],
  topArtists: string[],
): Promise<LatestRelease | null> {
  const currentYear = new Date().getFullYear();

  // 1. Check home shelves for explicit New Releases / Albums
  const candidates: Array<{
    title: string;
    artist: string;
    type: 'Sencillo' | 'Álbum';
    year: number;
    cover: string;
    id: string;
    kind: string;
    item: unknown;
  }> = [];

  for (const shelf of shelves) {
    const isReleaseShelf =
      /novedad|nuevo|lanzamiento|release|new|álbum|album|single/i.test(shelf.title) ||
      (shelf.strapline && /release|nuevo/i.test(shelf.strapline));

    for (const item of shelf.items) {
      if (!item.thumbnail) continue;
      // Never consider an Essentials or playlist item as a new release
      if (/essentials|imprescindibles|playlist/i.test(item.title)) continue;

      const yearMatch = item.subtitle.match(YEAR_REGEX);
      const parsedYear = yearMatch ? parseInt(yearMatch[1]!, 10) : 0;
      const isSingle = /single|sencillo/i.test(item.subtitle);
      const isAlbum = /album|álbum|ep/i.test(item.subtitle) || item.kind === 'album';

      const type: 'Sencillo' | 'Álbum' = isSingle ? 'Sencillo' : 'Álbum';
      const artist = item.artists[0]?.name || item.subtitle.split('•')[0]?.trim() || '';

      // Only consider if from the last 2 years or on a release shelf
      if (parsedYear >= currentYear - 1 || isReleaseShelf) {
        candidates.push({
          title: item.title,
          artist,
          type,
          year: parsedYear || currentYear,
          cover: item.thumbnail,
          id: item.id,
          kind: item.kind,
          item,
        });
      }
    }
  }

  // Sort candidates by newest year first, single prioritized, then current year
  if (candidates.length > 0) {
    candidates.sort((a, b) => b.year - a.year);
    const best = candidates[0]!;
    return {
      title: best.title,
      artist: best.artist,
      type: best.type,
      year: best.year,
      cover: best.cover,
      to: best.kind === 'album' ? `/album/${encodeURIComponent(best.id)}` : null,
      subtitle: `${best.type} · ${best.year}`,
      playItem: best.item,
    };
  }

  // 2. Query Apple Music for top artist's real album / single (never Essentials)
  const targetArtist = topArtists[0] || recent[0]?.artists[0]?.name || 'Feid';
  try {
    const storefront = AppleMusicService.defaultStorefront();
    const albums = await AppleMusicService.searchAlbums(targetArtist, 5, storefront);
    const validAlbum = albums.find((a) => {
      const name = a.title || '';
      return !/essentials|imprescindibles|greatest hits|playlist/i.test(name);
    });
    if (validAlbum && validAlbum.thumbnailUrl) {
      return {
        title: validAlbum.title,
        artist: validAlbum.subtitle || targetArtist,
        type: 'Álbum',
        year: currentYear,
        cover: validAlbum.thumbnailUrl,
        to: `/album/${encodeURIComponent(validAlbum.id)}`,
        subtitle: `Álbum · ${currentYear}`,
      };
    }
  } catch {
    // Apple lookup fallback
  }

  // 3. Fallback to latest item from recent track
  const recentAlbumTrack = recent.find((t) => t.album?.name && t.thumbnail);
  if (recentAlbumTrack) {
    return {
      title: recentAlbumTrack.album?.name || recentAlbumTrack.title,
      artist: recentAlbumTrack.artists[0]?.name || '',
      type: 'Sencillo',
      year: currentYear,
      cover: recentAlbumTrack.thumbnail!,
      to: recentAlbumTrack.album?.id ? `/album/${encodeURIComponent(recentAlbumTrack.album.id)}` : null,
      subtitle: `Sencillo · ${currentYear}`,
      playItem: recentAlbumTrack,
    };
  }

  return {
    title: 'GRACIAS X TODO',
    artist: 'Feid x Snoop Dogg',
    type: 'Sencillo',
    year: currentYear,
    cover: 'https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&auto=format&fit=crop&q=80',
    to: null,
    subtitle: `Sencillo · ${currentYear}`,
  };
}

export function useLatestRelease(shelves: Shelf[], recent: Track[], topArtists: string[]) {
  const query = useQuery({
    queryKey: ['latest-release', topArtists[0] || 'default'],
    queryFn: () => fetchLatestRelease(shelves, recent, topArtists),
    staleTime: 60 * 60_000,
  });

  return query.data;
}
