/**
 * Apple Music Playlist Detail Page.
 *
 * Implements Ticket Web #2:
 * - Opens playlists by Apple Music ID (pl.xxx), apple:playlist:... or URL
 * - Renders original curator (Apple Music, Apple Music R&B, etc.)
 * - Automatically renders motion animated cover (HLS/video) via DetailHeader
 * - Enables saving / removing from library with + / ✓ button
 * - Provides Import to YouTube Music action with progress
 * - Progressively matches tracks for instant playback in ~1-1.5s
 */

import { ListPlus } from 'lucide-react';
import { useState } from 'react';
import { useParams } from 'react-router';
import { AppleMusicImportModal } from '@/components/music/AppleMusicImportModal';
import { DetailHeader, detailButton } from '@/components/music/DetailHeader';
import { playList, shuffleList } from '@/components/music/play';
import { LoadError } from '@/components/music/States';
import { TrackList } from '@/components/music/TrackList';
import { useApplePlaylistRows } from '@/data/apple/queries';
import { toggleApplePlaylistSaved, useIsApplePlaylistSaved } from '@/data/apple/savedPlaylists';
import type { HeaderInfo } from '@/data/music/types';
import { useTranslation } from '@/i18n';
import { useArtworkColor } from '@/lib/artworkColor';
import { usePageTint } from '@/lib/usePageTint';
import { PlaylistSkeleton } from '@/skeletons/PageSkeletons';
import { detailFooter } from './pageStyles';

export default function ApplePlaylistPage() {
  const { t } = useTranslation();
  const rawId = decodeURIComponent(useParams().id ?? '');
  const rows = useApplePlaylistRows(rawId);
  const [importModalOpen, setImportModalOpen] = useState(false);

  const playlist = rows.playlist;
  const isSaved = useIsApplePlaylistSaved(playlist?.id ?? rawId);

  usePageTint(useArtworkColor(playlist?.coverUrl));

  if (rows.status === 'error' && !rows.rows.length) {
    return <LoadError error={rows.error} onRetry={rows.retry} />;
  }

  if (!playlist || (rows.status === 'loading' && !rows.rows.length)) {
    return <PlaylistSkeleton />;
  }

  const playable = rows.rows.filter((t) => !t.unavailable);
  const missing = rows.rows.filter((t) => t.unavailable === 'missing');
  const total = rows.total || playlist.tracks.length;

  const meta = [
    `${total} ${total === 1 ? t('common.song') : t('common.songs')}`,
    rows.matching > 0
      ? t('apple.findingOnYt', { current: rows.rows.length - rows.matching, total: rows.rows.length })
      : null,
    rows.matching === 0 && missing.length > 0
      ? t('apple.notOnYt', { count: missing.length })
      : null,
  ]
    .filter(Boolean)
    .join(' • ');

  const headerInfo: HeaderInfo = {
    title: playlist.name,
    subtitle: playlist.curator || t('common.appleMusicPlaylist'),
    meta,
    description: playlist.description || null,
    thumbnail: playlist.coverUrl,
    artists: playlist.curator ? [{ name: playlist.curator, id: null }] : [{ name: 'Apple Music', id: null }],
    explicit: false,
    library: null,
    animatedArtworkUrl: playlist.animatedArtworkUrl,
  };

  const context = {
    source: {
      title: playlist.name,
      type: 'playlist' as const,
      id: `apple:playlist:${playlist.id}`,
    },
  };

  return (
    <>
      <DetailHeader
        info={headerInfo}
        canPlay={playable.length > 0}
        onPlay={() => playList(playable, 0, context)}
        onShuffle={() => shuffleList(playable, context)}
        isSaved={isSaved}
        onToggleSave={() => toggleApplePlaylistSaved(playlist)}
        extra={
          <button
            className={detailButton.circle}
            aria-label={t('apple.importToYouTubeMusic')}
            title={t('apple.importToYouTubeMusic')}
            onClick={() => setImportModalOpen(true)}
          >
            <ListPlus size={18} strokeWidth={2.2} />
          </button>
        }
      />

      <TrackList tracks={rows.rows} variant="playlist" source={context.source} />

      <footer className={detailFooter}>
        <p>{t('apple.footer')}</p>
      </footer>

      <AppleMusicImportModal
        playlist={playlist}
        rows={rows.rows}
        matching={rows.matching}
        open={importModalOpen}
        onClose={() => setImportModalOpen(false)}
      />
    </>
  );
}
