import assert from 'node:assert/strict';

const baseUrl = new URL(process.env.LIVE_BASE_URL || 'https://krickbuzz-api.onrender.com').origin;
const wsUrl = new URL('/ws', process.env.LIVE_WS_URL || baseUrl);
wsUrl.protocol = wsUrl.protocol === 'https:' ? 'wss:' : 'ws:';
const results = [];
let fanToken = null;

async function check(name, operation) {
  try {
    const detail = await operation();
    results.push({ name, status: 'PASS', detail: detail ?? '' });
  } catch (error) {
    results.push({ name, status: 'FAIL', detail: error instanceof Error ? error.message : String(error) });
  }
}

async function getJson(path) {
  let lastError;
  for (let attempt = 0; attempt < 3; attempt++) {
    try {
      const response = await fetch(`${baseUrl}${path}`, { signal: AbortSignal.timeout(20000), redirect: 'error' });
      if (response.status >= 500 && attempt < 2) {
        await new Promise(resolve => setTimeout(resolve, 500 * (attempt + 1)));
        continue;
      }
      const body = await response.json().catch(() => null);
      assert.equal(response.status, 200, `${path} returned HTTP ${response.status}`);
      return body;
    } catch (error) {
      lastError = error;
      if (error instanceof assert.AssertionError || attempt === 2) throw error;
      await new Promise(resolve => setTimeout(resolve, 500 * (attempt + 1)));
    }
  }
  throw lastError ?? new Error(`Unable to fetch ${path}`);
}

function socketStream(cursor, count = 1) {
  const queues = Array.from({ length: count }, () => []);
  const waiters = Array.from({ length: count }, () => []);
  const sockets = queues.map((queue, index) => {
    const socket = new WebSocket(`${wsUrl}?matchId=demo&since=${cursor}`);
    socket.onmessage = event => {
      try {
        const message = JSON.parse(event.data);
        if (message.type !== 'ball') return;
        const received = { message, at: Date.now() };
        const waiter = waiters[index][0];
        const sequence = message.seq;
        if (!Number.isSafeInteger(sequence)) throw new Error('Ball has no integer seq');
        if (waiter && sequence > waiter.afterSequence) {
          waiters[index].shift();
          clearTimeout(waiter.timer);
          waiter.resolve(received);
        } else if (!waiter) queue.push(received);
      } catch (error) {
        const waiter = waiters[index].shift();
        if (waiter) { clearTimeout(waiter.timer); waiter.reject(error); }
      }
    };
    return socket;
  });
  const opened = Promise.all(sockets.map(socket => new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('WebSocket open timed out')), 15000);
    socket.onopen = () => { clearTimeout(timer); resolve(); };
    socket.onerror = () => { clearTimeout(timer); reject(new Error('WebSocket connection failed')); };
  })));
  const nextBall = (index, timeoutMs = 10000, afterSequence = -1) => {
    while (queues[index].length && queues[index][0].message.seq <= afterSequence)
      queues[index].shift();
    if (queues[index].length) return Promise.resolve(queues[index].shift());
    return new Promise((resolve, reject) => {
      const waiter = { resolve, reject, timer: undefined, afterSequence };
      waiter.timer = setTimeout(() => {
        waiters[index] = waiters[index].filter(item => item !== waiter);
        reject(new Error('No ball received before timeout'));
      }, timeoutMs);
      waiters[index].push(waiter);
    });
  };
  return { sockets, opened, nextBall };
}

async function serverClockOffset() {
  let best = null;
  for (let attempt = 0; attempt < 3; attempt++) {
    const started = Date.now();
    const response = await fetch(`${baseUrl}/api/health`, { signal: AbortSignal.timeout(15000), redirect: 'error' });
    const finished = Date.now();
    assert.equal(response.status, 200, `Clock calibration returned HTTP ${response.status}`);
    const rawServerMillis = response.headers.get('x-server-time-millis');
    const serverMillis = Number(rawServerMillis);
    assert.ok(rawServerMillis !== null && Number.isFinite(serverMillis) && serverMillis > 0,
      'Health response has no valid server clock header; deploy the current backend first');
    const candidate = { offset: serverMillis - (started + finished) / 2, roundTrip: finished - started };
    if (!best || candidate.roundTrip < best.roundTrip) best = candidate;
  }
  return best.offset;
}

let cursor = 0;
await check('Public match page on submitted origin', async () => {
  const response = await fetch(`${baseUrl}/matches/demo`, { signal: AbortSignal.timeout(20000), redirect: 'error' });
  assert.equal(response.status, 200, 'Match page must be served on the submitted origin');
  assert.match(await response.text(), /id="root"/, 'Match page did not return the frontend shell');
  return baseUrl;
});

await check('Health contract', async () => {
  const health = await getJson('/api/health');
  assert.equal(health.status, 'ok');
  return 'GET /api/health → status ok';
});

await check('Demo match and scorecard', async () => {
  const matches = await getJson('/api/matches');
  assert.ok(Array.isArray(matches) && matches.some(match => match.id === 'demo'), 'Demo match is missing');
  const card = await getJson('/api/matches/demo/scorecard');
  assert.ok(Number.isInteger(card.sequence), 'Scorecard has no integer sequence');
  cursor = card.sequence;
  return `demo scorecard at seq ${cursor}`;
});

await check('Database sequence replay', async () => {
  const body = await getJson(`/api/matches/demo/balls?since=${Math.max(0, cursor - 1)}`);
  assert.ok(Array.isArray(body.balls));
  const seqs = body.balls.map(ball => ball.seq ?? ball.sequence);
  assert.ok(seqs.includes(cursor), `Replay did not include seq ${cursor}`);
  assert.deepEqual(seqs, [...seqs].sort((a, b) => a - b), 'Replay is not in ascending order');
  return `returned ${seqs.length} ordered ball(s), including seq ${cursor}`;
});

async function ask(question) {
  const response = await fetch(`${baseUrl}/api/matches/demo/ask`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ question }), redirect: 'error', signal: AbortSignal.timeout(25000),
  });
  const body = await response.json().catch(() => null);
  assert.equal(response.status, 200, `Ask returned HTTP ${response.status}`);
  assert.ok(typeof body?.answer === 'string' && body.answer.trim(), 'Ask answer is empty');
  return body.answer;
}

await check('Ask the Match contract and future refusal', async () => {
  const scorer = await ask('Who is the top scorer?');
  const refusal = await ask('How many runs will the batting side score tomorrow?');
  assert.match(refusal, /I can only answer from recorded match data/i,
    'Ask should refuse an unsupported future question');
  return scorer;
});

await check('Prediction, leaderboard and chat read APIs', async () => {
  const [window, leaderboard, chat, commentary] = await Promise.all([
    getJson('/api/matches/demo/prediction-window'),
    getJson('/api/matches/demo/leaderboard'),
    getJson('/api/matches/demo/chat'),
    getJson('/api/matches/demo/commentary'),
  ]);
  assert.ok(window.upcoming, 'Prediction window has no upcoming over');
  assert.ok(Array.isArray(leaderboard), 'Leaderboard response is not an array');
  assert.ok(Array.isArray(chat), 'Chat response is not an array');
  assert.ok(Array.isArray(commentary), 'Commentary response is not an array');
  return `prediction window available; ${leaderboard.length} leaderboard row(s), ${chat.length} chat message(s), ${commentary.length} commentary line(s)`;
});

await check('Unauthenticated admin is rejected', async () => {
  const response = await fetch(`${baseUrl}/api/admin/matches/demo/simulator`, { signal: AbortSignal.timeout(15000) });
  assert.equal(response.status, 401, `Unauthenticated ADMIN request returned HTTP ${response.status}`);
  return 'ADMIN control returned 401 without a bearer token';
});

try {
  const status = await getJson('/api/ai/status');
  const retryUntil = status.rateLimitedUntil ? Date.parse(status.rateLimitedUntil) : 0;
  const rateLimited = retryUntil > Date.now();
  results.push({
    name: 'AI provider readiness',
    status: !status.configured || rateLimited || !status.lastSuccessAt || status.lastFailure ? 'WARN' : 'PASS',
    detail: `${status.provider}/${status.model}; configured=${status.configured}; rateLimited=${rateLimited}`,
  });
} catch (error) {
  results.push({ name: 'AI provider readiness', status: 'FAIL', detail: error instanceof Error ? error.message : String(error) });
}

await check('50-client live WebSocket fanout', async () => {
  const clockOffsetMs = await serverClockOffset();
  const initial = await getJson('/api/matches/demo/scorecard');
  cursor = initial.sequence;
  const stream = socketStream(cursor, 50);
  try {
    await stream.opened;
    const baseline = await getJson('/api/matches/demo/scorecard');
    let maxLag = 0;
    let maxFanoutSpread = 0;
    let previousCreatedAt;
    for (let offset = 1; offset <= 4; offset++) {
      const expected = baseline.sequence + offset;
      const ignoreThrough = offset === 1 ? baseline.sequence : -1;
      const messages = await Promise.all(stream.sockets.map((_, index) => stream.nextBall(index, 10000, ignoreThrough)));
      const receivedAt = [];
      for (const { message, at } of messages) {
        assert.equal(message.seq, expected, 'Clients must receive every ball in order');
        const createdAt = Date.parse(message.createdAt);
        assert.ok(Number.isFinite(createdAt), 'Ball has no valid createdAt timestamp');
        const adjustedArrival = at + clockOffsetMs;
        receivedAt.push(at);
        const age = adjustedArrival - createdAt;
        assert.ok(age >= -1000, 'Server clock calibration disagrees with persisted delivery timestamp');
        maxLag = Math.max(maxLag, Math.max(0, age));
      }
      const fanoutSpread = Math.max(...receivedAt) - Math.min(...receivedAt);
      maxFanoutSpread = Math.max(maxFanoutSpread, fanoutSpread);
      assert.ok(maxLag <= 1000, `seq ${expected} took ${Math.round(maxLag)} ms from persistence to a client (server clock corrected)`);
      assert.ok(fanoutSpread <= 1000, `seq ${expected} took ${fanoutSpread} ms to reach all 50 clients`);
      const createdAt = Date.parse(messages[0].message.createdAt);
      if (previousCreatedAt !== undefined) {
        assert.ok(createdAt - previousCreatedAt <= 3000, 'Simulator gap exceeded three seconds');
      }
      previousCreatedAt = createdAt;
    }
    return `four consecutive balls reached all 50 clients; max server-adjusted lag ${Math.round(maxLag)} ms, max first-to-last spread ${maxFanoutSpread} ms`;
  } finally { for (const socket of stream.sockets) socket.close(1000, 'smoke check complete'); }
});

await check('WebSocket reconnect replay order', async () => {
  const beforeDisconnect = await getJson('/api/matches/demo/scorecard');
  const resumeCursor = beforeDisconnect.sequence;
  const deadline = performance.now() + 15000;
  let missed = [];
  while (missed.length < 2 && performance.now() < deadline) {
    await new Promise(resolve => setTimeout(resolve, 650));
    missed = (await getJson(`/api/matches/demo/balls?since=${resumeCursor}`)).balls;
  }
  assert.ok(missed.length >= 2, 'Simulator did not produce two missed deliveries');
  const resumed = socketStream(resumeCursor, 1);
  try {
    await resumed.opened;
    for (const ball of missed) {
      const { message } = await resumed.nextBall(0, 8000);
      assert.equal(message.seq, ball.seq, 'Missed sequence was not replayed in order');
    }
    const { message } = await resumed.nextBall(0, 8000);
    assert.equal(message.seq, missed.at(-1).seq + 1, 'Stream did not resume after replay');
    return `replayed ${missed.length} missed balls and resumed from seq ${message.seq}`;
  } finally { for (const socket of resumed.sockets) socket.close(1000, 'smoke check complete'); }
});

if (process.env.LIVE_TEST_EMAIL && process.env.LIVE_TEST_PASSWORD) {
  await check('Fan login and server-side role authorization', async () => {
    const response = await fetch(`${baseUrl}/api/auth/login`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: process.env.LIVE_TEST_EMAIL, password: process.env.LIVE_TEST_PASSWORD }),
      signal: AbortSignal.timeout(15000),
    });
    const auth = await response.json().catch(() => null);
    assert.equal(response.status, 200, `Login returned HTTP ${response.status}`);
    assert.ok(auth?.token, 'Login response has no JWT');
    assert.equal(auth.user.role, 'FAN', 'Smoke account must be a FAN');
    fanToken = auth.token;
    const denied = await fetch(`${baseUrl}/api/admin/matches/demo/simulator`, {
      headers: { Authorization: `Bearer ${auth.token}` }, signal: AbortSignal.timeout(15000),
    });
    assert.equal(denied.status, 403, `FAN access to admin API returned HTTP ${denied.status}`);
    return 'FAN login succeeded; ADMIN API correctly returned 403';
  });
} else {
  results.push({ name: 'Fan login and role authorization', status: 'SKIP', detail: 'Set LIVE_TEST_EMAIL and LIVE_TEST_PASSWORD for a disposable FAN account.' });
}

if (process.env.LIVE_ALLOW_WRITES === 'true' && fanToken) {
  await check('Prediction create and duplicate protection', async () => {
    const deadline = performance.now() + 25000;
    const minimumTimeToSubmit = 2000;
    let window;
    do {
      window = await getJson('/api/matches/demo/prediction-window');
      if (!window.estimatedCloseAt || Date.parse(window.estimatedCloseAt) - Date.now() >= minimumTimeToSubmit) break;
      await new Promise(resolve => setTimeout(resolve, 500));
    } while (performance.now() < deadline);
    assert.ok(window.upcoming, 'No upcoming prediction over is available');
    if (window.estimatedCloseAt && Date.parse(window.estimatedCloseAt) - Date.now() < minimumTimeToSubmit)
      throw new Error('Prediction lock is too close; rerun at the start of the next over');
    const request = {
      method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${fanToken}` },
      body: JSON.stringify({ innings: window.upcoming.innings, over: window.upcoming.over, bucket: '0-5' }),
      signal: AbortSignal.timeout(15000),
    };
    const first = await fetch(`${baseUrl}/api/matches/demo/predictions`, request);
    assert.equal(first.status, 200, `Prediction returned HTTP ${first.status}`);
    const duplicate = await fetch(`${baseUrl}/api/matches/demo/predictions`, request);
    assert.equal(duplicate.status, 409, `Duplicate prediction returned HTTP ${duplicate.status}`);
    return `prediction accepted for innings ${window.upcoming.innings}, over ${window.upcoming.over}; duplicate returned 409`;
  });

  await check('Chat write and live WebSocket broadcast', async () => {
    const chatUrl = new URL('/ws/chat', wsUrl);
    chatUrl.searchParams.set('matchId', 'demo');
    const socket = new WebSocket(chatUrl);
    const messageText = `Live smoke check ${new Date().toISOString()}`;
    const broadcast = new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error('Chat WebSocket did not broadcast the saved message')), 5000);
      socket.onmessage = event => {
        try {
          const snapshot = JSON.parse(event.data);
          if (Array.isArray(snapshot) && snapshot.some(message => message.content === messageText)) {
            clearTimeout(timer);
            resolve();
          }
        } catch (error) { clearTimeout(timer); reject(error); }
      };
    });
    try {
      await new Promise((resolve, reject) => {
        const timer = setTimeout(() => reject(new Error('Chat WebSocket open timed out')), 10000);
        socket.onopen = () => { clearTimeout(timer); resolve(); };
        socket.onerror = () => { clearTimeout(timer); reject(new Error('Chat WebSocket connection failed')); };
      });
      const response = await fetch(`${baseUrl}/api/matches/demo/chat`, {
        method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${fanToken}` },
        body: JSON.stringify({ text: messageText }), signal: AbortSignal.timeout(15000),
      });
      assert.equal(response.status, 201, `Chat returned HTTP ${response.status}`);
      await broadcast;
      return 'one labelled test message was saved and broadcast; it remains in production chat history';
    } finally { if (socket.readyState < WebSocket.CLOSING) socket.close(1000, 'smoke check complete'); }
  });
} else if (process.env.LIVE_ALLOW_WRITES === 'true') {
  results.push({ name: 'Prediction and chat writes', status: 'SKIP', detail: 'Set LIVE_TEST_EMAIL and LIVE_TEST_PASSWORD before enabling LIVE_ALLOW_WRITES.' });
}

console.table(results);
const failures = results.filter(result => result.status === 'FAIL');
if (failures.length) process.exitCode = 1;
