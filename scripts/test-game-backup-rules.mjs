import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const project = 'demo-containment-users';
const firestoreHost = process.env.FIRESTORE_EMULATOR_HOST;
const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
assert.equal(firestoreHost, '127.0.0.1:8080');
assert.equal(authHost, '127.0.0.1:9099');
const database = `projects/${project}/databases/(default)/documents`;
const base = `http://${firestoreHost}/v1/${database}`;
let checks = 0;

async function signUp(credentials = {}) {
  const response = await fetch(`http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=emulator-only`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ ...credentials, returnSecureToken: true }),
  });
  assert.equal(response.status, 200, 'Emulator signup');
  const { localId: uid, idToken: token } = await response.json();
  return { uid, token };
}

function encode(value) {
  if (value === null) return { nullValue: null };
  if (typeof value === 'string') return { stringValue: value };
  if (typeof value === 'number') return { integerValue: String(value) };
  if (typeof value === 'boolean') return { booleanValue: value };
  return { mapValue: { fields: fields(value) } };
}

function fields(data) {
  return Object.fromEntries(Object.entries(data).map(([key, value]) => [key, encode(value)]));
}

async function check(path, token, status, label, writes) {
  const response = await fetch(`${base}${path}`, {
    method: writes ? 'POST' : 'GET',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    ...(writes ? { body: JSON.stringify({ writes }) } : {}),
  });
  assert.equal(response.status, status, label);
  checks++;
  return response.json();
}

const password = 'local-emulator-test-123';
const nonce = crypto.randomUUID();
const owner = await signUp({ email: `owner-${nonce}@example.invalid`, password });
const other = await signUp({ email: `other-${nonce}@example.invalid`, password });
const guest = await signUp();
const current = `users/${owner.uid}/game_saves/current`;
const history = runId => `users/${owner.uid}/ending_history/${runId}`;
const identity = { user_id: owner.uid, local_owner_id: 'local-owner', backup_schema_version: 1 };

function currentWrite(version, revision, state = 'active', extra = {}) {
  return {
    update: { name: `${database}/${current}`, fields: fields({
      ...identity, source_id: 'local-source', local_schema_version: 6, local_revision: revision,
      current_run_id: 'run-a', current_state: state, last_start: null, server_version: version,
      last_backup_request_id: `request-${version}`, request_digest: 'a'.repeat(64),
      ...(state === 'active' ? { active_facts: { run_id: 'run-a' } } : { completed_run_id: 'run-a' }),
      ...extra,
    }) },
    updateTransforms: [{ fieldPath: 'updated_at', setToServerValue: 'REQUEST_TIME' }],
  };
}

function historyWrite(runId, extra = {}) {
  return { update: { name: `${database}/${history(runId)}`, fields: fields({
    ...identity, run_id: runId, facts: { run_id: runId }, trust_score: 7,
    control_score: 10, ending_id: 'LAST_WORDS', completed_at_ms: 123, ...extra,
  }) } };
}

const commit = (token, status, label, ...writes) => check(':commit', token, status, label, writes);
const get = (path, token, status, label) => check(`/${path}`, token, status, label);

await commit(null, 403, 'Signed-out current write denied', currentWrite(1, 1));
await commit(other.token, 403, 'Foreign current write denied', currentWrite(1, 1));
await commit(owner.token, 403, 'First server version must be one', currentWrite(2, 1));
await commit(owner.token, 200, 'Owner saves v6 active run with P4 fact',
  currentWrite(1, 1, 'active', { active_facts: { run_id: 'run-a', p4_completed: true } }));
await get(current, owner.token, 200, 'Owner reads current');
await get(`users/${guest.uid}/game_saves/current`, guest.token, 403, 'Anonymous account cannot access its backup');
for (const [token, label] of [[null, 'Signed out'], [other.token, 'Other account']]) {
  await get(current, token, 403, `${label}: current read denied`);
  await get(history('run-a'), token, 403, `${label}: ending read denied`);
  await commit(token, 403, `${label}: cannot write current or history`,
    currentWrite(2, 2, 'completed'), historyWrite('run-a'));
}

await commit(owner.token, 403, 'History without current update denied', historyWrite('run-a'));
await commit(owner.token, 403, 'Completed current without history denied', currentWrite(2, 2, 'completed'));
await commit(owner.token, 200, 'Owner commits completed current and history atomically',
  currentWrite(2, 2, 'completed'), historyWrite('run-a'));
await commit(owner.token, 403, 'Combined overwrite of existing history denied',
  currentWrite(3, 3, 'completed'), historyWrite('run-a', { ending_id: 'CLEAN_SLATE' }));
await commit(owner.token, 403, 'Stale server version denied without partial history write',
  currentWrite(2, 2), historyWrite('run-b'));
await commit(owner.token, 403, 'Lower local revision denied', currentWrite(3, 1));
await commit(owner.token, 403, 'Source change denied', currentWrite(3, 3, 'active', { source_id: 'other-source' }));
await commit(owner.token, 403, 'Local owner change denied', currentWrite(3, 3, 'active', { local_owner_id: 'other-owner' }));

const saved = await get(current, owner.token, 200, 'Current survives rejected writes');
assert.equal(saved.fields.server_version.integerValue, '2');
assert.equal(saved.fields.local_revision.integerValue, '2');
assert.equal(saved.fields.completed_run_id.stringValue, 'run-a');
const archived = await get(history('run-a'), owner.token, 200, 'Owner reads immutable history');
assert.equal(archived.fields.ending_id.stringValue, 'LAST_WORDS');
await get(history('run-b'), owner.token, 404, 'Stale commit left no partial history');
const v7 = { local_schema_version: 7, account_evidence: { weather_clue: true, other_record_linked: false } };
await commit(owner.token, 403, 'v7 evidence requires both flags',
  currentWrite(3, 3, 'active', { ...v7, account_evidence: { weather_clue: true } }));
await commit(owner.token, 403, 'v7 rejects non-boolean evidence',
  currentWrite(3, 3, 'active', { ...v7, account_evidence: { ...v7.account_evidence, weather_clue: 'true' } }));
await commit(other.token, 403, 'v7 owner binding preserved', currentWrite(3, 3, 'active', v7));
await commit(owner.token, 200, 'Owner upgrades v6 current to v7', currentWrite(3, 3, 'active', v7));
await commit(owner.token, 403, 'v7 cannot drop permanent weather evidence',
  currentWrite(4, 4, 'active', { ...v7, account_evidence: { weather_clue: false, other_record_linked: true } }));
await commit(owner.token, 403, 'v7 cannot downgrade to v6', currentWrite(4, 4));
await get(current, other.token, 403, 'v7 evidence remains private');
await commit(owner.token, 200, 'Owner adds verified evidence to the v7 payload',
  currentWrite(4, 4, 'active', { ...v7, account_evidence: { ...v7.account_evidence, other_record_linked: true } }));
const summary = 'public_stats/ending_summary';
const aggregate = JSON.parse(readFileSync(
  new URL('../app/src/test/resources/ending-stats-v1-synthetic.json', import.meta.url),
  'utf8',
));
aggregate.generated_at = new Date(aggregate.generated_at).toISOString();
const summaryWrite = data => ({ update: { name: `${database}/${summary}`, fields: fields(data) } });

await get(summary, owner.token, 404, 'Signed-in client can distinguish an unpublished aggregate');
await commit(owner.token, 403, 'Client cannot create aggregate', summaryWrite(aggregate));
await commit('owner', 200, 'Emulator administrator publishes aggregate', summaryWrite(aggregate));
await get(summary, owner.token, 200, 'Signed-in owner can read the global aggregate');
await get(summary, other.token, 200, 'Second account can read the same aggregate');
await get(summary, null, 403, 'Signed-out client cannot read aggregate');
await get(summary, guest.token, 403, 'Anonymous client cannot read aggregate');
await check('/public_stats', owner.token, 403, 'Client cannot list statistics collection');
await commit(owner.token, 403, 'Client cannot overwrite aggregate', summaryWrite(aggregate));
await commit(owner.token, 403, 'Client cannot delete aggregate', { delete: `${database}/${summary}` });
await get(current, other.token, 403, 'Aggregate access does not grant access to another account backup');
await get(history('run-a'), other.token, 403, 'Aggregate access does not grant access to another account history');
await commit('owner', 200, 'Emulator administrator seeds malformed document',
  summaryWrite({ ...aggregate, user_id: 'never-visible' }));
await get(summary, owner.token, 403, 'Client cannot read a document with a non-aggregate field');
await commit('owner', 200, 'Emulator administrator seeds malformed ending counts', summaryWrite({
  ...aggregate, ending_player_counts: { ...aggregate.ending_player_counts, CLEAN_SLATE: 'private-value' },
}));
await get(summary, owner.token, 403, 'Client cannot read a document with a noninteger ending count');

const p4Evidence = { weather_clue: true, other_record_linked: true };
await commit(owner.token, 200, 'v7 wire accepts P4 active facts without new rules',
  currentWrite(5, 5, 'active', { ...v7, account_evidence: p4Evidence,
    current_run_id: 'run-p4', active_facts: { run_id: 'run-p4', p4_completed: true } }));
await commit(owner.token, 200, 'P4 history commits atomically under existing v7 rules',
  currentWrite(6, 6, 'completed', { ...v7, account_evidence: p4Evidence,
    current_run_id: 'run-p4', completed_run_id: 'run-p4' }),
  historyWrite('run-p4', { facts: { run_id: 'run-p4', p4_completed: true } }));
await get(history('run-p4'), other.token, 403, 'P4 archive remains private');

await commit(owner.token, 403, 'Legacy reinstall cannot replace server identity',
  currentWrite(7, 7, 'active', { ...v7, account_evidence: p4Evidence,
    source_id: 'fresh-installation', local_owner_id: 'fresh-owner' }));
const recover = await get(current, owner.token, 200, 'Reinstalled account can read its server identity and version');
assert.equal(recover.fields.server_version.integerValue, '6');
assert.equal(recover.fields.source_id.stringValue, 'local-source');
assert.equal(recover.fields.local_owner_id.stringValue, 'local-owner');
await check(`/users/${owner.uid}/ending_history`, owner.token, 200, 'Reinstalled account can list its ending history');
await check(`/users/${owner.uid}/ending_history`, other.token, 403, 'Another account cannot list recovered history');
await commit(owner.token, 200, 'Adopted identity appends a new ending atomically',
  currentWrite(7, 7, 'completed', { ...v7, account_evidence: p4Evidence,
    current_run_id: 'run-recovered', completed_run_id: 'run-recovered' }), historyWrite('run-recovered'));
await get(history('run-p4'), owner.token, 200, 'Existing ending persists after recovery and upload');
await get(history('run-recovered'), owner.token, 200, 'New ending persists for the next reinstall');

console.log(`Game backup and aggregate security rules: ${checks} checks passed.`);
