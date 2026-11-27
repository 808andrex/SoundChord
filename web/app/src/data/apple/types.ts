export type EditorialItemKind = 'playlist' | 'album';

export interface AppleMusicTrack {
  id: string;
  title: string;
  artist: string;
  album: string | null;
  durationMs: number;
  durationSec: number;
  isrc?: string | null;
  coverUrl?: string | null;
  isExplicit?: boolean;
}

export interface AppleMusicPlaylist {
  id: string;
  name: string;
  description: string;
  curator: string;
  coverUrl: string | null;
  animatedArtworkUrl?: string | null;
  motionVideoUrl?: string | null;
  motionPreviewUrl?: string | null;
  tracks: AppleMusicTrack[];
  storefront: string;
  trackCount?: number;
}

export interface AppleMusicEditorialItem {
  id: string;
  title: string;
  subtitle: string;
  description?: string | null;
  thumbnailUrl: string | null;
  wideImageUrl?: string | null;
  badge?: string | null;
  kind: EditorialItemKind;
  isExplicit?: boolean;
  storefront: string;
  animatedArtworkUrl?: string | null;
}

export interface AppleMusicEditorialSong {
  id: string;
  title: string;
  artist: string;
  album?: string | null;
  thumbnailUrl: string | null;
  isExplicit: boolean;
  durationMs: number;
  durationSec: number;
  isrc?: string | null;
}

export interface AppleMusicEditorialFeed {
  heroItems: AppleMusicEditorialItem[];
  newSongs: AppleMusicEditorialSong[];
  updatedPlaylists: AppleMusicEditorialItem[];
  dailyTop100: AppleMusicEditorialItem[];
  cityCharts: AppleMusicEditorialItem[];
  djMixes: AppleMusicEditorialItem[];
  comingSoon: AppleMusicEditorialItem[];
  trendingSongs: AppleMusicEditorialSong[];
  momentSongs: AppleMusicEditorialSong[];
  decadeHits: AppleMusicEditorialItem[];
  roadTrip: AppleMusicEditorialItem[];
  timestamp: number;
}
