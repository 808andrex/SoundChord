import { useEffect, useMemo, useRef } from 'react';
import { PageHeader } from '@/components/PageHeader';
import { HeroCarousel } from '@/components/music/HeroCarousel';
import { HomeShelves } from '@/components/music/HomeShelves';
import { LoadError, LoadMoreError, NeedsExtension } from '@/components/music/States';
import { useHomeEditorial } from '@/data/apple';
import { useAppleSettings } from '@/data/apple/motionArt';
import { useHome, useLibrary, useLibraryPlaylists, useYouTubeReady } from '@/data/music/queries';
import type { Track } from '@/data/music/types';
import { useYtAuth } from '@/extension/useYtAuth';
import { useTranslation } from '@/i18n';
import { HomeSkeleton } from '@/skeletons/PageSkeletons';
import { ShelfSkeleton } from '@/skeletons/ShelfSkeleton';

const RECENT_LIMIT = 20;

/**
 * The account's listening history, newest first, one row per song
 * (YtMusicRepository.recentlyPlayed): the first 20, signed in only. The same
 * query as Library's Recently Played, so either page warms the other.
 */
function useRecentlyPlayed(): Track[] {
  const history = useLibrary('recent');
  const first = history.data?.pages[0]?.data.tracks ?? [];
  const seen = new Set<string>();
  return first.filter((t) => !seen.has(t.videoId) && seen.add(t.videoId)).slice(0, RECENT_LIMIT);
}

/** YouTube Music's home feed, structured with exact mobile parity below Top Picks. */
export default function HomePage() {
  const { t } = useTranslation();
  const { missing } = useYouTubeReady();
  const home = useHome();
  const recent = useRecentlyPlayed();
  const userPlaylistsQuery = useLibraryPlaylists();
  const authStatus = useYtAuth();
  const sentinel = useRef<HTMLDivElement>(null);

  const homeTitle = t('nav.home');
  const userName = authStatus.state === 'ready' && authStatus.auth.active ? authStatus.auth.active.name : null;

  const editorialEnabled = useAppleSettings((s) => s.editorial);
  const historyArtists = useMemo(
    () => recent.flatMap((t) => t.artists.map((a) => a.name.trim())).filter((n) => n.length > 0),
    [recent],
  );
  const { essentials, forYou } = useHomeEditorial(historyArtists);

  // Loads the next shelves before the bottom comes into view; after a failed
  // page it waits for Try Again rather than retrying on every scroll.
  useEffect(() => {
    const el = sentinel.current;
    if (!el || !home.hasNextPage || home.isFetchNextPageError) return;
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry?.isIntersecting && !home.isFetchingNextPage) void home.fetchNextPage();
      },
      { root: document.getElementById('scrollable-page'), rootMargin: '600px' },
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, [home.hasNextPage, home.isFetchingNextPage, home.isFetchNextPageError, home.fetchNextPage]);

  if (missing) {
    return (
      <>
        <PageHeader title={homeTitle} />
        <NeedsExtension />
      </>
    );
  }
  // Only a failed first page replaces the feed; a later one is shown under it.
  if (home.isError && !home.data) {
    return (
      <>
        <PageHeader title={homeTitle} />
        <LoadError error={home.error} onRetry={() => void home.refetch()} />
      </>
    );
  }
  if (!home.data) return <HomeSkeleton />;

  const allShelves = home.data.pages.flatMap((page) => page.data);

  return (
    <>
      <PageHeader title={homeTitle} />
      {/* 1. Hero Carousel: "Top selecciones para ti" */}
      <HeroCarousel
        recent={recent}
        historyArtists={historyArtists}
        forYouEditorial={forYou}
        editorialEssentials={essentials}
        editorialEnabled={editorialEnabled}
        shelves={allShelves}
      />

      {/* 2. YouTube Music native shelves in exact mobile order */}
      <HomeShelves
        shelves={allShelves}
        recentTracks={recent}
        userPlaylists={userPlaylistsQuery.data}
        userName={userName}
      />

      <div ref={sentinel} />
      {home.isFetchingNextPage && <ShelfSkeleton kind="square" />}
      {home.isFetchNextPageError && <LoadMoreError onRetry={() => void home.fetchNextPage()} />}
    </>
  );
}
