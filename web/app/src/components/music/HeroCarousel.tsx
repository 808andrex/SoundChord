import { ChevronLeft, ChevronRight } from 'lucide-react';
import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { LogoMark } from '@/components/icons/LogoMark';
import { ArtistCollageArt, getCollagePalette } from '@/components/music/ArtistCollageArt';
import {
  FavoritesMixFluidPalette,
  FluidGradientCanvas,
  NewMusicMixFluidPalette,
} from '@/components/music/FluidGradientCanvas';
import { HeroCard } from '@/components/music/HeroCard';
import { MoodArt, MOOD_STYLES } from '@/components/music/MoodArtwork';
import { DiscoveryStationArt, PersonalStationArt } from '@/components/music/StationArtwork';
import {
  buildAppleEditorialPool,
  buildUserYtPlaylistPool,
  getCurrentHourSeed,
  getCurrent2HourSeed,
  getMoodByHour,
  getRotatingApplePlaylist,
  getRotatingUserYtPlaylist,
  orderHeroCards,
  isLikedMusicItem,
  OFFICIAL_APPLE_EDITORIAL_PLAYLISTS,
  FALLBACK_USER_YT_PLAYLISTS,
  LEAD_CARD_CANDIDATE_IDS,
  type HeroCardDefinition,
  type HeroCardId,
} from '@/components/music/heroCarouselLogic';
import { playList, playTrack } from '@/components/music/play';
import { useArtistPortraits } from '@/data/apple/artistPortrait';
import type { AppleMusicEditorialItem } from '@/data/apple/types';
import { useLatestRelease } from '@/data/music/latestRelease';
import { useLibraryPlaylists } from '@/data/music/queries';
import type { Shelf, Track } from '@/data/music/types';
import { useYtAuth } from '@/extension/useYtAuth';
import { useTranslation } from '@/i18n';
import { usePlayer } from '@/state/player';

export {
  getMoodByHour,
  getCurrentHourSeed,
  getCurrent2HourSeed,
  buildUserYtPlaylistPool,
  getRotatingUserYtPlaylist,
  buildAppleEditorialPool,
  getRotatingApplePlaylist,
  orderHeroCards,
  isLikedMusicItem,
  OFFICIAL_APPLE_EDITORIAL_PLAYLISTS,
  FALLBACK_USER_YT_PLAYLISTS,
  LEAD_CARD_CANDIDATE_IDS,
};
export type { UserYtPlaylistPoolItem, AppleEditorialCatalogItem, HeroCardId, HeroCardDefinition } from '@/components/music/heroCarouselLogic';

export interface HeroCarouselProps {
  recent: Track[];
  historyArtists: string[];
  forYouEditorial: AppleMusicEditorialItem[];
  editorialEssentials?: AppleMusicEditorialItem[];
  editorialEnabled: boolean;
  shelves?: Shelf[];
}

function SoundChordBadge() {
  return (
    <div className="flex items-center justify-center drop-shadow-[0_2px_8px_rgba(0,0,0,0.4)]">
      <LogoMark size={24} className="text-white drop-shadow" />
    </div>
  );
}

const arrowBtn =
  'absolute top-1/2 z-20 hidden h-13 w-7 -translate-y-1/2 place-items-center rounded-pill bg-thin-material text-white/90 opacity-0 transition-[opacity,background-color,color] duration-200 ease-linear [backdrop-filter:saturate(180%)_blur(60px)] hover:text-white hover:bg-black/40 disabled:pointer-events-none lg:grid lg:enabled:group-hover/hero-carousel:opacity-100';

export function HeroCarousel({
  recent,
  historyArtists,
  forYouEditorial,
  editorialEssentials = [],
  editorialEnabled: _editorialEnabled,
  shelves = [],
}: HeroCarouselProps) {
  const { t: _t } = useTranslation();
  const authStatus = useYtAuth();
  const userPlaylistsQuery = useLibraryPlaylists();
  const listRef = useRef<HTMLUListElement>(null);
  const [edges, setEdges] = useState({ start: true, end: true });

  // Semilla horaria (1h) para tarjetas de playlist y semilla cada 2h para rotación de posición en carrusel
  const [currentHourSeed, setCurrentHourSeed] = useState(() => getCurrentHourSeed());
  const [current2HourSeed, setCurrent2HourSeed] = useState(() => getCurrent2HourSeed());

  useEffect(() => {
    const timer = setInterval(() => {
      const nextHour = getCurrentHourSeed();
      const next2Hour = getCurrent2HourSeed();
      setCurrentHourSeed((prev) => (prev !== nextHour ? nextHour : prev));
      setCurrent2HourSeed((prev) => (prev !== next2Hour ? next2Hour : prev));
    }, 30_000);
    return () => clearInterval(timer);
  }, []);

  const measure = useCallback(() => {
    const el = listRef.current;
    if (!el) return;
    setEdges({
      start: el.scrollLeft <= 2,
      end: el.scrollLeft + el.clientWidth >= el.scrollWidth - 2,
    });
  }, []);

  useEffect(() => {
    measure();
    const el = listRef.current;
    if (!el) return;
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    return () => observer.disconnect();
  }, [measure]);

  const page = (direction: 1 | -1) => {
    const el = listRef.current;
    if (!el) return;
    const gutter = Number.parseFloat(getComputedStyle(el).paddingInlineStart) || 0;
    el.scrollBy({ left: direction * (el.clientWidth - gutter * 2), behavior: 'smooth' });
  };

  // User name for personal station & library playlist subtitle
  const userName = useMemo(() => {
    if (authStatus.state === 'ready' && authStatus.auth.active?.name) {
      const parts = authStatus.auth.active.name.trim().split(/\s+/);
      return parts[0] || authStatus.auth.active.name;
    }
    return '';
  }, [authStatus]);

  // Distinct top 4 user artists
  const topArtists = useMemo(() => {
    const names = historyArtists.filter((n) => n && n.trim().length > 0);
    const unique = Array.from(new Set(names));
    return unique.length > 0 ? unique : ['Feid', 'Bad Bunny', 'Rauw Alejandro', 'Alvaro Diaz'];
  }, [historyArtists]);

  // 1. Personal Station ("Estación de [Usuario]")
  const personalStationTitle = userName ? `Estación de ${userName}` : 'Tu estación';
  const personalStationSubtitle = 'Estación personal · Mezcla infinita';

  const handlePlayPersonalStation = useCallback(() => {
    if (recent.length > 0) {
      usePlayer.getState().setAutoplay(true);
      playList(recent, 0, { source: { title: personalStationTitle, type: 'home' } });
    } else if (shelves[0]?.items?.length) {
      const first = shelves[0].items[0];
      if (first) playTrack(first, null, { title: personalStationTitle, type: 'home' });
    }
  }, [recent, shelves, personalStationTitle]);

  // 2. Discovery Station ("Estación por descubrir")
  const discoveryTitle = 'Estación por descubrir';
  const discoverySubtitle = 'Estación · Descubre música';

  const handlePlayDiscovery = useCallback(() => {
    if (recent.length > 1) {
      usePlayer.getState().setAutoplay(true);
      playList(recent.slice().reverse(), 0, { source: { title: discoveryTitle, type: 'home' } });
    } else if (shelves[1]?.items?.length) {
      const first = shelves[1].items[0];
      if (first) playTrack(first, null, { title: discoveryTitle, type: 'home' });
    } else {
      handlePlayPersonalStation();
    }
  }, [recent, shelves, handlePlayPersonalStation]);

  // 3. Mood Station ("Estado de ánimo")
  const currentHour = new Date().getHours();
  const currentMood = useMemo(() => getMoodByHour(currentHour), [currentHour]);
  const moodStyle = MOOD_STYLES[currentMood.kind];

  const handlePlayMood = useCallback(() => {
    if (recent.length > 0) {
      usePlayer.getState().setAutoplay(true);
      playList(recent, 0, { source: { title: currentMood.title, type: 'home' } });
    } else if (shelves[0]?.items?.length) {
      const first = shelves[0].items[0];
      if (first) playTrack(first, null, { title: currentMood.title, type: 'home' });
    }
  }, [recent, shelves, currentMood.title]);

  // 4. Nueva música ("Nueva música" fluid gradient card)
  const newMusicArtistsLine = useMemo(() => {
    const list = topArtists.slice(0, 3).join(', ');
    return `Con ${list}`;
  }, [topArtists]);

  const handlePlayNewMusic = useCallback(() => {
    if (recent.length > 0) {
      usePlayer.getState().setAutoplay(true);
      playList(recent, 0, { source: { title: 'Nueva música', type: 'home' } });
    }
  }, [recent]);

  // 5. Tus favoritos ("Tus favoritos" fluid gradient card)
  const favoritesArtistsLine = useMemo(() => {
    const list = topArtists.slice(0, 3).join(', ');
    return `Con ${list}`;
  }, [topArtists]);

  const handlePlayFavorites = useCallback(() => {
    if (recent.length > 0) {
      usePlayer.getState().setAutoplay(true);
      playList(recent, 0, { source: { title: 'Tus favoritos', type: 'home' } });
    }
  }, [recent]);

  // 6. Tarjeta `Playlist destacada` #2 (Apple Music Editorial con rotación horaria)
  const applePool = useMemo(
    () => buildAppleEditorialPool(forYouEditorial),
    [forYouEditorial],
  );

  const appleEditorialPlaylist = useMemo(
    () => getRotatingApplePlaylist(applePool, currentHourSeed),
    [applePool, currentHourSeed],
  );

  // 7. Tarjeta `Playlist destacada` #1 (Usuario + YouTube Music + Esenciales de artistas del usuario)
  const userYtPool = useMemo(
    () =>
      buildUserYtPlaylistPool(
        userPlaylistsQuery.data ?? [],
        shelves,
        userName,
        editorialEssentials,
        historyArtists,
      ),
    [userPlaylistsQuery.data, shelves, userName, editorialEssentials, historyArtists],
  );

  const userLibraryPlaylist = useMemo(
    () => getRotatingUserYtPlaylist(userYtPool, currentHourSeed),
    [userYtPool, currentHourSeed],
  );

  // 8. Nuevo lanzamiento real obtenido dinámicamente
  const detectedLatestRelease = useLatestRelease(shelves, recent, topArtists);
  const currentYear = new Date().getFullYear();
  const latestReleaseItem = detectedLatestRelease || {
    title: 'GRACIAS X TODO',
    artist: 'Feid x Snoop Dogg',
    subtitle: `Sencillo · ${currentYear}`,
    cover: 'https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&auto=format&fit=crop&q=80',
    to: null,
    playItem: undefined,
  };

  // 9 y 10. Artistas y retratos reales de perfil
  const artist1Name = topArtists[0] || 'Feid';
  const artist2Name = topArtists[1] || 'Bad Bunny';

  // Dynamic peer resolver matching SoundChord Mobile TopPicks.kt
  const getSimilarArtists = useCallback((mainArtist: string, allTop: string[]): string[] => {
    const mainLower = mainArtist.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
    const historyPeers = allTop.filter(
      (a) => a.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '') !== mainLower,
    );

    const CORRIDO_PEERS = [
      'Tito Double P',
      'Gabito Ballesteros',
      'Natanael Cano',
      'Junior H',
      'Luis R Conriquez',
      'Fuerza Regida',
      'Neton Vega',
      'Peso Pluma',
    ];
    const REGGAETON_PEERS = [
      'Bad Bunny',
      'Feid',
      'Alvaro Diaz',
      'Jhayco',
      'Rauw Alejandro',
      'Mora',
      'Tainy',
      'Yandel',
    ];
    const RNB_POP_PEERS = ['The Weeknd', 'Bruno Mars', 'Drake', 'Travis Scott', 'Post Malone'];

    const isCorrido = CORRIDO_PEERS.some(
      (p) => p.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '') === mainLower,
    );
    const isReggaeton = REGGAETON_PEERS.some(
      (p) => p.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '') === mainLower,
    );

    const cluster = isCorrido ? CORRIDO_PEERS : isReggaeton ? REGGAETON_PEERS : RNB_POP_PEERS;
    const candidates = [
      ...historyPeers,
      ...cluster.filter(
        (p) => p.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '') !== mainLower,
      ),
      'Bad Bunny',
      'Feid',
    ];

    const unique: string[] = [];
    for (const c of candidates) {
      const norm = c.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
      if (norm !== mainLower && !unique.map((u) => u.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '')).includes(norm)) {
        unique.push(c);
      }
      if (unique.length >= 2) break;
    }
    return unique;
  }, []);

  const similar1 = useMemo(() => getSimilarArtists(artist1Name, topArtists), [artist1Name, topArtists, getSimilarArtists]);
  const similar2 = useMemo(() => getSimilarArtists(artist2Name, topArtists), [artist2Name, topArtists, getSimilarArtists]);

  const allArtistsToFetch = useMemo(() => {
    return Array.from(new Set([artist1Name, ...similar1, artist2Name, ...similar2]));
  }, [artist1Name, similar1, artist2Name, similar2]);

  const portraitsMap = useArtistPortraits(allArtistsToFetch);

  const artistCollages = useMemo(() => {
    const palette1 = getCollagePalette(artist1Name);
    const palette2 = getCollagePalette(artist2Name);

    // Retratos para el artista 1 (1 grande + hasta 2 similares)
    const images1: string[] = [];
    const main1 = portraitsMap[artist1Name.toLowerCase()];
    if (main1) images1.push(main1);
    for (const s of similar1) {
      const img = portraitsMap[s.toLowerCase()];
      if (img && !images1.includes(img)) images1.push(img);
    }

    // Retratos para el artista 2 (1 grande + hasta 2 similares)
    const images2: string[] = [];
    const main2 = portraitsMap[artist2Name.toLowerCase()];
    if (main2) images2.push(main2);
    for (const s of similar2) {
      const img = portraitsMap[s.toLowerCase()];
      if (img && !images2.includes(img)) images2.push(img);
    }

    return [
      {
        artistName: artist1Name,
        title: `${artist1Name} y artistas similares`,
        palette: palette1,
        images: images1,
      },
      {
        artistName: artist2Name,
        title: `${artist2Name} y artistas similares`,
        palette: palette2,
        images: images2,
      },
    ];
  }, [artist1Name, artist2Name, similar1, similar2, portraitsMap]);

  // -------------------------------------------------------------------------
  // Mapeo y ordenamiento dinámico de las 10 tarjetas del Hero Carousel
  // -------------------------------------------------------------------------
  const orderedCards = useMemo(() => {
    const cards: HeroCardDefinition<React.ReactNode>[] = [
      {
        id: 'personal_station',
        node: (
          <HeroCard
            eyebrow="Hecho para ti"
            eyebrowColor="#FFD2DA"
            title={personalStationTitle}
            subtitle={personalStationSubtitle}
            badge={<SoundChordBadge />}
            background={<PersonalStationArt />}
            hasBottomScrim={false}
            onClick={handlePlayPersonalStation}
            onPlay={handlePlayPersonalStation}
            playAriaLabel={`Reproducir ${personalStationTitle}`}
          />
        ),
      },
      {
        id: 'new_music',
        node: (
          <HeroCard
            eyebrow="Hecho para ti"
            eyebrowColor="#FFD2DA"
            title=""
            subtitle={newMusicArtistsLine}
            badge={<SoundChordBadge />}
            background={<FluidGradientCanvas colors={NewMusicMixFluidPalette} speed={1.15} />}
            hasBottomScrim={false}
            centerContent={
              <div className="flex flex-col items-center justify-center p-4 text-center select-none pointer-events-none transition-transform duration-500 ease-out group-hover/hero:scale-105">
                <span className="text-[38px] font-black leading-[1.02] tracking-tight text-white drop-shadow-md sm:text-[44px]">
                  Nueva
                  <br />
                  música
                </span>
              </div>
            }
            onClick={handlePlayNewMusic}
            onPlay={handlePlayNewMusic}
            playAriaLabel="Reproducir Nueva música"
          />
        ),
      },
      {
        id: 'apple_editorial_playlist',
        node: (
          <HeroCard
            eyebrow="Playlist destacada"
            title={appleEditorialPlaylist.title}
            subtitle={appleEditorialPlaylist.subtitle}
            badge={<SoundChordBadge />}
            background={
              <img
                src={appleEditorialPlaylist.cover || 'https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&auto=format&fit=crop&q=80'}
                alt={appleEditorialPlaylist.title}
                className="size-full object-cover transition-transform duration-500 ease-out group-hover/hero:scale-104"
                referrerPolicy="no-referrer"
                loading="lazy"
                onError={(e) => {
                  (e.currentTarget as HTMLImageElement).src =
                    'https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&auto=format&fit=crop&q=80';
                }}
              />
            }
            to={appleEditorialPlaylist.to}
            onPlay={() => {
              if (recent.length > 0) {
                playList(recent, 0, {
                  source: { title: appleEditorialPlaylist.title, type: 'home' },
                });
              }
            }}
            playAriaLabel={`Reproducir ${appleEditorialPlaylist.title}`}
          />
        ),
      },
      {
        id: 'favorites',
        node: (
          <HeroCard
            eyebrow="Hecho para ti"
            eyebrowColor="#E2C9FF"
            title=""
            subtitle={favoritesArtistsLine}
            badge={<SoundChordBadge />}
            background={<FluidGradientCanvas colors={FavoritesMixFluidPalette} speed={0.95} />}
            hasBottomScrim={false}
            centerContent={
              <div className="flex flex-col items-center justify-center p-4 text-center select-none pointer-events-none transition-transform duration-500 ease-out group-hover/hero:scale-105">
                <span className="text-[38px] font-black leading-[1.02] tracking-tight text-white drop-shadow-md sm:text-[44px]">
                  Tus
                  <br />
                  favoritos
                </span>
              </div>
            }
            onClick={handlePlayFavorites}
            onPlay={handlePlayFavorites}
            playAriaLabel="Reproducir Tus favoritos"
          />
        ),
      },
      {
        id: 'user_yt_playlist',
        node: (
          <HeroCard
            eyebrow="Playlist destacada"
            title={userLibraryPlaylist.title}
            subtitle={userLibraryPlaylist.subtitle}
            badge={<SoundChordBadge />}
            background={
              <img
                src={userLibraryPlaylist.cover || 'https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&auto=format&fit=crop&q=80'}
                alt={userLibraryPlaylist.title}
                className="size-full object-cover transition-transform duration-500 ease-out group-hover/hero:scale-104"
                referrerPolicy="no-referrer"
                loading="lazy"
                onError={(e) => {
                  (e.currentTarget as HTMLImageElement).src =
                    'https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&auto=format&fit=crop&q=80';
                }}
              />
            }
            to={userLibraryPlaylist.to}
            onClick={
              userLibraryPlaylist.to
                ? undefined
                : () => {
                    if (userLibraryPlaylist.playItem) {
                      playTrack(userLibraryPlaylist.playItem as any);
                    }
                  }
            }
            onPlay={() => {
              if (userLibraryPlaylist.playItem) {
                playTrack(userLibraryPlaylist.playItem as any);
              } else if (recent.length > 0) {
                playList(recent, 0, {
                  source: { title: userLibraryPlaylist.title, type: 'home' },
                });
              }
            }}
            playAriaLabel={`Reproducir ${userLibraryPlaylist.title}`}
          />
        ),
      },
      {
        id: 'discovery_station',
        node: (
          <HeroCard
            eyebrow="Hecho para ti"
            eyebrowColor="#CDBDFF"
            title={discoveryTitle}
            subtitle={discoverySubtitle}
            badge={<SoundChordBadge />}
            background={<DiscoveryStationArt />}
            hasBottomScrim={false}
            onClick={handlePlayDiscovery}
            onPlay={handlePlayDiscovery}
            playAriaLabel={`Reproducir ${discoveryTitle}`}
          />
        ),
      },
      {
        id: 'mood',
        node: (
          <HeroCard
            eyebrow="Estado de ánimo"
            eyebrowColor={moodStyle.eyebrowColor}
            title={currentMood.title}
            subtitle={`Estado de ánimo · ${currentMood.line}`}
            badge={<SoundChordBadge />}
            background={<MoodArt mood={currentMood.kind} />}
            hasBottomScrim={false}
            onClick={handlePlayMood}
            onPlay={handlePlayMood}
            playAriaLabel={`Reproducir ${currentMood.title}`}
          />
        ),
      },
      {
        id: 'latest_release',
        node: (
          <HeroCard
            eyebrow="Nuevo lanzamiento"
            title={latestReleaseItem.title}
            subtitle={latestReleaseItem.subtitle}
            badge={<SoundChordBadge />}
            background={
              <img
                src={latestReleaseItem.cover || 'https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&auto=format&fit=crop&q=80'}
                alt={latestReleaseItem.title}
                className="size-full object-cover transition-transform duration-500 ease-out group-hover/hero:scale-104"
                referrerPolicy="no-referrer"
                loading="lazy"
                onError={(e) => {
                  (e.currentTarget as HTMLImageElement).src =
                    'https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=600&auto=format&fit=crop&q=80';
                }}
              />
            }
            to={latestReleaseItem.to}
            onClick={
              latestReleaseItem.to
                ? undefined
                : () => {
                    if (latestReleaseItem.playItem) {
                      playTrack(latestReleaseItem.playItem as any);
                    }
                  }
            }
            onPlay={() => {
              if (latestReleaseItem.playItem) {
                playTrack(latestReleaseItem.playItem as any);
              } else if (recent.length > 0) {
                playList(recent, 0, {
                  source: { title: latestReleaseItem.title, type: 'home' },
                });
              }
            }}
            playAriaLabel={`Reproducir ${latestReleaseItem.title}`}
          />
        ),
      },
      ...artistCollages.map((collage, idx) => ({
        id: `artist_collage_${idx}` as HeroCardId,
        node: (
          <HeroCard
            eyebrow="Con"
            eyebrowColor={collage.palette.eyebrow}
            title={collage.title}
            subtitle="Artista · Estación y similares"
            badge={<SoundChordBadge />}
            background={<ArtistCollageArt images={collage.images} palette={collage.palette} />}
            hasBottomScrim={false}
            onClick={() => {
              if (recent.length > 0) {
                playList(recent, 0, {
                  source: { title: collage.title, type: 'home' },
                });
              }
            }}
            onPlay={() => {
              if (recent.length > 0) {
                playList(recent, 0, {
                  source: { title: collage.title, type: 'home' },
                });
              }
            }}
            playAriaLabel={`Reproducir ${collage.title}`}
          />
        ),
      })),
    ];

    return orderHeroCards(cards, new Date(), current2HourSeed);
  }, [
    personalStationTitle,
    personalStationSubtitle,
    handlePlayPersonalStation,
    newMusicArtistsLine,
    handlePlayNewMusic,
    appleEditorialPlaylist,
    recent,
    favoritesArtistsLine,
    handlePlayFavorites,
    userLibraryPlaylist,
    discoveryTitle,
    discoverySubtitle,
    handlePlayDiscovery,
    moodStyle.eyebrowColor,
    currentMood.title,
    currentMood.line,
    currentMood.kind,
    handlePlayMood,
    latestReleaseItem,
    artistCollages,
    current2HourSeed,
  ]);

  return (
    <section className="pt-6 pb-2" aria-label="Top selecciones para ti">
      {/* Clean Apple Music Section Header */}
      <div className="mx-(--body-gutter) mb-3 flex items-center justify-between">
        <h2 className="type-title-1-emphasized text-primary">
          Top selecciones para ti
        </h2>
      </div>

      {/* Carousel Scroller */}
      <div className="group/hero-carousel relative">
        <button
          className={`${arrowBtn} left-1.5`}
          aria-label="Previous Page"
          disabled={edges.start}
          onClick={() => page(-1)}
        >
          <ChevronLeft size={20} strokeWidth={2.4} />
        </button>

        <ul
          ref={listRef}
          onScroll={measure}
          className="grid grid-flow-col auto-cols-[min(80vw,270px)] sm:auto-cols-[min(46vw,290px)] lg:auto-cols-[calc((100%-(3-1)*20px)/3)] min-[1400px]:auto-cols-[calc((100%-(4-1)*20px)/4)] gap-5 -my-[15px] px-(--body-gutter) py-[15px] scroll-px-(--body-gutter) overflow-x-auto overflow-y-hidden overscroll-x-none snap-x snap-mandatory scroll-smooth motion-reduce:scroll-auto [scrollbar-width:none] [&::-webkit-scrollbar]:hidden *:min-w-0 *:snap-start"
        >
          {orderedCards.map((card) => (
            <li key={card.id}>{card.node}</li>
          ))}
        </ul>

        <button
          className={`${arrowBtn} right-1.5`}
          aria-label="Next Page"
          disabled={edges.end}
          onClick={() => page(1)}
        >
          <ChevronRight size={20} strokeWidth={2.4} />
        </button>
      </div>
    </section>
  );
}
