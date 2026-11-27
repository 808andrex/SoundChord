/**
 * Frosted Liquid Glass modal for importing Apple Music playlists into YouTube Music.
 * Ports the visual style and user experience of AppleMusicImportAlert from mobile:
 * - Frosted glass card with squircle preview
 * - Original curator and animated artwork badge
 * - Real-time progress bar of track matching
 * - Unmatched tracks breakdown
 * - YouTube Music playlist creation
 */

import { useMutation } from '@tanstack/react-query';
import { Film, ListMusic, Music, X } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { createPlaylist } from '@/data/music/api';
import { useSignedIn } from '@/data/music/queries';
import type { AppleMusicPlaylist } from '@/data/apple/types';
import type { Track } from '@/data/music/types';
import { useTranslation } from '@/i18n';
import { Artwork } from './Artwork';

interface AppleMusicImportModalProps {
  playlist: AppleMusicPlaylist;
  rows: Track[];
  matching: number;
  open: boolean;
  onClose: () => void;
}

export function AppleMusicImportModal({
  playlist,
  rows,
  matching,
  open,
  onClose,
}: AppleMusicImportModalProps) {
  const { t } = useTranslation();
  const ytSignedIn = useSignedIn();
  const navigate = useNavigate();

  const [playlistTitle, setPlaylistTitle] = useState(playlist.name);
  const playable = rows.filter((r) => !r.unavailable);
  const missing = rows.filter((r) => r.unavailable === 'missing');
  const total = rows.length || playlist.tracks.length;
  const ready = matching === 0;

  const create = useMutation({
    mutationFn: () =>
      createPlaylist(
        playlistTitle.trim() || playlist.name,
        playable.map((t) => t.videoId),
        `Imported from Apple Music (${playlist.curator || 'Apple Music'}) with SoundChord`,
      ),
    onSuccess: (playlistId) => {
      onClose();
      navigate(`/playlist/${encodeURIComponent(`VL${playlistId}`)}`);
    },
  });

  if (!open) return null;

  const progressPercent = total > 0 ? Math.round(((total - matching) / total) * 100) : 0;

  return (
    <div
      className="fixed inset-0 z-(--z-web-chrome) flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm animate-fade-in"
      onClick={onClose}
    >
      <div
        className="relative w-full max-w-[340px] rounded-[16px] glass-material p-5 shadow-glass text-primary animate-pop-in"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Close icon */}
        <button
          className="absolute top-4 right-4 grid size-7 place-items-center rounded-full text-secondary hover:bg-quinary hover:text-primary"
          onClick={onClose}
          aria-label={t('common.close')}
        >
          <X size={16} />
        </button>

        {/* Header */}
        <div className="text-center mb-4">
          <h2 className="type-title-2 font-semibold">
            {t('apple.importModalTitle')}
          </h2>
          <p className="mt-1 type-callout text-secondary leading-snug">
            {ytSignedIn
              ? t('apple.importModalSubtitle')
              : t('library.signInToSeeLibrary')}
          </p>
        </div>

        {/* Preview Card */}
        <div className="flex items-center gap-3 p-3 rounded-[12px] bg-quinary/60 mb-4">
          <div className="relative size-14 shrink-0 rounded-[10px] overflow-hidden bg-quaternary">
            {playlist.coverUrl ? (
              <Artwork src={playlist.coverUrl} displayWidth={56} radius="10px" eager />
            ) : (
              <div className="grid size-full place-items-center text-secondary">
                <Music size={22} />
              </div>
            )}
          </div>
          <div className="min-w-0 flex-1">
            <h3 className="type-body-emphasized truncate">{playlist.name}</h3>
            <p className="type-callout text-secondary truncate">
              {playlist.curator || 'Apple Music'}
            </p>
            <div className="flex items-center gap-2 mt-1">
              <span className="type-caption text-secondary">
                {total} {total === 1 ? t('common.song') : t('common.songs')}
              </span>
              {playlist.animatedArtworkUrl && (
                <span className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded-[4px] bg-key/15 text-key type-[700_9px/11px] uppercase tracking-wider">
                  <Film size={10} />
                  <span>{t('apple.motionArtwork')}</span>
                </span>
              )}
            </div>
          </div>
        </div>

        {/* Progress or Input */}
        {!ready ? (
          <div className="mb-4">
            <div className="flex justify-between type-caption text-secondary mb-1.5">
              <span>{t('apple.findingOnYt', { current: total - matching, total })}</span>
              <span>{progressPercent}%</span>
            </div>
            <div className="h-1.5 w-full bg-quaternary rounded-full overflow-hidden">
              <div
                className="h-full bg-key transition-all duration-300 ease-out rounded-full"
                style={{ width: `${progressPercent}%` }}
              />
            </div>
          </div>
        ) : (
          <div className="mb-4">
            <label className="block type-caption text-secondary mb-1">
              {t('common.playlistTitle')}
            </label>
            <input
              type="text"
              value={playlistTitle}
              onChange={(e) => setPlaylistTitle(e.target.value)}
              className="w-full h-9 px-3 rounded-[8px] bg-quinary border border-quaternary type-body text-primary focus:outline-none focus:border-key"
              placeholder={playlist.name}
            />
          </div>
        )}

        {/* Missing songs breakdown */}
        {ready && missing.length > 0 && (
          <div className="mb-4 p-2.5 rounded-[8px] bg-quinary/40 border border-quaternary/40 max-h-24 overflow-y-auto">
            <p className="type-caption font-medium text-secondary mb-1">
              {t('apple.notOnYt', { count: missing.length })}:
            </p>
            <ul className="space-y-0.5">
              {missing.map((track, i) => (
                <li key={i} className="type-[11px/15px] text-tertiary truncate">
                  • {track.title} — {track.artists.map((a) => a.name).join(', ')}
                </li>
              ))}
            </ul>
          </div>
        )}

        {/* Error message */}
        {create.isError && (
          <div className="mb-4 p-2.5 rounded-[8px] bg-red-500/10 border border-red-500/20 text-red-500 type-callout text-center">
            {t('apple.importFailed')}
          </div>
        )}

        {/* Actions */}
        <div className="flex flex-col gap-2 pt-2 border-t border-quaternary/50">
          <button
            className="w-full h-10 rounded-[10px] bg-pill-bg text-pill type-body-emphasized disabled:opacity-40 enabled:hover:opacity-90 flex items-center justify-center gap-2"
            disabled={!ready || !playable.length || create.isPending || !ytSignedIn}
            onClick={() => create.mutate()}
          >
            <ListMusic size={17} />
            <span>
              {!ytSignedIn
                ? t('library.signInToSeeLibrary')
                : !ready
                  ? t('apple.importMatching')
                  : create.isPending
                    ? t('apple.importing')
                    : t('apple.importToYouTubeMusic')}
            </span>
          </button>
          <button
            className="w-full h-9 rounded-[10px] type-body text-secondary hover:bg-quinary hover:text-primary"
            onClick={onClose}
          >
            {t('common.cancel')}
          </button>
        </div>
      </div>
    </div>
  );
}
