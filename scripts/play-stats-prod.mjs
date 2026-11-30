import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { readPlayStats } from './play-stats-report.mjs';

function activeAccessToken() {
  const windows = process.platform === 'win32';
  const command = windows ? 'cmd.exe' : 'gcloud';
  const args = windows
    ? ['/d', '/c', 'gcloud.cmd auth print-access-token --quiet']
    : ['auth', 'print-access-token', '--quiet'];
  try {
    return execFileSync(command, args, {
      encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], timeout: 30_000,
      windowsHide: true,
    }).trim();
  } catch {
    throw new Error('Could not use the active Google Cloud CLI credentials.');
  }
}

function alias(project, uid) {
  const digest = createHash('sha256').update(project).update('\0').update(uid).digest('hex');
  return `player-${digest.slice(0, 24)}`;
}

export async function readProductionStats(args, { request = fetch, accessToken = activeAccessToken } = {}) {
  const [flag, project, output] = args;
  const aggregate = output === '--aggregate';
  if ((args.length !== 2 && !(args.length === 3 && aggregate)) ||
      flag !== '--project' || !/^[a-z][a-z0-9-]{4,28}[a-z0-9]$/.test(project ?? '')) {
    throw new Error('Usage: node scripts/play-stats-prod.mjs --project <project-id> [--aggregate]');
  }
  const token = await accessToken();
  if (!token) throw new Error('No Google Cloud access token available.');
  const base = `https://firestore.googleapis.com/v1/projects/${project}/databases/(default)/documents`;

  async function get(path, query, allowMissing) {
    let response;
    try {
      response = await request(`${base}/${path}?${query}`, {
        method: 'GET',
        headers: { Authorization: `Bearer ${token}`, 'X-Goog-User-Project': project },
        redirect: 'error',
        signal: AbortSignal.timeout(10_000),
      });
    } catch {
      throw new Error('Firestore network request failed or timed out.');
    }
    if (!response.ok) {
      const status = response.status;
      if (allowMissing && status === 404) {
        const body = await response.json().catch(() => null);
        if (body?.error?.status === 'NOT_FOUND') return null;
      }
      if (status === 403) throw new Error('Firestore read permission denied (HTTP 403).');
      throw new Error(`Firestore read failed (HTTP ${status}).`);
    }
    return response.json().catch(() => { throw new Error('Invalid Firestore response.'); });
  }

  const report = await readPlayStats(get, { aggregate });
  if (aggregate) return report;

  const users = report.users.map(user => {
    const { run_id: ignoredRunId, ...current } = user.current;
    return {
      player_alias: alias(project, user.user_id),
      current,
      completed_runs: user.completed_runs,
      discovered_endings: user.discovered_endings,
    };
  });
  users.sort((a, b) => a.player_alias.localeCompare(b.player_alias));
  return { users, totals: report.totals };
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    const report = await readProductionStats(process.argv.slice(2));
    console.log(JSON.stringify(report, null, 2));
  } catch (error) {
    // Raw SDK/child process errors can include account details or request contents.
    console.error(error.constructor === Error ? error.message : 'Invalid Firestore report data.');
    process.exitCode = 1;
  }
}
