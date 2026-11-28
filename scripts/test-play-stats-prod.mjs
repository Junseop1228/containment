import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { readProductionStats } from './play-stats-prod.mjs';

const project = 'demo-stats-double';
const args = ['--project', project];
const cli = fileURLToPath(new URL('./play-stats-prod.mjs', import.meta.url));
const accountA = 'fake-raw-uid-A';
const accountB = 'fake-raw-uid-B';
const displayName = 'duplicate@example.invalid';
const token = 'fake-access-token';
const prefix = `/v1/projects/${project}/databases/(default)/documents/`;

const str = stringValue => ({ stringValue });
const doc = (name, fields) => ({ name, fields });
const facts = runId => ({
  mapValue: { fields: {
    run_id: str(runId),
    p1_completed: { booleanValue: true },
    p2_completed: { booleanValue: false },
    p3_completed: { booleanValue: false },
  } },
});
const history = runId => doc(`users/${accountA}/ending_history/${runId}`, {
  user_id: str(accountA), run_id: str(runId), ending_id: str('CLEAN_SLATE'), facts: facts(runId),
});
const currentA = doc(`users/${accountA}/game_saves/current`, {
  user_id: str(accountA), current_state: str('completed'),
  current_run_id: str('run-2'), completed_run_id: str('run-2'),
});

function double(override = () => undefined) {
  const pages = [];
  const accessToken = () => token;
  async function request(rawUrl, options) {
    const url = new URL(rawUrl);
    assert.equal(url.origin, 'https://firestore.googleapis.com');
    assert.ok(url.pathname.startsWith(prefix));
    assert.equal(options.method, 'GET');
    assert.equal(options.headers.Authorization, `Bearer ${token}`);
    assert.equal(options.headers['X-Goog-User-Project'], project);

    const path = url.pathname.slice(prefix.length);
    const page = url.searchParams.get('pageToken');
    pages.push([path, page]);
    const forced = override(path, page);
    if (forced) return forced;
    if (path === 'users') {
      assert.equal(url.searchParams.get('showMissing'), 'true');
      const id = page ? accountB : accountA;
      return Response.json({
        documents: [doc(`users/${id}`, { display_name: str(displayName) })],
        ...(page ? {} : { nextPageToken: 'next-user' }),
      });
    }
    if (path === `users/${accountA}/game_saves/current`) return Response.json(currentA);
    if (path === `users/${accountB}/game_saves/current`) {
      return Response.json({ error: { status: 'NOT_FOUND' } }, { status: 404 });
    }
    if (path === `users/${accountA}/ending_history`) {
      return Response.json(page
        ? { documents: [history('run-2')] }
        : { documents: [history('run-1')], nextPageToken: 'next-history' });
    }
    if (path === `users/${accountB}/ending_history`) return Response.json({});
    throw new Error('Unexpected stub request.');
  }
  return { accessToken, request, pages };
}

test('CLI rejects missing project before consulting credentials', async () => {
  const child = spawnSync(process.execPath, [cli], { encoding: 'utf8' });
  assert.equal(child.status, 1);
  assert.equal(child.stdout, '');
  assert.match(child.stderr, /--project/);
  await assert.rejects(readProductionStats([], {
    accessToken: () => assert.fail('Credentials queried before argument validation'),
  }), /Usage/);
});

test('paginates profiles and history, resolves completed current, and emits aliases only', async () => {
  const backend = double();
  const report = await readProductionStats(args, backend);
  assert.deepEqual(report.totals, {
    users_with_clear: 1, completed_runs_by_ending: { CLEAN_SLATE: 2 },
  });
  assert.equal(report.users.length, 2);
  const first = report.users.find(user => user.completed_runs === 2);
  const second = report.users.find(user => user.completed_runs === 0);
  assert.notEqual(first.player_alias, second.player_alias);
  assert.deepEqual(first.current, { state: 'completed', p1: true, p2: false, p3: false });
  assert.deepEqual(first.discovered_endings, ['CLEAN_SLATE']);
  assert.deepEqual(second.current, { state: '게임 저장 미확인' });
  assert.ok(backend.pages.some(([path, page]) => path === 'users' && page === 'next-user'));
  assert.ok(backend.pages.some(([path, page]) => path.endsWith('/ending_history') && page === 'next-history'));
  const output = JSON.stringify(report);
  for (const privateValue of [accountA, accountB, displayName, token, 'run-2']) {
    assert.ok(!output.includes(privateValue));
  }
});

test('permission denial and non-document 404 do not become missing game saves', async () => {
  for (const [status, message] of [[403, /permission denied/], [404, /HTTP 404/]]) {
    await assert.rejects(readProductionStats(args, double(path => {
      if (path === `users/${accountB}/game_saves/current`) {
        return new Response('untrusted server message', { status });
      }
    })), message);
  }
});

test('later-page network failure and broken completion reference produce no report', async () => {
  await assert.rejects(readProductionStats(args, double((path, page) => {
    if (page === 'next-history') throw new Error('private network details');
  })), /network request failed/);
  await assert.rejects(readProductionStats(args, double((path, page) => {
    if (page === 'next-history') return Response.json({});
  })), /missing completed-run reference/);
});
