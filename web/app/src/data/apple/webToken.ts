import { lyricsGet } from '@/lyrics/http';

let appleToken: Promise<string | null> | null = null;

export function invalidateAppleToken(): void {
  appleToken = null;
}

/**
 * Apple's web player token, retrieved via dev-server proxy endpoint in local dev,
 * or scraped from Apple Music's web player through the extension / lyrics engine.
 */
export function appleWebToken(): Promise<string | null> {
  appleToken ??= (async () => {
    // 1. Try dev server proxy endpoint first (works on localhost without extension or CORS issues)
    if (typeof window !== 'undefined') {
      try {
        const res = await fetch('/api/apple-token', { signal: AbortSignal.timeout(3000) });
        if (res.ok) {
          const data = (await res.json()) as { token?: string };
          if (data?.token && data.token.startsWith('eyJ')) {
            return data.token;
          }
        }
      } catch {
        // Dev proxy not available, fall back to lyricsGet / extension
      }
    }

    // 2. Fall back to scraping via lyricsGet (handles extension route)
    const page = await lyricsGet('https://music.apple.com/us/new', { route: 'extension' });
    const script = page?.match(/\/assets\/index~[^"]+\.js/)?.[0];
    if (!script) return null;
    const source = await lyricsGet(`https://music.apple.com${script}`, { route: 'extension' });
    return source?.match(/eyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/)?.[0] ?? null;
  })().then((token) => {
    if (!token) appleToken = null;
    return token;
  });
  return appleToken;
}
