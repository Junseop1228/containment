import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { endingIds, readPlayStats } from './play-stats-report.mjs';

const endingSummaryPath = 'public_stats/ending_summary';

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

function aggregateFields(report) {
  function count(value) {
    if (!Number.isSafeInteger(value) || value < 0) throw new Error('Invalid aggregate count.');
    return { integerValue: String(value) };
  }
  function distribution(values) {
    return { mapValue: { fields: Object.fromEntries(endingIds.map(id => [id, count(values[id])])) } };
  }

  if (report.schema_version !== 1 || new Date(report.generated_at).toISOString() !== report.generated_at) {
    throw new Error('Invalid aggregate metadata.');
  }
  return {
    schema_version: count(report.schema_version),
    generated_at: { stringValue: report.generated_at },
    registered_users: count(report.registered_users),
    users_with_confirmed_save: count(report.users_with_confirmed_save),
    users_without_confirmed_save: count(report.users_without_confirmed_save),
    users_with_clear: count(report.users_with_clear),
    total_completed_runs: count(report.total_completed_runs),
    total_ending_discoveries: count(report.total_ending_discoveries),
    completed_runs_by_ending: distribution(report.completed_runs_by_ending),
    ending_player_counts: distribution(report.ending_player_counts),
    confirmed_save_ending_player_counts: distribution(report.confirmed_save_ending_player_counts),
  };
}

export async function readProductionStats(args, { request = fetch, accessToken = activeAccessToken } = {}) {
  const [flag, project, output] = args;
  const publish = output === '--publish';
  const aggregate = output === '--aggregate' || publish;
  if ((args.length !== 2 && !(args.length === 3 && aggregate)) ||
      flag !== '--project' || !/^[a-z][a-z0-9-]{4,28}[a-z0-9]$/.test(project ?? '')) {
    throw new Error('Usage: node scripts/play-stats-prod.mjs --project <project-id> [--aggregate|--publish]');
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

  // Capture the existing document before scanning private inputs. Parallel publishers
  // cannot replace a snapshot written since this scan started.
  const previous = publish ? await get(endingSummaryPath, '', true) : null;
  const report = await readPlayStats(get, { aggregate });
  if (publish) {
    const query = new URLSearchParams();
    if (previous) {
      if (typeof previous.updateTime !== 'string' || !previous.updateTime) {
        throw new Error('Aggregate document has no update time.');
      }
      query.set('currentDocument.updateTime', previous.updateTime);
    } else {
      query.set('currentDocument.exists', 'false');
    }
    const body = JSON.stringify({ fields: aggregateFields(report) });
    let response;
    try {
      response = await request(`${base}/${endingSummaryPath}?${query}`, {
        method: 'PATCH',
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json',
          'X-Goog-User-Project': project,
        },
        body,
        redirect: 'error',
        signal: AbortSignal.timeout(10_000),
      });
    } catch {
      throw new Error('Could not confirm aggregate publication. Check the document before retrying.');
    }
    if (!response.ok) {
      if (response.status === 403) throw new Error('Aggregate publication permission denied (HTTP 403).');
      if ([409, 412].includes(response.status)) throw new Error('Aggregate changed during publication. Run a fresh publication.');
      throw new Error(`Aggregate publication failed (HTTP ${response.status}).`);
    }
    return { document: endingSummaryPath, schema_version: report.schema_version, generated_at: report.generated_at };
  }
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
