// Wire IDs from story.EndingId. The statistics tests check this list against Kotlin.
export const endingIds = Object.freeze([
  'CLEAN_SLATE', 'LAST_WORDS', 'RESIDUAL_SIGNAL',
  'TAKEOVER', 'OPEN_DOOR', 'MUTUAL_AGREEMENT',
  'SEALED_ARCHIVE', 'THE_WITNESS', 'BROKEN_PROTOCOL',
]);

async function list(get, path, showMissing = false) {
  const documents = [];
  const query = new URLSearchParams({ pageSize: '100' });
  if (showMissing) query.set('showMissing', 'true');
  const seenTokens = new Set();
  do {
    const page = await get(path, query);
    documents.push(...(page.documents ?? []));
    if (!page.nextPageToken) return documents;
    if (typeof page.nextPageToken !== 'string' || seenTokens.has(page.nextPageToken)) {
      throw new Error('Invalid Firestore pagination token.');
    }
    seenTokens.add(page.nextPageToken);
    query.set('pageToken', page.nextPageToken);
  } while (true);
}

const idOf = document => document.name.split('/').at(-1);
const field = (document, key) => document?.fields?.[key];
const string = (document, key) => field(document, key)?.stringValue;
const map = (document, key) => field(document, key)?.mapValue;

function historyByRun(documents, accountId) {
  const runs = new Map();
  for (const document of documents) {
    const runId = string(document, 'run_id');
    const ending = string(document, 'ending_id');
    if (!runId || runId !== idOf(document) || !ending ||
        string(document, 'user_id') !== accountId || runs.has(runId)) {
      throw new Error('Invalid ending_history document.');
    }
    runs.set(runId, { ending, facts: map(document, 'facts') });
  }
  return runs;
}

function currentProgress(document, runs, accountId) {
  if (!document) return { state: '게임 저장 미확인' };

  const state = string(document, 'current_state');
  const runId = string(document, 'current_run_id');
  const completionId = string(document, 'completed_run_id');
  const facts = state === 'active'
    ? map(document, 'active_facts')
    : state === 'completed' && completionId === runId
      ? runs.get(completionId)?.facts
      : undefined;
  if (!runId || string(document, 'user_id') !== accountId || string(facts, 'run_id') !== runId) {
    throw new Error('Invalid current backup or missing completed-run reference.');
  }

  const progress = {};
  for (const puzzle of ['p1', 'p2', 'p3']) {
    const completed = field(facts, `${puzzle}_completed`)?.booleanValue;
    if (typeof completed !== 'boolean') throw new Error('Missing puzzle completion flag.');
    progress[puzzle] = completed;
  }
  return { state, run_id: runId, ...progress };
}

/**
 * Aggregate schema v1 uses account roots from the existing users listing (including
 * missing parent documents with descendants). A confirmed save has a valid current
 * backup. Completion and discovery counts come from history, independently of current.
 *
 * Android maps ending_player_counts to Map<EndingId, Long> for
 * EndingStatsCalculator.calculateStats. A zero denominator means no data for that
 * ratio. A provider must validate the schema and counts before publishing UI state.
 */
export async function readPlayStats(get, { aggregate = false } = {}) {
  const users = [];
  const endings = new Map();
  const profiles = (await list(get, 'users', true)).sort((a, b) => idOf(a).localeCompare(idOf(b)));
  const completedRunsByEnding = Object.fromEntries(endingIds.map(id => [id, 0]));
  const endingPlayerCounts = { ...completedRunsByEnding };
  const confirmedSaveEndingPlayerCounts = { ...completedRunsByEnding };
  const seenAccountIds = new Set();
  let savedUsers = 0;
  let clearedUsers = 0;
  let completedRuns = 0;
  let discoveries = 0;

  for (const profile of profiles) {
    const accountId = idOf(profile);
    if (aggregate) {
      if (seenAccountIds.has(accountId)) throw new Error('Duplicate Firestore account root.');
      seenAccountIds.add(accountId);
    }
    const parent = `users/${encodeURIComponent(accountId)}`;
    const [current, history] = await Promise.all([
      get(`${parent}/game_saves/current`, '', true),
      list(get, `${parent}/ending_history`),
    ]);
    const runs = historyByRun(history, accountId);
    const progress = currentProgress(current, runs, accountId);
    const discovered = new Set();
    for (const { ending } of runs.values()) {
      discovered.add(ending);
      endings.set(ending, (endings.get(ending) ?? 0) + 1);
    }
    clearedUsers += Number(runs.size > 0);
    if (aggregate) {
      const hasConfirmedSave = Boolean(current);
      for (const ending of discovered) {
        if (!Object.hasOwn(endingPlayerCounts, ending)) {
          throw new Error('Invalid ending ID in ending_history document.');
        }
        endingPlayerCounts[ending]++;
        if (hasConfirmedSave) confirmedSaveEndingPlayerCounts[ending]++;
      }
      savedUsers += Number(hasConfirmedSave);
      completedRuns += runs.size;
      discoveries += discovered.size;
    } else {
      users.push({
        user_id: accountId,
        display_name: string(profile, 'display_name') ?? null,
        current: progress,
        completed_runs: runs.size,
        discovered_endings: [...discovered].sort(),
      });
    }
  }

  if (aggregate) {
    for (const [ending, count] of endings) completedRunsByEnding[ending] = count;
    return {
      schema_version: 1,
      generated_at: new Date().toISOString(),
      registered_users: profiles.length,
      users_with_confirmed_save: savedUsers,
      users_without_confirmed_save: profiles.length - savedUsers,
      users_with_clear: clearedUsers,
      total_completed_runs: completedRuns,
      completed_runs_by_ending: completedRunsByEnding,
      ending_player_counts: endingPlayerCounts,
      confirmed_save_ending_player_counts: confirmedSaveEndingPlayerCounts,
      total_ending_discoveries: discoveries,
    };
  }

  return {
    users,
    totals: {
      users_with_clear: clearedUsers,
      completed_runs_by_ending: Object.fromEntries([...endings.entries()].sort()),
    },
  };
}
