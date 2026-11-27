import { useMemo } from 'react';
import { PageHeader } from '@/components/PageHeader';
import { ShelfView, Shelves } from '@/components/music/ShelfView';
import { LoadError, NeedsExtension } from '@/components/music/States';
import {
  toEditorialShelf,
  useAppleCityCharts,
  useAppleDailyTop100,
  useAppleEditorialFeed,
} from '@/data/apple';
import { useAppleSettings } from '@/data/apple/motionArt';
import { useExplore, useYouTubeReady } from '@/data/music/queries';
import { useTranslation } from '@/i18n';
import { NewSkeleton } from '@/skeletons/PageSkeletons';

/** New / Explore: YouTube Music's Explore and Apple Music editorial shelves. */
export default function NewPage() {
  const { t } = useTranslation();
  const { missing } = useYouTubeReady();
  const explore = useExplore();
  const editorialEnabled = useAppleSettings((s) => s.editorial);

  const feed = useAppleEditorialFeed();
  const top100 = useAppleDailyTop100();
  const cityCharts = useAppleCityCharts();

  const title = t('nav.new');

  const popularShelf = useMemo(() => {
    if (!editorialEnabled) return null;
    const items = feed.data?.updatedPlaylists ?? [];
    return toEditorialShelf(t('editorial.everyoneListening'), items, 'POPULAR');
  }, [editorialEnabled, feed.data?.updatedPlaylists, t]);

  const top100Shelf = useMemo(() => {
    if (!editorialEnabled) return null;
    const items = feed.data?.dailyTop100?.length ? feed.data.dailyTop100 : (top100.data ?? []);
    return toEditorialShelf(t('editorial.dailyTop100'), items, 'TOP 100');
  }, [editorialEnabled, feed.data?.dailyTop100, top100.data, t]);

  const cityChartsShelf = useMemo(() => {
    if (!editorialEnabled) return null;
    const items = feed.data?.cityCharts?.length ? feed.data.cityCharts : (cityCharts.data ?? []);
    return toEditorialShelf(t('editorial.cityCharts'), items, 'CIUDAD');
  }, [editorialEnabled, feed.data?.cityCharts, cityCharts.data, t]);

  if (missing) {
    return (
      <>
        <PageHeader title={title} />
        {popularShelf && <ShelfView shelf={popularShelf} />}
        {top100Shelf && <ShelfView shelf={top100Shelf} />}
        {cityChartsShelf && <ShelfView shelf={cityChartsShelf} />}
        <NeedsExtension />
      </>
    );
  }

  if (explore.isError && !explore.data) {
    return (
      <>
        <PageHeader title={title} />
        {popularShelf && <ShelfView shelf={popularShelf} />}
        {top100Shelf && <ShelfView shelf={top100Shelf} />}
        {cityChartsShelf && <ShelfView shelf={cityChartsShelf} />}
        <LoadError error={explore.error} onRetry={() => void explore.refetch()} />
      </>
    );
  }

  if (!explore.data) return <NewSkeleton />;

  return (
    <>
      <PageHeader title={title} />
      {popularShelf && <ShelfView shelf={popularShelf} />}
      <Shelves shelves={explore.data} />
      {top100Shelf && <ShelfView shelf={top100Shelf} />}
      {cityChartsShelf && <ShelfView shelf={cityChartsShelf} />}
    </>
  );
}

export { NewPage as ExplorePage };
