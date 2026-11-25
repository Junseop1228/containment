import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { fileURLToPath } from 'node:url';

// Run against a fresh demo-containment-backup and an isolated Android emulator
// with the debug and test APKs installed. This runner neither installs nor clears apps.
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080');
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
const serial = process.env.ANDROID_SERIAL;
assert.match(serial ?? '', /^emulator-\d+$/);
const scenario = randomUUID();
const cli = fileURLToPath(new URL('./play-stats.mjs', import.meta.url));

function reportAfter(phase, expectedCurrent) {
  const output = execFileSync('adb', [
    '-s', serial, 'shell', 'am', 'instrument', '-w',
    '-e', 'class', 'com.example.containment.save.FirestoreGameBackupEmulatorTest#playStatsBackupPhase',
    '-e', 'backupEmulator', 'true', '-e', 'backupEmulatorAdbReverse', 'true',
    '-e', 'playStatsPhase', phase, '-e', 'playStatsScenario', scenario,
    'com.example.containment.test/androidx.test.runner.AndroidJUnitRunner',
  ], { encoding: 'utf8', timeout: 125_000 });
  assert.match(output, /OK \(1 test\)/, 'Android backup phase failed');
  const report = JSON.parse(execFileSync(process.execPath, [cli], { encoding: 'utf8', timeout: 30_000 }));
  assert.equal(report.users.length, 1);
  const [account] = report.users;
  assert.equal(account.display_name, 'Test Player A');
  assert.deepEqual(account.current, expectedCurrent);
  assert.equal(account.completed_runs, 1);
  assert.deepEqual(account.discovered_endings, ['LAST_WORDS']);
  assert.deepEqual(report.totals, { users_with_clear: 1, completed_runs_by_ending: { LAST_WORDS: 1 } });
  return account;
}

const completed = reportAfter('complete', {
  state: 'completed', run_id: 'stats-completed', p1: true, p2: true, p3: true,
});
const restarted = reportAfter('restart', {
  state: 'active', run_id: 'stats-new', p1: false, p2: false, p3: false,
});
assert.ok(completed.user_id === restarted.user_id, 'Expected the same account after restart');

for (const [label, account] of [['Completed', completed], ['New game', restarted]]) {
  console.log(`${label} ${JSON.stringify({
    current: account.current, completed_runs: account.completed_runs,
    discovered_endings: account.discovered_endings, users_with_clear: 1, LAST_WORDS: 1,
  })}`);
}
