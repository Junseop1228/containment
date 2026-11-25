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

export async function readPlayStats(get) {
  const users = [];
  const endings = new Map();
  for (const profile of (await list(get, 'users', true)).sort((a, b) => idOf(a).localeCompare(idOf(b)))) {
    const accountId = idOf(profile);
    const parent = `users/${encodeURIComponent(accountId)}`;
    const [current, history] = await Promise.all([
      get(`${parent}/game_saves/current`, '', true),
      list(get, `${parent}/ending_history`),
    ]);
    const runs = historyByRun(history, accountId);
    const discovered = new Set();
    for (const { ending } of runs.values()) {
      discovered.add(ending);
      endings.set(ending, (endings.get(ending) ?? 0) + 1);
    }
    users.push({
      user_id: accountId,
      display_name: string(profile, 'display_name') ?? null,
      current: currentProgress(current, runs, accountId),
      completed_runs: runs.size,
      discovered_endings: [...discovered].sort(),
    });
  }

  return {
    users,
    totals: {
      users_with_clear: users.filter(user => user.completed_runs > 0).length,
      completed_runs_by_ending: Object.fromEntries([...endings.entries()].sort()),
    },
  };
}
