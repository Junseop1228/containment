import { readPlayStats } from './play-stats-report.mjs';

// Read-only reporting for the local backup emulator. No Firebase credentials are loaded.
const project = 'demo-containment-backup';
const host = process.env.FIRESTORE_EMULATOR_HOST;
if (host !== '127.0.0.1:8080' && host !== 'localhost:8080') {
  throw new Error('Set FIRESTORE_EMULATOR_HOST to 127.0.0.1:8080 or localhost:8080.');
}
const base = `http://${host}/v1/projects/${project}/databases/(default)/documents`;

async function get(path, query, allowMissing = false) {
  const response = await fetch(`${base}/${path}?${query}`, {
    headers: { Authorization: 'Bearer owner' }, // Local Emulator special credential.
    redirect: 'error',
    signal: AbortSignal.timeout(10_000),
  });
  if (allowMissing && response.status === 404) return null;
  if (!response.ok) throw new Error(`Firestore Emulator returned HTTP ${response.status}`);
  return response.json();
}

console.log(JSON.stringify(await readPlayStats(get), null, 2));
