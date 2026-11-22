import assert from 'node:assert/strict';

// Local emulators only. Never point this test at a production Firebase project.
const project = 'demo-containment-users';
const firestoreHost = process.env.FIRESTORE_EMULATOR_HOST;
const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
assert.equal(firestoreHost, '127.0.0.1:8080');
assert.equal(authHost, '127.0.0.1:9099');
const base = `http://${firestoreHost}/v1/projects/${project}/databases/(default)/documents`;
let checks = 0;

async function anonymousUser() {
  const response = await fetch(`http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=emulator-only`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ returnSecureToken: true }),
  });
  assert.equal(response.status, 200);
  const data = await response.json();
  return { uid: data.localId, token: data.idToken };
}

async function request(method, path, token, fields, mask = []) {
  const query = new URLSearchParams();
  mask.forEach(field => query.append('updateMask.fieldPaths', field));
  return fetch(`${base}/${path}?${query}`, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    ...(fields ? { body: JSON.stringify({ fields }) } : {}),
  });
}

async function check(response, status, label) {
  assert.equal(response.status, status, label);
  checks++;
  return response.json();
}

const owner = await anonymousUser();
const other = await anonymousUser();
const path = `users/${owner.uid}`;
const profile = {
  user_id: { stringValue: owner.uid },
  display_name: { stringValue: 'Test Operator' },
};

await check(await request('PATCH', path, null, profile), 403, 'Unauthenticated write denied');
await check(await request('PATCH', path, other.token, profile), 403, 'Foreign user write denied');
await check(await request('PATCH', path, owner.token, profile), 200, 'Owner creates profile');
await check(await request('GET', path, owner.token), 200, 'Owner reads profile');
await check(await request('GET', path, null), 403, 'Unauthenticated read denied');
await check(await request('GET', path, other.token), 403, 'Foreign user read denied');
await check(await request('GET', 'users', owner.token), 403, 'Collection listing denied');
await check(await request('PATCH', path, owner.token, {
  user_id: { stringValue: other.uid },
}, ['user_id']), 403, 'UID reassignment denied');
await check(await request('PATCH', path, owner.token, {
  display_name: { integerValue: '7' },
}, ['display_name']), 403, 'Invalid name type denied');
await check(await request('PATCH', path, owner.token, {
  email: { stringValue: 'not-stored@example.invalid' },
}, ['email']), 403, 'Unexpected profile field denied');
const facts = { mapValue: { fields: { weather_clue: { booleanValue: true } } } };
await check(await request('PATCH', path, owner.token, {
  permanent_facts: facts,
}, ['permanent_facts']), 403, 'Client cannot grant permanent facts');

// The emulator's special admin credential represents an existing trusted server field.
await check(await request('PATCH', path, 'owner', {
  permanent_facts: facts,
}, ['permanent_facts']), 200, 'Seed existing permanent facts locally');
const updated = await check(await request('PATCH', path, owner.token, {
  ...profile, display_name: { stringValue: 'Updated Operator' },
}, ['user_id', 'display_name']), 200, 'Owner updates profile while retaining facts');
assert.deepEqual(updated.fields.permanent_facts, facts);
checks++;
await check(await request('PATCH', path, owner.token, profile), 403, 'Cannot erase existing permanent facts');
await check(await request('DELETE', path, owner.token), 403, 'Client deletion denied');
await check(await request('PATCH', `${path}/game_saves/current`, owner.token, profile), 403, 'Game-save write denied');
await check(await request('PATCH', `${path}/ending_history/run`, owner.token, profile), 403, 'Ending-history write denied');
await check(await request('PATCH', `users/${other.uid}`, other.token, {
  user_id: { stringValue: other.uid },
}), 200, 'Optional name may be absent');

console.log(`User profile security rules: ${checks} checks passed.`);
