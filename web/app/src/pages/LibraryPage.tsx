import { useEffect, useRef } from 'react';
import { Navigate, useParams } from 'react-router';
import { PageHeader } from '@/components/PageHeader';
import { CircleLockup, SquareLockup, VideoLockup } from '@/components/music/Lockups';
import { EmptyState, LoadError, LoadMoreError, NeedsExtension } from '@/components/music/States';
import { TrackList } from '@/components/music/TrackList';
import { isLibrarySection, LIBRARY_SECTION_KEYS } from '@/data/music/library';
import { useLibrary, useSignedIn, useYouTubeReady } from '@/data/music/queries';
import type { MusicItem } from '@/data/music/types';
import { useSavedApplePlaylists } from '@/data/apple/savedPlaylists';
import { useYtAuth } from '@/extension/useYtAuth';
import { useTranslation } from '@/i18n';
import { PlainSkeleton } from '@/skeletons/PageSkeletons';
import { seeAllGrid, seeAllTracks } from './pageStyles';

/** Asks for the next page when [target] scrolls into view. */
function useLoadMore(onVisible: (() => void) | null) {
  const target = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const node = target.current;
    if (!node || !onVisible) return;
    const observer = new IntersectionObserver((entries) => entries.some((e) => e.isIntersecting) && onVisible(), {
      rootMargin: '600px 0px',
    });
    observer.observe(node);
    return () => observer.disconnect();
  }, [onVisible]);
  return target;
}

/** A library section (prompt §5.3): Recently Played, Artists, Albums, Songs, Made for You, All Playlists. */
export default function LibraryPage() {
  const { t } = useTranslation();
  const section = useParams().section ?? '';
  const { missing } = useYouTubeReady();
  const auth = useYtAuth();
  const signedIn = useSignedIn();
  const savedApplePlaylists = useSavedApplePlaylists();
  const library = useLibrary(isLibrarySection(section) ? section : 'playlists');
  const loadMore = useLoadMore(
    library.hasNextPage && !library.isFetchingNextPage && !library.isFetchNextPageError
      ? () => void library.fetchNextPage()
      : null,
  );

  if (!isLibrarySection(section)) return <Navigate to="/home" replace />;
  const title = t(LIBRARY_SECTION_KEYS[section]);

  const appleItems: MusicItem[] =
    section === 'playlists'
      ? savedApplePlaylists.map((p) => ({
          kind: 'playlist',
          id: p.id,
          title: p.title,
          subtitle: p.curator || 'Apple Music',
          artists: [{ name: p.curator || 'Apple Music', id: null }],
          album: null,
          thumbnail: p.coverUrl,
          wide: false,
          durationSec: null,
          explicit: false,
          animatedArtworkUrl: p.animatedArtworkUrl,
        }))
      : [];

  if (missing) return <NeedsExtension what={t('library.yourLibrary')} />;
  if (auth.state === 'ready' && !signedIn) {
    if (appleItems.length > 0) {
      return (
        <>
          <PageHeader title={title} />
          <ul className={seeAllGrid}>
            {appleItems.map((item, i) => (
              <li key={`${item.id}-${i}`}>
                <SquareLockup item={item} />
              </li>
            ))}
          </ul>
        </>
      );
    }
    return (
      <>
        <PageHeader title={title} />
        <EmptyState
          title={t('library.signInToSeeLibrary')}
          detail={t('library.signInToSeeLibraryDetail')}
        />
      </>
    );
  }
  if (library.isError && !library.data) return <LoadError error={library.error} onRetry={() => void library.refetch()} />;
  if (!library.data) return <PlainSkeleton />;

  const ytGrid = library.data.pages.flatMap((page) => page.data.grid);
  const grid = [...appleItems, ...ytGrid];
  const tracks = library.data.pages.flatMap((page) => page.data.tracks);
  return (
    <>
      <PageHeader title={title} />
      {!grid.length && !tracks.length && <EmptyState title={t('common.nothingHereYet')} />}
      {grid.length > 0 && (
        <ul className={seeAllGrid} data-wide={grid.every((i) => i.wide) || undefined}>
          {grid.map((item, i) => (
            <li key={`${item.id}-${i}`}>
              {item.kind === 'artist' ? (
                <CircleLockup item={item} />
              ) : item.wide ? (
                <VideoLockup item={item} />
              ) : (
                <SquareLockup item={item} />
              )}
            </li>
          ))}
        </ul>
      )}
      {tracks.length > 0 && (
        <div className={seeAllTracks}>
          <TrackList
            tracks={tracks}
            variant="playlist"
            source={{ title, type: 'library', id: section }}
            onNearEnd={
              library.hasNextPage && !library.isFetchingNextPage && !library.isFetchNextPageError
                ? () => void library.fetchNextPage()
                : undefined
            }
          />
        </div>
      )}
      {grid.length > 0 && <div ref={loadMore} aria-hidden="true" />}
      {library.isFetchNextPageError && <LoadMoreError onRetry={() => void library.fetchNextPage()} />}
    </>
  );
}
