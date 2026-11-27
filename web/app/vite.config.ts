import { readFileSync } from 'node:fs';
import { fileURLToPath, URL } from 'node:url';
import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig, loadEnv } from 'vite';

// The development extension's id, pinned by its manifest `key`
// (web/extension/dev-key/). Read at build time so the page can message it.
function devExtensionId(): string {
  try {
    return readFileSync(new URL('../extension/dev-key/extension-id.txt', import.meta.url), 'utf8').trim();
  } catch {
    return '';
  }
}

// The party server's address stays out of the repo: .env.local here, a
// Cloudflare Pages variable in production. Without it Listen Together can't
// make a party, so a production build stops instead of shipping that.
function requirePartyServer(mode: string): void {
  const env = loadEnv(mode, fileURLToPath(new URL('.', import.meta.url)), 'VITE_');
  if (!env.VITE_PARTY_SERVER_URL?.trim()) {
    throw new Error('VITE_PARTY_SERVER_URL is not set (app/.env.local, or the Cloudflare Pages environment).');
  }
}

// Helper plugin for local dev to provide Apple Music token and prevent CORS
function appleMusicDevPlugin() {
  let cachedToken: { token: string; expiresAt: number } | null = null;
  return {
    name: 'apple-music-dev-proxy',
    configureServer(server: import('vite').ViteDevServer) {
      server.middlewares.use(async (req, res, next) => {
        if (req.url === '/api/apple-token' || req.url === '/api/apple/token') {
          const now = Date.now();
          if (cachedToken && now < cachedToken.expiresAt) {
            res.setHeader('Content-Type', 'application/json');
            res.end(JSON.stringify({ token: cachedToken.token }));
            return;
          }
          try {
            const htmlRes = await fetch('https://music.apple.com/us/new', {
              headers: {
                'User-Agent':
                  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36',
              },
            });
            const html = await htmlRes.text();
            const scriptMatch = html.match(/\/assets\/index~[^"]+\.js/);
            if (scriptMatch) {
              const jsRes = await fetch(`https://music.apple.com${scriptMatch[0]}`);
              const js = await jsRes.text();
              const tokenMatch = js.match(/eyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/);
              if (tokenMatch) {
                cachedToken = { token: tokenMatch[0], expiresAt: now + 3600_000 };
                res.setHeader('Content-Type', 'application/json');
                res.end(JSON.stringify({ token: tokenMatch[0] }));
                return;
              }
            }
            res.statusCode = 502;
            res.setHeader('Content-Type', 'application/json');
            res.end(JSON.stringify({ error: 'Token not found in Apple Music scripts' }));
          } catch (err: unknown) {
            res.statusCode = 500;
            res.setHeader('Content-Type', 'application/json');
            res.end(JSON.stringify({ error: String(err) }));
          }
          return;
        }
        next();
      });
    },
  };
}

export default defineConfig(({ command, mode }) => {
  if (command === 'build') requirePartyServer(mode);
  return {
    plugins: [react(), tailwindcss(), appleMusicDevPlugin()],
    define: {
      DEV_EXTENSION_ID: JSON.stringify(devExtensionId()),
    },
    resolve: {
      alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
    },
    // AutoMix's analysis worker (playback/automix): essentia.js's 2021-era
    // Emscripten glue breaks under dep pre-bundling, and the worker is a module.
    optimizeDeps: { exclude: ['essentia.js'] },
    worker: { format: 'es' },
    server: {
      // The extension's externally_connectable and DNR rules name this origin
      // exactly, so the port must not drift to 5174 when 5173 is busy.
      port: 5173,
      strictPort: true,
      proxy: {
        '/api/apple': {
          target: 'https://amp-api.music.apple.com',
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api\/apple/, '/v1/catalog'),
          headers: {
            Origin: 'https://music.apple.com',
            Referer: 'https://music.apple.com/',
            'User-Agent':
              'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36',
          },
        },
      },
    },
  };
});
