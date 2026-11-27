import { useMemo } from 'react';
import { useSearchParams } from 'react-router';
import { PrefetchLink } from '@/components/PrefetchLink';
import { Artwork } from '@/components/music/Artwork';
import { CategoryTiles } from '@/components/music/CategoryTiles';
import { EditorialBadge } from '@/components/music/EditorialBadge';
import { hrefFor } from '@/components/music/links';
import { SquareLockup } from '@/components/music/Lockups';
import { playTrack, toTrack } from '@/components/music/play';
import { SearchField } from '@/components/music/SearchField';
import { Shelves } from '@/components/music/ShelfView';
import { TrackMenu } from '@/components/music/TrackMenu';
import { EmptyState, LoadError, NeedsExtension } from '@/components/music/States';
import { useAppleMusicSearchPlaylists } from '@/data/apple/queries';
import { mergePlaylists, toAppleMusicItem } from '@/data/apple/editorialSearch';
import type { AppleMusicEditorialItem } from '@/data/apple/types';
import { useCategories, useSearch, useYouTubeReady } from '@/data/music/queries';
import type { MusicItem, SearchResults, Shelf } from '@/data/music/types';
import { useTranslation, type TranslationKey } from '@/i18n';
import { SkeletonBlock, SkeletonLine } from '@/components/Skeleton';
import { ShelfSkeleton } from '@/skeletons/ShelfSkeleton';

export type SearchFilterType = 'all' | 'apple-music' | 'playlists' | 'songs' | 'albums' | 'artists';

function kindLabel(kind: MusicItem['kind'], t: (k: TranslationKey) => string): string {
  switch (kind) {
    case 'song':
      return t('common.song');
    case 'video':
      return t('common.video');
    case 'album':
      return t('common.album');
    case 'playlist':
      return t('nav.playlists');
    case 'spotify-playlist':
      return t('common.spotifyPlaylist');
    case 'artist':
      return t('common.artist');
    case 'episode':
      return t('common.episode');
    case 'podcast':
      return t('common.podcast');
    default:
      return '';
  }
}

/** Apple's result shelves, in its order, from results grouped by kind. */
function shelvesFor(results: SearchResults, t: (k: TranslationKey) => string): Shelf[] {
  const shelf = (title: string, items: MusicItem[], layout: Shelf['layout']): Shelf | null =>
    items.length ? { title, strapline: null, layout, items, seeAll: null } : null;
  return [
    shelf(t('nav.artists'), results.artists, 'circle'),
    shelf(t('nav.albums'), results.albums, 'square'),
    shelf(t('nav.songs'), results.songs, 'tracks'),
    shelf(t('nav.playlists'), results.playlists, 'square'),
    shelf(t('common.videos'), results.videos, 'video'),
  ].filter((s): s is Shelf => !!s);
}

const sectionTitle = 'mx-(--body-gutter) mt-3 type-title-2-emphasized';
// Top Results: 3 columns, gap 20px; 118px cards with 90px artwork.
const topGrid =
  'mx-(--body-gutter) mt-3 mb-8 grid grid-cols-3 gap-5 max-lg:grid-cols-2 max-[607px]:grid-cols-[minmax(0,1fr)] max-[607px]:gap-1';
const topCard = 'group/top relative rounded-[8px] bg-quinary hover:bg-quaternary';
const top =
  'grid min-h-[118px] w-full grid-cols-[90px_minmax(0,1fr)] items-center gap-x-3.5 px-3 py-3.5 text-left';
const topMenu =
  'absolute right-2 bottom-2 z-3 grid size-7 place-items-center rounded-full text-key opacity-0 transition-opacity duration-100 ease-in group-hover/top:opacity-100 focus-visible:opacity-100 hover:bg-quinary data-open:opacity-100';
const topText = 'flex min-w-0 flex-col gap-0.5';

function TopResult({ item }: { item: MusicItem }) {
  const { t } = useTranslation();
  const href = hrefFor(item);
  const playable = item.kind === 'song' || item.kind === 'video';
  const label = item.isEditorial ? t('common.appleMusicPlaylist') : kindLabel(item.kind, t);
  const body = (
    <>
      <div className="w-[90px]">
        <Artwork src={item.thumbnail} displayWidth={90} radius={item.kind === 'artist' ? '50%' : 'var(--radius-artwork-small)'} />
      </div>
      <div className={playable ? `${topText} pr-9` : topText}>
        <div className="flex items-center gap-1.5">
          <span className="line-clamp-2 type-title-3">{item.title}</span>
          {item.isEditorial && <EditorialBadge label={item.badge ?? 'Editorial'} />}
        </div>
        <span className="truncate type-callout text-secondary">
          {[label, item.kind === 'artist' ? null : item.artists.map((a) => a.name).join(', ')].filter(Boolean).join(' · ')}
        </span>
      </div>
    </>
  );
  return (
    <div className={topCard}>
      {href ? (
        <PrefetchLink to={href} className={top}>
          {body}
        </PrefetchLink>
      ) : (
        <button className={top} onClick={() => playTrack(item)}>
          {body}
        </button>
      )}
      {playable && <TrackMenu track={toTrack(item)} className={topMenu} />}
    </div>
  );
}

function ResultsSkeleton() {
  return (
    <div aria-busy="true">
      <div className={sectionTitle}>
        <SkeletonLine lineHeight={22} fontSize={17} width={130} />
      </div>
      <div className={topGrid} aria-hidden="true">
        {Array.from({ length: 6 }, (_, i) => (
          <div key={i} className={`${topCard} ${top}`}>
            <SkeletonBlock width={90} height={90} radius="var(--radius-artwork-small)" />
            <div className={topText}>
              <SkeletonLine lineHeight={20} fontSize={15} width="70%" />
              <SkeletonLine lineHeight={15} fontSize={12} width="40%" />
            </div>
          </div>
        ))}
      </div>
      <ShelfSkeleton kind="circle" />
      <ShelfSkeleton kind="square" />
    </div>
  );
}

function Results({ query, filter }: { query: string; filter: SearchFilterType }) {
  const { t } = useTranslation();
  // Query YouTube Music and Apple Music catalog in parallel
  const search = useSearch(query);
  const appleSearch = useAppleMusicSearchPlaylists(query);

  const appleItems = useMemo(
    () => (appleSearch.data ?? []).map(toAppleMusicItem),
    [appleSearch.data],
  );

  if (search.isError && !appleItems.length) {
    return <LoadError error={search.error} onRetry={() => void search.refetch()} />;
  }

  if (!search.data && !appleItems.length && (search.isLoading || appleSearch.isLoading)) {
    return <ResultsSkeleton />;
  }

  const results: SearchResults = search.data ?? {
    top: [],
    songs: [],
    artists: [],
    albums: [],
    playlists: [],
    videos: [],
  };

  // Merge Apple Music editorial playlists into the Playlists category
  const mergedPlaylists = mergePlaylists(appleItems, results.playlists);
  const combinedResults: SearchResults = {
    ...results,
    playlists: mergedPlaylists,
  };

  // Specific filter view: Apple Music editorial playlists only
  if (filter === 'apple-music') {
    if (!appleItems.length && !appleSearch.isLoading) {
      return (
        <EmptyState
          title={t('search.noResultsTitle')}
          detail={t('search.noResultsDetail', { query })}
        />
      );
    }
    return (
      <section aria-label={t('search.appleMusicPlaylists')} className="mx-(--body-gutter) mt-4 mb-8">
        <h2 className="type-title-2-emphasized mb-4">{t('search.appleMusicPlaylists')}</h2>
        <div className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6">
          {appleItems.map((item) => (
            <SquareLockup key={item.id} item={item} />
          ))}
        </div>
      </section>
    );
  }

  // Specific filter view: Playlists (Apple Music + YouTube Music)
  if (filter === 'playlists') {
    if (!mergedPlaylists.length && !search.isLoading && !appleSearch.isLoading) {
      return (
        <EmptyState
          title={t('search.noResultsTitle')}
          detail={t('search.noResultsDetail', { query })}
        />
      );
    }
    return (
      <section aria-label={t('nav.playlists')} className="mx-(--body-gutter) mt-4 mb-8">
        <h2 className="type-title-2-emphasized mb-4">{t('nav.playlists')}</h2>
        <div className="grid grid-cols-2 gap-5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6">
          {mergedPlaylists.map((item) => (
            <SquareLockup key={item.id} item={item} />
          ))}
        </div>
      </section>
    );
  }

  // Specific filter views for songs, albums, artists
  if (filter === 'songs' || filter === 'albums' || filter === 'artists') {
    const filteredShelves = shelvesFor(combinedResults, t).filter((s) => {
      if (filter === 'songs') return s.layout === 'tracks';
      if (filter === 'albums') return s.layout === 'square' && s.title === t('nav.albums');
      if (filter === 'artists') return s.layout === 'circle';
      return false;
    });
    if (!filteredShelves.length) {
      return (
        <EmptyState
          title={t('search.noResultsTitle')}
          detail={t('search.noResultsDetail', { query })}
        />
      );
    }
    return <Shelves shelves={filteredShelves} />;
  }

  // Default 'all' filter: shelves with combined playlists
  const shelves = shelvesFor(combinedResults, t);
  if (!combinedResults.top.length && !shelves.length) {
    return <EmptyState title={t('search.noResultsTitle')} detail={t('search.noResultsDetail', { query })} />;
  }

  return (
    <>
      {combinedResults.top.length > 0 && (
        <section aria-label={t('search.topResults')}>
          <h2 className={sectionTitle}>{t('search.topResults')}</h2>
          <div className={topGrid}>
            {combinedResults.top.map((item) => (
              <TopResult key={item.id} item={item} />
            ))}
          </div>
        </section>
      )}
      <Shelves shelves={shelves} />
    </>
  );
}

function Landing() {
  const { t } = useTranslation();
  const categories = useCategories();
  if (categories.isError) return <LoadError error={categories.error} onRetry={() => void categories.refetch()} />;
  if (!categories.data) {
    return (
      <div className="mx-(--body-gutter) mt-[46px] mb-8 grid grid-cols-4 gap-5" aria-busy="true">
        {Array.from({ length: 12 }, (_, i) => (
          <SkeletonBlock key={i} aspectRatio="16 / 9" radius="var(--radius-artwork-large)" />
        ))}
      </div>
    );
  }
  return <CategoryTiles groups={categories.data.map((g) => ({ ...g, title: g.title || t('search.browseCategories') }))} />;
}

/** Search: sticky scope bar with search field and filter pills, then categories or grouped results. */
export default function SearchPage() {
  const { t } = useTranslation();
  const { missing } = useYouTubeReady();
  const [params, setParams] = useSearchParams();
  const query = params.get('q') ?? '';
  const filter = (params.get('filter') as SearchFilterType) || 'all';

  const filterTabs: { id: SearchFilterType; label: string }[] = [
    { id: 'all', label: t('search.all') },
    { id: 'apple-music', label: t('search.appleMusic') },
    { id: 'playlists', label: t('nav.playlists') },
    { id: 'songs', label: t('nav.songs') },
    { id: 'albums', label: t('nav.albums') },
    { id: 'artists', label: t('nav.artists') },
  ];

  const handleFilterChange = (newFilter: SearchFilterType) => {
    const nextParams = new URLSearchParams(params);
    if (newFilter === 'all') {
      nextParams.delete('filter');
    } else {
      nextParams.set('filter', newFilter);
    }
    setParams(nextParams);
  };

  return (
    <>
      {/*
        The sticky scope bar holding the field and filter chips.
        Backdrop-filter blur creates Apple Music style liquid glass bar.
      */}
      <div className="sticky top-0 z-[calc(var(--z-default)+5)] flex flex-col items-center px-(--body-gutter) pt-3 pb-2.5 gap-2.5 before:absolute before:inset-0 before:-z-1 before:bg-header-material before:[backdrop-filter:saturate(180%)_blur(20px)]">
        <SearchField
          initial={query}
          onSearch={(q) => {
            const nextParams = new URLSearchParams();
            if (q) nextParams.set('q', q);
            if (filter !== 'all') nextParams.set('filter', filter);
            setParams(nextParams);
          }}
        />
        {query.trim().length > 0 && (
          <div
            className="flex items-center gap-1.5 overflow-x-auto max-w-full py-0.5 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
            role="tablist"
            aria-label="Filtros de búsqueda"
          >
            {filterTabs.map((tab) => {
              const active = filter === tab.id;
              return (
                <button
                  key={tab.id}
                  role="tab"
                  aria-selected={active}
                  onClick={() => handleFilterChange(tab.id)}
                  className={`h-7 px-3.5 rounded-pill text-[13px] font-medium transition-colors select-none shrink-0 ${
                    active
                      ? 'bg-key text-white font-semibold shadow-xs'
                      : 'bg-quinary text-secondary hover:bg-quaternary hover:text-primary'
                  }`}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>
        )}
      </div>
      {missing ? <NeedsExtension what={t('search.needsExtensionWhat')} /> : query ? <Results query={query} filter={filter} /> : <Landing />}
    </>
  );
}
