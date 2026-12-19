'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');

const PORT = Number(process.env.PORT || 7001);
const SEEDS_DIR = path.resolve(process.env.SEEDS_DIR || path.join(__dirname, '..', 'profile_seeds'));
const MAX_ITEMS = Number(process.env.MAX_ITEMS || 40);

function loadProfiles() {
  if (!fs.existsSync(SEEDS_DIR)) return {};
  const map = {};
  for (const file of fs.readdirSync(SEEDS_DIR)) {
    if (!file.endsWith('.json') || file === 'index.json') continue;
    try {
      const data = JSON.parse(fs.readFileSync(path.join(SEEDS_DIR, file), 'utf8'));
      const id = data.profile_id || path.basename(file, '.json');
      map[id] = data;
    } catch (err) {
      console.error(`Failed to load ${file}:`, err.message);
    }
  }
  return map;
}

function buildManifest(profiles) {
  const catalogs = [];
  for (const [profileId, data] of Object.entries(profiles)) {
    catalogs.push({
      type: 'series',
      id: `nf-series-${profileId}`,
      name: `Recently Watched Shows (${profileId})`,
      extra: [{ name: 'skip', isRequired: false }],
    });
    catalogs.push({
      type: 'movie',
      id: `nf-movies-${profileId}`,
      name: `Recently Watched Movies (${profileId})`,
      extra: [{ name: 'skip', isRequired: false }],
    });
  }

  return {
    id: 'local.nas.netflix.seeds',
    version: '1.0.0',
    name: 'Local Profile History (NAS)',
    description: 'Zero-dependency Stremio catalog addon serving per-profile rows from imported Netflix CSV seeds.',
    resources: ['catalog'],
    types: ['movie', 'series'],
    catalogs,
  };
}

function toMetaPreview(item, type, index) {
  const slug = encodeURIComponent(item.title.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, ''));
  return {
    id: `local:${type}:${slug || index}`,
    type,
    name: item.title,
    description: type === 'series'
      ? `Watched ${item.watch_count} ep(s) · Last: ${item.last_watched || 'unknown'}`
      : `Watched ${item.watch_count}x · Last: ${item.last_watched || 'unknown'}`,
    releaseInfo: (item.last_watched || '').slice(0, 4) || undefined,
  };
}

function sendJson(res, status, body) {
  const payload = JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': '*',
    'Cache-Control': 'public, max-age=60',
  });
  res.end(payload);
}

const server = http.createServer((req, res) => {
  const url = new URL(req.url || '/', `http://localhost:${PORT}`);
  const pathname = url.pathname;

  if (req.method === 'OPTIONS') {
    res.writeHead(204, {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Headers': '*',
      'Access-Control-Allow-Methods': 'GET, OPTIONS',
    });
    return res.end();
  }

  const profiles = loadProfiles();

  if (pathname === '/health') {
    return sendJson(res, 200, { ok: true, profiles: Object.keys(profiles), seedsDir: SEEDS_DIR });
  }

  if (pathname === '/manifest.json') {
    return sendJson(res, 200, buildManifest(profiles));
  }

  // Matches /catalog/<type>/<id>.json or /catalog/<type>/<id>/skip=<n>.json
  const match = pathname.match(/^\/catalog\/(movie|series)\/([^/]+?)(?:\/([^/]+))?\.json$/);
  if (match) {
    const [, type, catalogId, extraRaw] = match;
    const skipMatch = extraRaw && extraRaw.match(/skip=(\d+)/);
    const skip = skipMatch ? Number(skipMatch[1]) : 0;

    const profileId = catalogId.replace(/^nf-(series|movies)-/, '');
    const profile = profiles[profileId];
    if (!profile) return sendJson(res, 200, { metas: [] });

    const list = type === 'series' ? (profile.series || []) : (profile.movies || []);
    const metas = list.slice(skip, skip + MAX_ITEMS).map((item, i) => toMetaPreview(item, type, skip + i));
    return sendJson(res, 200, { metas });
  }

  return sendJson(res, 404, { error: 'Not found' });
});

server.listen(PORT, '0.0.0.0', () => {
  const profiles = Object.keys(loadProfiles());
  console.log(`local-rec-addon listening on http://0.0.0.0:${PORT}/manifest.json`);
  console.log(`Loaded profiles from ${SEEDS_DIR}: ${profiles.join(', ') || '(none)'}`);
});
