import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

// Run on a disposable demo-containment-backup emulator.
const host = process.env.FIRESTORE_EMULATOR_HOST;
assert.equal(host, '127.0.0.1:8080');
const base = `http://${host}/v1/projects/demo-containment-backup/databases/(default)/documents`;
const report = fileURLToPath(new URL('./play-stats.mjs', import.meta.url));

function fields(object) {
  return Object.fromEntries(Object.entries(object).map(([key, value]) => [key, encode(value)]));
}

function encode(value) {
  if (value === null) return { nullValue: null };
  if (typeof value === 'boolean') return { booleanValue: value };
  if (typeof value === 'string') return { stringValue: value };
  if (Number.isInteger(value)) return { integerValue: String(value) };
  return { mapValue: { fields: fields(value) } };
}

async function put(path, document) {
  const body = fields(document);
  if (path.endsWith('/game_saves/current')) body.updated_at = { timestampValue: '2026-11-24T00:00:00Z' };
  const response = await fetch(`${base}/${path}`, {
    method: 'PATCH',
    headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
    body: JSON.stringify({ fields: body }),
    redirect: 'error',
    signal: AbortSignal.timeout(10_000),
  });
  assert.equal(response.status, 200, 'Emulator fixture write');
}

function identity(id) {
  return { user_id: id, local_owner_id: `test-owner-${id}`, backup_schema_version: 1 };
}

function facts(runId, p1, p2 = false, p3 = false) {
  return { run_id: runId, tutorial_completed: p1, p1_completed: p1, p2_completed: p2, p3_completed: p3 };
}

function current(id, runId, revision, state, payload) {
  return {
    ...identity(id), source_id: `test-source-${id}`, local_schema_version: 6, local_revision: revision,
    current_run_id: runId, current_state: state, last_start: null, server_version: revision,
    last_backup_request_id: `test-${id}-${revision}`, request_digest: '0'.repeat(64), ...payload,
  };
}

function readReport(...args) {
  return JSON.parse(execFileSync(process.execPath, [report, ...args], { encoding: 'utf8' }));
}

const A = 'test-A';
const B = 'test-B';
const C = 'test-C';
for (const [id, name] of [[A, '테스트 플레이어'], [B, '테스트 플레이어'], [C, '테스트 C']]) {
  await put(`users/${id}`, { user_id: id, display_name: name });
}
for (const run of ['a-run-1', 'a-run-2']) {
  await put(`users/${A}/ending_history/${run}`, {
    ...identity(A), run_id: run, facts: facts(run, true, true, true), ending_id: 'CLEAN_SLATE',
    trust_score: 0, control_score: 10, completed_at_ms: 100,
  });
}
await put(`users/${A}/game_saves/current`, current(A, 'a-run-2', 2, 'completed', {
  completed_run_id: 'a-run-2',
}));
await put(`users/${B}/game_saves/current`, current(B, 'b-run-1', 1, 'active', {
  active_facts: facts('b-run-1', true),
}));

const totals = { users_with_clear: 1, completed_runs_by_ending: { CLEAN_SLATE: 2 } };
const completed = readReport();
assert.equal(completed.users.length, 3);
assert.deepEqual(completed.totals, totals);
assert.deepEqual(completed.users[0].current, {
  state: 'completed', run_id: 'a-run-2', p1: true, p2: true, p3: true,
});
assert.equal(completed.users[0].completed_runs, 2);
assert.deepEqual(completed.users[0].discovered_endings, ['CLEAN_SLATE']);

await put(`users/${A}/game_saves/current`, current(A, 'a-run-3', 3, 'active', {
  active_facts: facts('a-run-3', false),
  last_start: { request_id: 'test-start', expected_run_id: 'a-run-2', new_run_id: 'a-run-3' },
}));

const restarted = readReport();
assert.deepEqual(restarted, {
  users: [
    { ...completed.users[0], current: { state: 'active', run_id: 'a-run-3', p1: false, p2: false, p3: false } },
    {
      user_id: B, display_name: '테스트 플레이어',
      current: { state: 'active', run_id: 'b-run-1', p1: true, p2: false, p3: false },
      completed_runs: 0, discovered_endings: [],
    },
    {
      user_id: C, display_name: '테스트 C', current: { state: '게임 저장 미확인' },
      completed_runs: 0, discovered_endings: [],
    },
  ],
  totals,
});
const { generated_at, ...aggregate } = readReport('--aggregate');
assert.equal(new Date(generated_at).toISOString(), generated_at);
const zeroCounts = Object.fromEntries([
  'CLEAN_SLATE', 'LAST_WORDS', 'RESIDUAL_SIGNAL', 'TAKEOVER', 'OPEN_DOOR',
  'MUTUAL_AGREEMENT', 'SEALED_ARCHIVE', 'THE_WITNESS', 'BROKEN_PROTOCOL',
].map(id => [id, 0]));
const oneDiscovery = { ...zeroCounts, CLEAN_SLATE: 1 };
assert.deepEqual(aggregate, {
  schema_version: 1,
  registered_users: 3,
  users_with_confirmed_save: 2,
  users_without_confirmed_save: 1,
  users_with_clear: 1,
  total_completed_runs: 2,
  completed_runs_by_ending: { ...zeroCounts, CLEAN_SLATE: 2 },
  ending_player_counts: oneDiscovery,
  confirmed_save_ending_player_counts: oneDiscovery,
  total_ending_discoveries: 1,
});
console.log('Legacy completion/restart and public aggregate assertions passed.');
console.log('Play statistics Emulator checks passed.');
