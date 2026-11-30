import { useMemo } from 'react';
import { ShelfView, trackItem } from '@/components/music/ShelfView';
import type { MusicItem, Shelf, Track } from '@/data/music/types';
import { useTranslation } from '@/i18n';

export interface HomeShelvesProps {
  shelves: Shelf[];
  recentTracks?: Track[];
  userPlaylists?: MusicItem[];
  userName?: string | null;
}

export type CanonicalShelfKey =
  | 'listen_again'
  | 'programs'
  | 'music_videos'
  | 'albums_singles'
  | 'quick_picks'
  | 'from_library'
  | 'discover_favorites'
  | 'daily_discover'
  | 'custom_mixes';

export const CANONICAL_KEYS: CanonicalShelfKey[] = [
  'listen_again',
  'programs',
  'music_videos',
  'albums_singles',
  'quick_picks',
  'from_library',
  'discover_favorites',
  'daily_discover',
  'custom_mixes',
];

export const CANONICAL_TITLES_ES: Record<CanonicalShelfKey, string> = {
  listen_again: 'Vuelve a escuchar',
  programs: 'Programas para ti',
  music_videos: 'Vídeos musicales nuevos',
  albums_singles: 'Álbumes y singles',
  quick_picks: 'Mixes de canciones',
  from_library: 'De tu biblioteca',
  discover_favorites: 'Nuevos descubrimientos y los favoritos de siempre',
  daily_discover: 'Tu descubrimiento diario',
  custom_mixes: 'Mixes personalizados',
};

export const CANONICAL_TITLES_EN: Record<CanonicalShelfKey, string> = {
  listen_again: 'Listen again',
  programs: 'Shows for you',
  music_videos: 'New music videos',
  albums_singles: 'Albums & singles',
  quick_picks: 'Quick picks',
  from_library: 'From your library',
  discover_favorites: 'Fresh finds, old favorites',
  daily_discover: 'Daily discover',
  custom_mixes: 'Mixed for you',
};

/** Shelves explicitly excluded from the home feed (e.g. "De la comunidad" / "From the community"). */
export function isExcludedShelf(shelf: Shelf): boolean {
  const title = shelf.title.trim().toLowerCase();
  return (
    title === 'de la comunidad' ||
    title === 'from the community' ||
    title.includes('de la comunidad') ||
    title.includes('from the community')
  );
}

/** Checks whether a shelf represents radio stations (EMISORA) so it is never confused with music videos. */
export function isStationShelf(shelf: Shelf): boolean {
  const strapline = (shelf.strapline ?? '').trim().toLowerCase();
  const title = shelf.title.trim().toLowerCase();

  if (
    strapline.includes('emisora') ||
    strapline.includes('station') ||
    strapline.includes('radio')
  ) {
    return true;
  }

  if (
    title.includes('inicia una radio') ||
    title.includes('start a radio') ||
    title.includes('radio a partir') ||
    title === 'emisoras' ||
    title === 'estaciones' ||
    title.includes('radio stations')
  ) {
    return true;
  }

  const firstItem = shelf.items[0];
  if (
    firstItem &&
    (firstItem.title.toLowerCase().includes('station') ||
      firstItem.subtitle.toLowerCase().includes('usuario') ||
      firstItem.subtitle.toLowerCase().includes('listener'))
  ) {
    return true;
  }

  return false;
}

/** Classifies a shelf into one of the canonical YouTube Music home sections. */
export function classifyShelf(shelf: Shelf): CanonicalShelfKey | null {
  const title = shelf.title.trim().toLowerCase();

  // 1. Vuelve a escuchar / Vuelve a escucharlo / Listen again
  if (
    title === 'listen again' ||
    title === 'volver a escuchar' ||
    title === 'vuelve a escuchar' ||
    title === 'vuelve a escucharlo' ||
    title === 'escuchar de nuevo' ||
    title === 'recently played' ||
    title === 'reproducido recientemente' ||
    title === 'recent activity' ||
    title === 'recents'
  ) {
    return 'listen_again';
  }

  // 2. Programas para ti / Shows for you / Podcasts
  if (
    title === 'programas para ti' ||
    title === 'programas' ||
    title === 'shows for you' ||
    title === 'podcasts' ||
    title === 'podcast' ||
    title === 'episodios para ti' ||
    title === 'episodes for you' ||
    title.includes('programas') ||
    title.includes('podcasts') ||
    title.includes('episodios')
  ) {
    return 'programs';
  }

  // 3. Vídeos musicales nuevos / New music videos (MUST NOT be a station shelf!)
  if (
    !isStationShelf(shelf) &&
    (title === 'vídeos musicales nuevos' ||
      title === 'videos musicales nuevos' ||
      title === 'nuevos vídeos musicales' ||
      title === 'nuevos videos musicales' ||
      title === 'new music videos' ||
      title === 'vídeos musicales' ||
      title === 'videos musicales' ||
      title === 'music videos' ||
      title === 'vídeos musicales recomendados' ||
      title === 'videos musicales recomendados' ||
      title === 'recommended music videos' ||
      title === 'mejores vídeos musicales' ||
      title === 'top music videos' ||
      title.includes('vídeos musicales') ||
      title.includes('videos musicales') ||
      title.includes('music videos'))
  ) {
    return 'music_videos';
  }

  // 5. Álbumes y singles / Albums & singles
  if (
    title === 'albums & singles' ||
    title === 'albums and singles' ||
    title === 'new albums & singles' ||
    title === 'new albums and singles' ||
    title === 'álbumes y singles' ||
    title === 'álbumes y sencillos' ||
    title === 'nuevos álbumes y sencillos' ||
    title === 'nuevos álbumes y singles' ||
    title === 'new releases' ||
    title === 'nuevos lanzamientos' ||
    title === 'singles & eps' ||
    title === 'singles and eps' ||
    title === 'sencillos y eps' ||
    title === 'recommended albums' ||
    title === 'álbumes recomendados'
  ) {
    return 'albums_singles';
  }

  // 6. Mixes de canciones / Quick picks
  if (
    shelf.layout === 'tracks' ||
    title === 'quick picks' ||
    title === 'quick picks for you' ||
    title === 'selección rápida' ||
    title === 'mixes de canciones' ||
    title === 'mixes de canciones para ti' ||
    title === 'song mixes'
  ) {
    return 'quick_picks';
  }

  // 7. De tu biblioteca / From your library
  if (
    title === 'from your library' ||
    title === 'in your library' ||
    title === 'your library' ||
    title === 'de tu biblioteca' ||
    title === 'desde tu biblioteca' ||
    title === 'tu biblioteca'
  ) {
    return 'from_library';
  }

  // 8. Nuevos descubrimientos y los favoritos de siempre / Fresh finds, old favorites
  if (
    title === 'fresh finds, old favorites' ||
    title === 'fresh finds and old favorites' ||
    title === 'fresh finds' ||
    title === 'novedades y favoritos' ||
    title === 'nuevos descubrimientos y los favoritos de siempre' ||
    title === 'favoritos olvidados' ||
    title === 'forgotten favorites' ||
    title.includes('favoritos de siempre') ||
    title.includes('fresh finds') ||
    title.includes('forgotten')
  ) {
    return 'discover_favorites';
  }

  // 9. Tu descubrimiento diario / Daily discover
  if (
    title === 'daily discover' ||
    title === 'your daily discover' ||
    title === 'tu descubrimiento diario' ||
    title === 'descubrimiento diario' ||
    title === 'descubrimientos diarios' ||
    title.includes('descubrimiento diario') ||
    title.includes('daily discover')
  ) {
    return 'daily_discover';
  }

  // 10. Mixes personalizados / Mixed for you
  if (
    title === 'mixed for you' ||
    title === 'personalized mixes' ||
    title === 'custom mixes' ||
    title === 'your mixes' ||
    title === 'mezclado para ti' ||
    title === 'mixes para ti' ||
    title === 'mixes personalizados' ||
    title === 'tus mixes' ||
    title.includes('mixed for you') ||
    title.includes('mixes personalizados') ||
    title.includes('mezclado para ti')
  ) {
    return 'custom_mixes';
  }

  return null;
}

export interface ProcessedShelf {
  shelf: Shelf;
  subtitleOverride?: string | null;
}

export function organizeHomeShelves({
  shelves,
  recentTracks = [],
  userPlaylists = [],
  userName,
  isSpanish = true,
}: {
  shelves: Shelf[];
  recentTracks?: Track[];
  userPlaylists?: MusicItem[];
  userName?: string | null;
  isSpanish?: boolean;
}): ProcessedShelf[] {
  const slotMap = new Map<CanonicalShelfKey, Shelf>();
  const remaining: Shelf[] = [];

  // Classify incoming shelves (ignoring explicitly excluded ones like "De la comunidad")
  for (const shelf of shelves) {
    if (isExcludedShelf(shelf)) continue;
    const key = classifyShelf(shelf);
    if (key && !slotMap.has(key)) {
      slotMap.set(key, shelf);
    } else {
      remaining.push(shelf);
    }
  }

  // Fallback for "Vuelve a escuchar" if not present in feed but recent tracks exist
  if (!slotMap.has('listen_again') && recentTracks.length > 0) {
    slotMap.set('listen_again', {
      title: isSpanish ? CANONICAL_TITLES_ES.listen_again : CANONICAL_TITLES_EN.listen_again,
      strapline: userName || null,
      layout: 'square',
      items: recentTracks.slice(0, 20).map(trackItem),
      seeAll: { browseId: 'FEmusic_history', params: null },
    });
  }

  // Fallback for "De tu biblioteca" if not present in feed but user playlists exist
  if (!slotMap.has('from_library') && userPlaylists.length > 0) {
    slotMap.set('from_library', {
      title: isSpanish ? CANONICAL_TITLES_ES.from_library : CANONICAL_TITLES_EN.from_library,
      strapline: null,
      layout: 'square',
      items: userPlaylists,
      seeAll: { browseId: 'FEmusic_library_playlists', params: null },
    });
  }

  const result: ProcessedShelf[] = [];

  // Assemble canonical shelves in exact order
  for (const key of CANONICAL_KEYS) {
    const shelf = slotMap.get(key);
    if (!shelf || !shelf.items.length) continue;

    let title = isSpanish ? CANONICAL_TITLES_ES[key] : CANONICAL_TITLES_EN[key];

    switch (key) {
      case 'listen_again': {
        // If the original title was "Vuelve a escucharlo", preserve it
        if (shelf.title.trim().toLowerCase().includes('escucharlo')) {
          title = 'Vuelve a escucharlo';
        }
        const subtitle = userName || shelf.strapline || null;
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'square',
          },
          subtitleOverride: subtitle,
        });
        break;
      }

      case 'programs': {
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'square',
          },
          subtitleOverride: shelf.strapline || null,
        });
        break;
      }

      case 'music_videos': {
        // 16:9 panoramic cards, ensure wide: true on all items
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'video',
            items: shelf.items.map((item) => ({ ...item, wide: true })),
          },
          subtitleOverride: null, // Music videos have no strapline override like EMISORA
        });
        break;
      }

      case 'albums_singles': {
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'square',
          },
        });
        break;
      }

      case 'quick_picks': {
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'tracks',
          },
        });
        break;
      }

      case 'from_library': {
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'square',
          },
        });
        break;
      }

      case 'discover_favorites': {
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'square',
          },
        });
        break;
      }

      case 'daily_discover': {
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'square',
          },
        });
        break;
      }

      case 'custom_mixes': {
        result.push({
          shelf: {
            ...shelf,
            title,
            layout: 'square',
          },
        });
        break;
      }
    }
  }

  // Append remaining shelves from YouTube Music (such as Radio Station shelves)
  const seenTitles = new Set(result.map((p) => p.shelf.title.trim().toLowerCase()));
  for (const shelf of remaining) {
    const norm = shelf.title.trim().toLowerCase();
    if (!seenTitles.has(norm)) {
      seenTitles.add(norm);
      result.push({ shelf });
    }
  }

  return result;
}

/**
 * Organizes YouTube Music home feed shelves in the exact mobile order:
 * 1. Vuelve a escuchar (square rounded cards + user subtitle)
 * 2. Programas para ti (podcasts and shows)
 * 3. De la comunidad (community playlists)
 * 4. Vídeos musicales nuevos (16:9 panoramic cards with video thumbnail, views, play badge)
 * 5. Álbumes y singles (square carousel with single/album subtitle)
 * 6. Mixes de canciones (paginated horizontal columns of 4 songs each)
 * 7. De tu biblioteca (user playlists with Owner • N tracks)
 * 8. Nuevos descubrimientos y los favoritos de siempre (archive & liked mixes)
 * 9. Tu descubrimiento diario (daily personalized recommendation cards)
 * 10. Mixes personalizados (My Mix 1..6 with artists)
 * Followed by any remaining shelves from the feed (e.g. Radio Stations).
 */
export function HomeShelves({ shelves, recentTracks = [], userPlaylists = [], userName }: HomeShelvesProps) {
  const { language } = useTranslation();
  const isSpanish = language === 'es';

  const processed = useMemo(
    () =>
      organizeHomeShelves({
        shelves,
        recentTracks,
        userPlaylists,
        userName,
        isSpanish,
      }),
    [shelves, recentTracks, userPlaylists, userName, isSpanish],
  );

  return (
    <>
      {processed.map(({ shelf, subtitleOverride }, i) => (
        <ShelfView
          key={`${shelf.title}-${i}`}
          shelf={shelf}
          subtitleOverride={subtitleOverride}
        />
      ))}
    </>
  );
}
