import { AppleMusicService } from '@/data/apple/AppleMusicService';
import type { AppleMusicEditorialItem } from '@/data/apple/types';
import type { MusicItem, Shelf } from '@/data/music/types';

export type MoodKind = 'energy' | 'relax' | 'focus' | 'chill' | 'feel_good';

export function getMoodByHour(hour: number): {
  kind: MoodKind;
  title: string;
  line: string;
} {
  if (hour >= 6 && hour < 11) {
    return {
      kind: 'energy',
      title: 'Energía',
      line: 'Canciones de alto voltaje para mantenerte en movimiento.',
    };
  }
  if (hour >= 11 && hour < 14) {
    return {
      kind: 'feel_good',
      title: 'Buen humor',
      line: 'Canciones alegres y optimistas para alegrar el día.',
    };
  }
  if (hour >= 14 && hour < 18) {
    return {
      kind: 'focus',
      title: 'Concentración',
      line: 'Música constante para mantenerte enfocado.',
    };
  }
  if (hour >= 18 && hour < 22) {
    return {
      kind: 'chill',
      title: 'Chill',
      line: 'Sonidos relajados para tomártelo con calma.',
    };
  }
  return {
    kind: 'relax',
    title: 'Relajarse',
    line: 'Sonidos suaves y tranquilos para bajar el ritmo.',
  };
}

/** Semilla horaria (1 hora) para rotación interna de las dos tarjetas de playlist destacada */
export function getCurrentHourSeed(date: Date = new Date()): number {
  return Math.floor(date.getTime() / 3_600_000);
}

/** Semilla cada 2 horas para rotación del orden del carrusel */
export function getCurrent2HourSeed(date: Date = new Date()): number {
  return Math.floor(date.getTime() / (2 * 3_600_000));
}

// ---------------------------------------------------------------------------
// 1. Tarjeta `Playlist destacada` #1 (Usuario + YouTube Music)
// ---------------------------------------------------------------------------

export interface UserYtPlaylistPoolItem {
  id: string;
  title: string;
  subtitle: string;
  cover: string;
  to: string | null;
  playItem?: MusicItem | null;
}

export const FALLBACK_USER_YT_PLAYLISTS: UserYtPlaylistPoolItem[] = [
  {
    id: 'RDTMAK5uy_kset8DisdE7LSD4TNJEVnkXMHIZ7zyBsU',
    title: 'Mi Supermix',
    subtitle: 'Playlist · YouTube Music · Mezcla infinita',
    cover: 'https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&auto=format&fit=crop&q=80',
    to: '/playlist/RDTMAK5uy_kset8DisdE7LSD4TNJEVnkXMHIZ7zyBsU',
  },
  {
    id: 'RDTMAK5uy_kvd8b_C7-iQn-w28kCffQ7b7GjZ883c48',
    title: 'Discover Mix',
    subtitle: 'Playlist · YouTube Music · Novedades para ti',
    cover: 'https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&auto=format&fit=crop&q=80',
    to: '/playlist/RDTMAK5uy_kvd8b_C7-iQn-w28kCffQ7b7GjZ883c48',
  },
  {
    id: 'PLrAl6s_x6h7g8a9b0c1d2e3f4',
    title: 'House pa la noche',
    subtitle: 'Playlist · Guardadas · 28 pistas',
    cover: 'https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&auto=format&fit=crop&q=80',
    to: '/playlist/PLrAl6s_x6h7g8a9b0c1d2e3f4',
  },
  {
    id: 'RDTMAK5uy_n_mix_party',
    title: 'Mi Mix 1',
    subtitle: 'Playlist · YouTube Music · Tus favoritas y más',
    cover: 'https://images.unsplash.com/photo-1492684223066-81342ee5ff30?w=600&auto=format&fit=crop&q=80',
    to: '/playlist/RDTMAK5uy_n_mix_party',
  },
];

export function isLikedMusicItem(item: { id?: string; title?: string }): boolean {
  const id = (item.id || '').toLowerCase();
  const title = (item.title || '').trim().toLowerCase();
  return (
    id === 'lm' ||
    id === 'vllm' ||
    title === 'música que me gusta' ||
    title === 'canciones que te gustan' ||
    title === 'liked music' ||
    title === 'tus me gusta'
  );
}

export function buildUserYtPlaylistPool(
  userPlaylists: MusicItem[],
  shelves: Shelf[] = [],
  userName: string = '',
  editorialEssentials: AppleMusicEditorialItem[] = [],
  historyArtists: string[] = [],
): UserYtPlaylistPoolItem[] {
  const pool: UserYtPlaylistPoolItem[] = [];
  const seenIds = new Set<string>();

  const artistLowerSet = new Set(
    historyArtists.map((a) => a.trim().toLowerCase()).filter(Boolean),
  );

  // 1. Playlists de la biblioteca del usuario (excluyendo "Música que me gusta" para no quedarse fija)
  for (const pl of userPlaylists) {
    if (!pl.id || isLikedMusicItem(pl) || seenIds.has(pl.id)) continue;
    seenIds.add(pl.id);
    const creator = userName || 'Tu biblioteca';
    const sub = pl.subtitle ? `Playlist · ${creator} · ${pl.subtitle}` : `Playlist · ${creator}`;
    pool.push({
      id: pl.id,
      title: pl.title,
      subtitle: sub,
      cover: pl.thumbnail || 'https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&auto=format&fit=crop&q=80',
      to: `/playlist/${encodeURIComponent(pl.id)}`,
      playItem: pl,
    });
  }

  // 2. Playlists "Essentials" de Apple Music para los artistas del usuario (ej. Fuerza Regida Essentials, Feid Essentials)
  for (const item of editorialEssentials) {
    if (!item.id || seenIds.has(item.id)) continue;
    if (!item.thumbnailUrl || !AppleMusicService.isValidArtworkUrl(item.thumbnailUrl)) continue;

    const titleLower = item.title.toLowerCase();
    // Filtro para que solo salgan playlists de artistas que le interesan al usuario según su gusto
    const matchesUserTaste =
      artistLowerSet.size === 0 ||
      Array.from(artistLowerSet).some((art) => titleLower.includes(art));

    if (matchesUserTaste) {
      seenIds.add(item.id);
      pool.push({
        id: item.id,
        title: item.title,
        subtitle: 'Playlist · Apple Music',
        cover: item.thumbnailUrl,
        to: `/apple/playlist/${encodeURIComponent(item.id)}`,
      });
    }
  }

  // 3. Playlists personalizadas de YouTube Music encontradas en shelves (Mi Mix, Supermix, Discover Mix, etc.)
  for (const shelf of shelves) {
    const shelfTitle = shelf.title.toLowerCase();
    const isMixShelf = shelfTitle.includes('mezcla') || shelfTitle.includes('mix') || shelfTitle.includes('para ti');
    for (const item of shelf.items) {
      if (item.kind !== 'playlist' || !item.id || seenIds.has(item.id)) continue;
      const titleLower = item.title.toLowerCase();
      const id = item.id;
      const isMix =
        isMixShelf ||
        id.startsWith('RDTMAK') ||
        id.startsWith('VLRDTMAK') ||
        id.startsWith('RD') ||
        titleLower.includes('mix') ||
        titleLower.includes('supermix') ||
        titleLower.includes('mezcla') ||
        titleLower.includes('discover');

      if (isMix && !isLikedMusicItem(item)) {
        seenIds.add(item.id);
        const sub = item.subtitle ? `Playlist · ${item.subtitle}` : 'Playlist · YouTube Music';
        pool.push({
          id: item.id,
          title: item.title,
          subtitle: sub,
          cover: item.thumbnail || 'https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&auto=format&fit=crop&q=80',
          to: `/playlist/${encodeURIComponent(item.id)}`,
          playItem: item,
        });
      }
    }
  }

  return pool.length > 0 ? pool : FALLBACK_USER_YT_PLAYLISTS;
}

export function getRotatingUserYtPlaylist(
  pool: UserYtPlaylistPoolItem[],
  currentHourSeed: number,
): UserYtPlaylistPoolItem {
  if (!pool.length) return FALLBACK_USER_YT_PLAYLISTS[0]!;
  const index = Math.abs(currentHourSeed) % pool.length;
  return pool[index]!;
}

// ---------------------------------------------------------------------------
// 2. Tarjeta `Playlist destacada` #2 (Apple Music Editorial)
// ---------------------------------------------------------------------------

export interface AppleEditorialCatalogItem {
  id: string;
  title: string;
  subtitle: string;
  cover: string;
  to: string;
}

export const OFFICIAL_APPLE_EDITORIAL_PLAYLISTS: AppleEditorialCatalogItem[] = [
  {
    id: 'pl.8e05c879331846b48a04870f7cfcb257',
    title: 'Éxitos de hoy',
    subtitle: 'Playlist · Apple Music',
    cover: 'https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&auto=format&fit=crop&q=80',
    to: '/apple/playlist/pl.8e05c879331846b48a04870f7cfcb257',
  },
  {
    id: 'pl.2b0e6e332fdf4b7a91164da3162127b5',
    title: 'Novedades Viernes',
    subtitle: 'Playlist · Apple Music',
    cover: 'https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&auto=format&fit=crop&q=80',
    to: '/apple/playlist/pl.2b0e6e332fdf4b7a91164da3162127b5',
  },
  {
    id: 'pl.74cf97ae33394c868038abebc73299c8',
    title: 'Hoy en música latina',
    subtitle: 'Playlist · Apple Music',
    cover: 'https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&auto=format&fit=crop&q=80',
    to: '/apple/playlist/pl.74cf97ae33394c868038abebc73299c8',
  },
  {
    id: 'pl.075f88440e6c40e5b7222aa894458f33',
    title: '¡Dale Play!',
    subtitle: 'Playlist · Apple Music',
    cover: 'https://images.unsplash.com/photo-1492684223066-81342ee5ff30?w=600&auto=format&fit=crop&q=80',
    to: '/apple/playlist/pl.075f88440e6c40e5b7222aa894458f33',
  },
  {
    id: 'pl.f40bfa156df749ea8ec66d744f4bfdc6',
    title: 'Regresa a la salsa romántica',
    subtitle: 'Playlist · Apple Music',
    cover: 'https://images.unsplash.com/photo-1465847899084-d164df4dedc6?w=600&auto=format&fit=crop&q=80',
    to: '/apple/playlist/pl.f40bfa156df749ea8ec66d744f4bfdc6',
  },
  {
    id: 'pl.075f88440e6c40e5b7222aa894458f33',
    title: 'La Fórmula',
    subtitle: 'Playlist · Apple Music',
    cover: 'https://images.unsplash.com/photo-1508700115892-45ecd05ae2ad?w=600&auto=format&fit=crop&q=80',
    to: '/apple/playlist/pl.075f88440e6c40e5b7222aa894458f33',
  },
  {
    id: 'pl.abe8ba42642d481e9e544d64f7dad32d',
    title: 'Rap Life',
    subtitle: 'Playlist · Apple Music',
    cover: 'https://images.unsplash.com/photo-1501386761578-eac5c94b800a?w=600&auto=format&fit=crop&q=80',
    to: '/apple/playlist/pl.abe8ba42642d481e9e544d64f7dad32d',
  },
];

export function buildAppleEditorialPool(
  forYouEditorial: AppleMusicEditorialItem[] = [],
): AppleEditorialCatalogItem[] {
  // Filtro estricto: EXCLUIR cualquier playlist de Essentials / Imprescindibles.
  // Aquí SOLO deben ir las playlists destacadas oficiales más importantes de Apple Music (Éxitos de hoy, Dale Play, etc.)
  const dynamicAppleItems: AppleEditorialCatalogItem[] = forYouEditorial
    .filter((item) => {
      if (!item.thumbnailUrl || !AppleMusicService.isValidArtworkUrl(item.thumbnailUrl)) return false;
      const titleLower = item.title.toLowerCase();
      // Excluir estrictamente esenciales / imprescindibles de esta tarjeta
      if (titleLower.includes('essentials') || titleLower.includes('imprescindibles')) return false;
      return true;
    })
    .map((item) => ({
      id: item.id,
      title: item.title,
      subtitle: 'Playlist · Apple Music',
      cover: item.thumbnailUrl!,
      to: `/apple/playlist/${encodeURIComponent(item.id)}`,
    }));

  if (dynamicAppleItems.length > 0) {
    // Si la API de Apple Music devolvió playlists editoriales activas, tienen prioridad
    const combined = [...dynamicAppleItems];
    for (const item of OFFICIAL_APPLE_EDITORIAL_PLAYLISTS) {
      if (!combined.some((c) => c.id === item.id || c.title.toLowerCase() === item.title.toLowerCase())) {
        combined.push(item);
      }
    }
    return combined;
  }

  return OFFICIAL_APPLE_EDITORIAL_PLAYLISTS;
}

export function getRotatingApplePlaylist(
  pool: AppleEditorialCatalogItem[],
  currentHourSeed: number,
): AppleEditorialCatalogItem {
  if (!pool.length) return OFFICIAL_APPLE_EDITORIAL_PLAYLISTS[0]!;
  const index = Math.abs(currentHourSeed) % pool.length;
  return pool[index]!;
}

// ---------------------------------------------------------------------------
// 3. Orden dinámico del carrusel cada 2 horas + Regla de viernes + Exclusión de artistas en index 0
// ---------------------------------------------------------------------------

export type HeroCardId =
  | 'personal_station'
  | 'new_music'
  | 'apple_editorial_playlist'
  | 'favorites'
  | 'user_yt_playlist'
  | 'discovery_station'
  | 'mood'
  | 'latest_release'
  | 'artist_collage_0'
  | 'artist_collage_1';

export interface HeroCardDefinition<T = unknown> {
  id: HeroCardId;
  node: T;
}

export const LEAD_CARD_CANDIDATE_IDS: HeroCardId[] = [
  'personal_station',
  'apple_editorial_playlist',
  'favorites',
  'mood',
  'discovery_station',
  'user_yt_playlist',
  'latest_release',
];

export function seededShuffle<T>(array: T[], seed: number): T[] {
  const result = [...array];
  let s = Math.abs(seed);
  const random = () => {
    s = (s * 1664525 + 1013904223) % 4294967296;
    return s / 4294967296;
  };
  for (let i = result.length - 1; i > 0; i--) {
    const j = Math.floor(random() * (i + 1));
    const temp = result[i]!;
    result[i] = result[j]!;
    result[j] = temp;
  }
  return result;
}

export function orderHeroCards<T>(
  cards: HeroCardDefinition<T>[],
  now: Date = new Date(),
  seed2Hours: number = getCurrent2HourSeed(now),
): HeroCardDefinition<T>[] {
  // Regla de viernes: Durante todo el viernes hasta las 22:00 (getDay() === 5 && getHours() < 22),
  // coloca obligatoriamente la tarjeta "Nueva música" en la primera posición (index 0).
  const isFridayBefore10Pm = now.getDay() === 5 && now.getHours() < 22;

  if (isFridayBefore10Pm) {
    const newMusicCard = cards.find((c) => c.id === 'new_music');
    const otherCards = cards.filter((c) => c.id !== 'new_music');
    const shuffledOthers = seededShuffle(otherCards, seed2Hours);
    return newMusicCard ? [newMusicCard, ...shuffledOthers] : shuffledOthers;
  }

  // Resto del tiempo: rotar la primera tarjeta (index 0) cada 2 horas entre:
  // - Estación del usuario (personal_station)
  // - Playlist destacada (apple_editorial_playlist o user_yt_playlist)
  // - Tus favoritos (favorites)
  // - Estado de ánimo (mood)
  // - Estación por descubrir (discovery_station)
  // - Nuevo lanzamiento (latest_release)
  //
  // RESTRICCIÓN ESTRICTA: Las tarjetas de emisoras de artistas ("Con [Artista]" / artist_collage)
  // NUNCA pueden ir en la primera tarjeta (index 0). Pueden ir en la segunda (index 1) o después.
  const eligibleLeads = cards.filter((c) => LEAD_CARD_CANDIDATE_IDS.includes(c.id));
  const leadCard =
    eligibleLeads.length > 0
      ? eligibleLeads[Math.abs(seed2Hours) % eligibleLeads.length]!
      : cards.find((c) => !c.id.startsWith('artist_collage')) ?? cards[0]!;

  const remainingCards = cards.filter((c) => c.id !== leadCard.id);
  const shuffledRemaining = seededShuffle(remainingCards, seed2Hours);

  return [leadCard, ...shuffledRemaining];
}
