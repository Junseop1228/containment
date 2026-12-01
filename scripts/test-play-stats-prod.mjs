import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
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

const aggregateArgs = [...args, '--aggregate'];

test('publication writes only the aggregate document with a compare-and-set precondition', async () => {
  for (const updateTime of [null, '2026-12-01T03:00:00.123456Z']) {
    const backend = double();
    let writes = 0;
    const result = await readProductionStats([...args, '--publish'], {
      accessToken: backend.accessToken,
      async request(rawUrl, options) {
        const url = new URL(rawUrl);
        if (!url.pathname.endsWith('/public_stats/ending_summary')) return backend.request(rawUrl, options);
        if (options.method === 'GET') {
          return updateTime
            ? Response.json({ updateTime })
            : Response.json({ error: { status: 'NOT_FOUND' } }, { status: 404 });
        }
        writes++;
        assert.equal(options.method, 'PATCH');
        assert.equal(url.searchParams.get('currentDocument.updateTime'), updateTime);
        assert.equal(url.searchParams.get('currentDocument.exists'), updateTime ? null : 'false');
        const { fields: payload } = JSON.parse(options.body);
        assert.equal(Object.keys(payload).length, 11);
        assert.equal(payload.schema_version.integerValue, '1');
        assert.equal(payload.ending_player_counts.mapValue.fields.CLEAN_SLATE.integerValue, '1');
        for (const privateValue of [accountA, accountB, displayName, 'run-2', token]) {
          assert.ok(!options.body.includes(privateValue));
        }
        return Response.json({});
      },
    });
    assert.equal(writes, 1);
    assert.deepEqual(Object.keys(result).sort(), ['document', 'generated_at', 'schema_version']);
    assert.equal(result.document, 'public_stats/ending_summary');
  }
});

test('publication surfaces permission and concurrent update failures without retrying the write', async () => {
  for (const [status, message] of [[403, /permission denied/], [412, /changed during publication/]]) {
    const backend = double();
    let writes = 0;
    await assert.rejects(readProductionStats([...args, '--publish'], {
      accessToken: backend.accessToken,
      async request(rawUrl, options) {
        if (!new URL(rawUrl).pathname.endsWith('/public_stats/ending_summary')) {
          return backend.request(rawUrl, options);
        }
        if (options.method === 'GET') return Response.json({ updateTime: '2026-12-01T03:00:00Z' });
        writes++;
        return Response.json({ error: { message: token } }, { status });
      },
    }), message);
    assert.equal(writes, 1);
  }
});

const accountC = 'fake-raw-uid-C';

// Keep the wire keys in sync with the app's source of truth.
const kotlin = readFileSync(new URL(
  '../app/src/main/java/com/example/containment/story/EndingRules.kt', import.meta.url,
), 'utf8');
const endingIds = kotlin.match(/enum class EndingId\s*\{([^}]+)\}/)[1]
  .split(',').map(id => id.trim()).filter(Boolean);

test('aggregate counts distinct discoveries and per-account runs across pages and restarts', async () => {
  function run(uid, runId, ending) {
    return doc(`users/${uid}/ending_history/${runId}`, {
      user_id: str(uid), run_id: str(runId), ending_id: str(ending), facts: facts(runId),
    });
  }

  let restarted = false;
  const backend = double((path, page) => {
    if (path === 'users' && page === 'next-user') {
      return Response.json({
        documents: [doc(`users/${accountB}`, { display_name: str(displayName) })],
        nextPageToken: 'last-user',
      });
    }
    if (path === 'users' && page === 'last-user') {
      return Response.json({ documents: [doc(`users/${accountC}`, { display_name: str(displayName) })] });
    }
    if (path === `users/${accountA}/game_saves/current` && restarted) {
      return Response.json(doc(path, {
        user_id: str(accountA), current_state: str('active'),
        current_run_id: str('fresh-run'), active_facts: facts('fresh-run'),
      }));
    }
    if (path === `users/${accountA}/ending_history` && page === 'next-history') {
      return Response.json({ documents: [
        history('run-2'), history('run-3'), run(accountA, 'run-4', 'LAST_WORDS'),
      ] });
    }
    if (path === `users/${accountB}/game_saves/current`) {
      return Response.json(doc(path, {
        user_id: str(accountB), current_state: str('completed'),
        current_run_id: str('run-1'), completed_run_id: str('run-1'),
      }));
    }
    if (path === `users/${accountB}/ending_history`) {
      return Response.json({ documents: [run(accountB, 'run-1', 'CLEAN_SLATE')] });
    }
    if (path === `users/${accountC}/game_saves/current`) {
      return Response.json({ error: { status: 'NOT_FOUND' } }, { status: 404 });
    }
    if (path === `users/${accountC}/ending_history`) return Response.json({});
  });

  const aggregate = await readProductionStats(aggregateArgs, backend);
  restarted = true;
  const { generated_at, ...afterRestart } = await readProductionStats(aggregateArgs, backend);
  assert.equal(new Date(generated_at).toISOString(), generated_at);
  assert.deepEqual({ ...afterRestart, generated_at: aggregate.generated_at }, aggregate);

  const emptyCounts = Object.fromEntries(endingIds.map(id => [id, 0]));
  assert.deepEqual(afterRestart, {
    schema_version: 1,
    registered_users: 3,
    users_with_confirmed_save: 2,
    users_without_confirmed_save: 1,
    users_with_clear: 2,
    total_completed_runs: 5,
    completed_runs_by_ending: { ...emptyCounts, CLEAN_SLATE: 4, LAST_WORDS: 1 },
    ending_player_counts: { ...emptyCounts, CLEAN_SLATE: 2, LAST_WORDS: 1 },
    confirmed_save_ending_player_counts: { ...emptyCounts, CLEAN_SLATE: 2, LAST_WORDS: 1 },
    total_ending_discoveries: 3,
  });
  const { completed_runs_by_ending: runs, ending_player_counts: players } = aggregate;
  assert.equal(runs.CLEAN_SLATE / aggregate.total_completed_runs * 100, 80);
  assert.equal((players.CLEAN_SLATE / aggregate.registered_users * 100).toFixed(2), '66.67');
  assert.equal(aggregate.confirmed_save_ending_player_counts.CLEAN_SLATE /
    aggregate.users_with_confirmed_save * 100, 100);
  assert.equal((players.CLEAN_SLATE / aggregate.total_ending_discoveries * 100).toFixed(2), '66.67');

  const output = JSON.stringify(aggregate);
  for (const privateValue of [accountA, accountB, accountC, displayName, token,
    'run-1', 'run-2', 'fresh-run', 'player_alias', 'current', 'p1']) {
    assert.ok(!output.includes(privateValue));
  }
  const report = await readProductionStats(args, backend);
  assert.deepEqual(report.totals, {
    users_with_clear: 2, completed_runs_by_ending: { CLEAN_SLATE: 4, LAST_WORDS: 1 },
  });
});

test('aggregate emits zero counts and zero denominators for an empty population', async () => {
  const backend = double(path => path === 'users' ? Response.json({}) : undefined);
  const { generated_at, ...payload } = await readProductionStats(aggregateArgs, backend);
  const empty = Object.fromEntries(endingIds.map(id => [id, 0]));
  assert.deepEqual(payload, {
    schema_version: 1,
    registered_users: 0,
    users_with_confirmed_save: 0,
    users_without_confirmed_save: 0,
    users_with_clear: 0,
    total_completed_runs: 0,
    completed_runs_by_ending: empty,
    ending_player_counts: empty,
    confirmed_save_ending_player_counts: empty,
    total_ending_discoveries: 0,
  });
});

test('aggregate rejects duplicate account roots across pages without exposing their IDs', async () => {
  const backend = double((path, page) => {
    if (path === 'users' && page === 'next-user') {
      return Response.json({ documents: [doc(`users/${accountA}`, {})] });
    }
  });
  await assert.rejects(readProductionStats(aggregateArgs, backend), {
    message: 'Duplicate Firestore account root.',
  });
});

test('aggregate keeps historical endings without a current save outside the confirmed-save numerator', async () => {
  const backend = double((path, page) => {
    if (path === `users/${accountB}/ending_history`) {
      const historical = history('run-1');
      historical.name = `users/${accountB}/ending_history/run-1`;
      historical.fields.user_id = str(accountB);
      return Response.json({ documents: [historical] });
    }
  });
  const aggregate = await readProductionStats(aggregateArgs, backend);
  assert.equal(aggregate.registered_users, 2);
  assert.equal(aggregate.users_with_confirmed_save, 1);
  assert.equal(aggregate.users_without_confirmed_save, 1);
  assert.equal(aggregate.users_with_clear, 2);
  assert.equal(aggregate.completed_runs_by_ending.CLEAN_SLATE, 3);
  assert.equal(aggregate.total_completed_runs, 3);
  assert.equal(aggregate.ending_player_counts.CLEAN_SLATE, 2);
  assert.equal(aggregate.total_ending_discoveries, 2);
  assert.equal(aggregate.confirmed_save_ending_player_counts.CLEAN_SLATE, 1);
  assert.equal(aggregate.confirmed_save_ending_player_counts.CLEAN_SLATE /
    aggregate.users_with_confirmed_save * 100, 100);
});

test('aggregate fails closed for invalid ending IDs, pagination and backend failures', async () => {
  const cases = [
    ['users', 'next-user', () => Response.json({ nextPageToken: 'next-user' }), /pagination token/],
    [`users/${accountA}/ending_history`, 'next-history', () => {
      const invalid = history('run-2');
      invalid.fields.ending_id = str('sensitive-unrecognized-value');
      return Response.json({ documents: [invalid] });
    }, /^Error: Invalid ending ID in ending_history document\.$/],
    [`users/${accountA}/game_saves/current`, null,
      () => new Response(null, { status: 403 }), /permission denied/],
    [`users/${accountA}/ending_history`, 'next-history',
      () => { throw new Error('private network details'); }, /network request failed/],
  ];
  for (const [target, token, respond, error] of cases) {
    await assert.rejects(readProductionStats(aggregateArgs, double((path, page) =>
      path === target && page === token ? respond() : undefined,
    )), error);
  }
});
