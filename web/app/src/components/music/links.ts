import type { BrowseLink, MusicItem } from '@/data/music/types';

export function isAppleMusicId(id: string): boolean {
  return (
    id.startsWith('pl.') ||
    id.startsWith('apple:') ||
    id.includes('music.apple.com') ||
    id.startsWith('apple:playlist:')
  );
}

/** Where tapping an item goes; null for songs and videos, which play instead. */
export function hrefFor(item: Pick<MusicItem, 'kind' | 'id'> & { isEditorial?: boolean }): string | null {
  switch (item.kind) {
    case 'album':
      return `/album/${encodeURIComponent(item.id)}`;
    case 'playlist':
      if (item.isEditorial || isAppleMusicId(item.id)) {
        return `/apple/playlist/${encodeURIComponent(item.id)}`;
      }
      return `/playlist/${encodeURIComponent(item.id)}`;
    case 'spotify-playlist':
      return `/spotify/playlist/${encodeURIComponent(item.id)}`;
    case 'artist':
      return `/artist/${encodeURIComponent(item.id)}`;
    case 'podcast':
      return `/browse/${encodeURIComponent(item.id)}`;
    default:
      return null;
  }
}

export function artistHref(id: string | null): string | null {
  return id ? `/artist/${encodeURIComponent(id)}` : null;
}

export function albumHref(id: string | null): string | null {
  return id ? `/album/${encodeURIComponent(id)}` : null;
}

/** See All and mood/genre pages. Playlists open as playlists. */
export function browseHref(link: BrowseLink): string {
  if (link.browseId.startsWith('apple:playlist:') || link.browseId.startsWith('apple:') || link.browseId.startsWith('pl.')) {
    return `/apple/playlist/${encodeURIComponent(link.browseId)}`;
  }
  if (link.browseId.startsWith('VL')) return `/playlist/${encodeURIComponent(link.browseId)}`;
  if (link.browseId.startsWith('MPREb_')) return `/album/${encodeURIComponent(link.browseId)}`;
  if (link.browseId.startsWith('UC')) return `/artist/${encodeURIComponent(link.browseId)}`;
  const query = link.params ? `?params=${encodeURIComponent(link.params)}` : '';
  return `/browse/${encodeURIComponent(link.browseId)}${query}`;
}

export function formatDuration(seconds: number | null): string {
  if (seconds == null || !Number.isFinite(seconds)) return '';
  const s = Math.round(seconds);
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const sec = String(s % 60).padStart(2, '0');
  return h ? `${h}:${String(m).padStart(2, '0')}:${sec}` : `${m}:${sec}`;
}
