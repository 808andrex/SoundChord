import { useQueries } from '@tanstack/react-query';
import { AppleMusicService } from './AppleMusicService';
import { fetchAppleArtistArt } from './artistArt';
import { lyricsGet } from '@/lyrics/http';

/**
 * Fallback verified official artist portrait photographs (from Apple Music Features / AMCArtistImages CDN)
 * Live, verified 200 OK URLs matching the exact portraits shown in SoundChord Mobile.
 */
export const VERIFIED_ARTIST_PORTRAITS: Record<string, string> = {
  'bad bunny':
    'https://is1-ssl.mzstatic.com/image/thumb/Features211/v4/6c/92/d4/6c92d475-7be5-8b7a-a7d8-fdc3d937629e/mza_9478576998108878943.png/600x600cc.jpg',
  'feid':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/13/dd/61/13dd61b0-62a4-7089-aed3-21191f0141ed/ami-identity-3b6171ac786da31711952722cc41532a-2026-06-04T18-09-26.654Z_cropped.png/600x600cc.jpg',
  'peso pluma':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages211/v4/39/1d/56/391d568d-baba-b001-ebc3-3b37c021c14a/ami-identity-690e20fcdf7b83c2cf57f40657d24383-2025-05-02T22-34-38.716Z_cropped.png/600x600cc.jpg',
  'neton vega':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages211/v4/d4/ea/25/d4ea25d3-fa8a-50cc-c8e3-69c9d498c4f5/ami-identity-b3872c9a303af2fcb411e435db934ace-2025-02-13T18-37-36.974Z_cropped.png/600x600cc.jpg',
  'tito double p':
    'https://is1-ssl.mzstatic.com/image/thumb/Features221/v4/48/e0/f1/48e0f153-5485-ea41-1bd2-a6f6967f6f50/mza_12412250172609245890.png/600x600cc.jpg',
  'gabito ballesteros':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages211/v4/b4/b6/9e/b4b69e66-11a0-ec21-5c4b-d56f8a1d97b4/file_cropped.png/600x600cc.jpg',
  'natanael cano':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/5d/36/5f/5d365f83-afe8-484c-3d30-215d676d9a30/ami-identity-e44f3f9fe06b124b109d9c33c535a300-2025-07-02T21-25-30.965Z_cropped.png/600x600cc.jpg',
  'junior h':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/19/84/20/1984207c-66ae-86ad-f15f-8a440e587ebd/553bf35b-bcea-46df-bbec-4ac8a817cdda_ami-identity-0748a22ab411e5f7e59fd479e0336fca-2024-06-18T21-55-36.460Z_cropped.png/600x600cc.jpg',
  'rauw alejandro':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/1e/71/b4/1e71b42b-e260-8738-84cf-2d2768259112/ami-identity-57f547f3f1f84f7abd00a2f0c282910d-2026-05-04T16-41-09.508Z_cropped.png/600x600cc.jpg',
  'alvaro diaz':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/42/af/08/42af0862-85a0-169c-78bb-4b4dde484156/ami-identity-5a0b3a66ff994cb995bf15240f49b826-2025-05-22T00-27-26.569Z_cropped.png/600x600cc.jpg',
  'álvaro díaz':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/42/af/08/42af0862-85a0-169c-78bb-4b4dde484156/ami-identity-5a0b3a66ff994cb995bf15240f49b826-2025-05-22T00-27-26.569Z_cropped.png/600x600cc.jpg',
  'jhayco':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/c9/8d/1f/c98d1f6a-491c-9871-9d55-d62729eba8a0/ami-identity-7733bc24ec23a40c932f2e849bd03cb3-2025-10-10T15-47-59.515Z_cropped.png/600x600cc.jpg',
  'the weeknd':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages211/v4/5a/56/a4/5a56a4df-e9bf-8388-3bd3-72fdb1570d18/ami-identity-777ad796f94973f081f3e54e4b81fcb1-2026-04-16T21-49-06.937Z_cropped.png/600x600cc.jpg',
  'mora':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/04/11/76/041176c7-49db-77ea-59c2-18d4b08810a0/ami-identity-6398293bdcd4d3678c157c96d018c22f-2025-05-21T17-33-43.914Z_cropped.png/600x600cc.jpg',
  'tainy':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages211/v4/f4/50/be/f450be2d-2aed-540a-2b40-60c6611f3966/ami-identity-3fe24a019233673a9963501969c2536a-2025-10-24T01-43-31.282Z_cropped.png/600x600cc.jpg',
  'yandel':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/9f/17/7b/9f177b4e-562e-a9d0-f9c9-f44354daccf0/3c8687e6-31e0-42f9-9603-4cc144203cfd_file_cropped.png/600x600cc.jpg',
  'fuerza regida':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages221/v4/5b/cf/62/5bcf62b8-481f-a4ac-3a08-b69444a641a5/ami-identity-59b709656c90d6dee71764ae6fad4133-2026-05-15T05-39-17.030Z_cropped.png/600x600cc.jpg',
  'luis r conriquez':
    'https://is1-ssl.mzstatic.com/image/thumb/AMCArtistImages211/v4/48/dd/d4/48ddd47c-2b96-b3b6-0bbb-f36e83e2ca6a/ami-identity-a801a29d351727a6005ccfe7f2fb5ca4-2025-02-28T01-23-17.252Z_cropped.png/600x600cc.jpg',
};

/**
 * Normalizes artist name to match dictionary keys.
 */
function normalizeName(name: string): string {
  return name.trim().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
}

/**
 * Searches iTunes API or Apple Music for an artist's official profile portrait.
 * Replicates AppleArtistPhotos.kt from SoundChord Mobile.
 * Only returns URLs from official artist image CDNs (Features / AMCArtistImages),
 * filtering out square album covers.
 */
export async function fetchArtistPortrait(artistName: string): Promise<string | null> {
  const cleanName = artistName.trim();
  if (!cleanName) return null;

  const key = normalizeName(cleanName);
  for (const [dictKey, url] of Object.entries(VERIFIED_ARTIST_PORTRAITS)) {
    if (normalizeName(dictKey) === key) {
      return url;
    }
  }

  try {
    // 1. Search iTunes API for artist Link
    const itunesUrl = `https://itunes.apple.com/search?term=${encodeURIComponent(cleanName)}&entity=musicArtist&limit=3`;
    const itunesRes = await fetch(itunesUrl).catch(() => null);
    if (itunesRes && itunesRes.ok) {
      const itunesData = await itunesRes.json().catch(() => null);
      const results = (itunesData?.results as Array<Record<string, unknown>>) || [];
      const hit = results.find(
        (r) => normalizeName(String(r.artistName || '')) === key,
      ) || results[0];

      const artistLink = hit?.artistLinkUrl ? String(hit.artistLinkUrl).split('?')[0] : null;
      if (artistLink) {
        // Fetch artist page via extension bridge (bypasses CORS)
        const html = await lyricsGet(artistLink, { route: 'extension' }).catch(() => null);
        if (html) {
          const ogMatch =
            html.match(/property="og:image"\s+content="([^"]+)"/i) ||
            html.match(/content="([^"]+)"\s+property="og:image"/i);
          if (ogMatch && ogMatch[1]) {
            const ogUrl = ogMatch[1];
            if (
              ogUrl.includes('AMCArtistImages') ||
              ogUrl.includes('Features') ||
              ogUrl.includes('/sizeXsizecc.jpg')
            ) {
              return ogUrl.replace(/\/\d+x\d+[^/]*\.(jpg|png|webp)$/i, '/600x600cc.jpg');
            }
          }
        }
      }
    }
  } catch {
    // Ignore fetch error
  }

  // 2. Fallback to existing fetchAppleArtistArt
  try {
    const art = await fetchAppleArtistArt(cleanName);
    if (art?.heroUrl) {
      return art.heroUrl;
    }
  } catch {
    // Ignore error
  }

  return null;
}

/**
 * Hook to retrieve multiple artist portrait URLs in parallel.
 */
export function useArtistPortraits(artistNames: string[]) {
  const cleanNames = Array.from(new Set(artistNames.map((n) => n.trim()).filter(Boolean)));

  const queries = useQueries({
    queries: cleanNames.map((name) => ({
      queryKey: ['artist-portrait', normalizeName(name)],
      queryFn: () => fetchArtistPortrait(name),
      staleTime: 24 * 60 * 60_000, // 24 hours
      gcTime: 48 * 60 * 60_000,
    })),
  });

  const photoMap: Record<string, string> = {};
  // Pre-seed with verified portraits
  for (const [k, v] of Object.entries(VERIFIED_ARTIST_PORTRAITS)) {
    photoMap[normalizeName(k)] = v;
    photoMap[k.toLowerCase()] = v;
  }

  cleanNames.forEach((name, idx) => {
    const url = queries[idx]?.data;
    if (url) {
      photoMap[normalizeName(name)] = url;
      photoMap[name.toLowerCase()] = url;
    }
  });

  return photoMap;
}
