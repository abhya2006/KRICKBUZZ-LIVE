import assert from 'node:assert/strict';

const baseUrl = (process.env.LIVE_BASE_URL || 'https://krickbuzz-live.vercel.app').replace(/\/$/, '');
const wsUrl = new URL(process.env.LIVE_WS_URL || '/ws', baseUrl);
wsUrl.protocol = wsUrl.protocol === 'https:' || wsUrl.protocol === 'wss:' ? 'wss:' : 'ws:';
if (wsUrl.hostname === 'krickbuzz-live.vercel.app') wsUrl.hostname = 'krickbuzz-api.onrender.com';
const results = [];

async function check(name, operation) {
  try {
    const detail = await operation();
    results.push({ name, status: 'PASS', detail: detail ?? '' });
  } catch (error) {
    results.push({ name, status: 'FAIL', detail: error instanceof Error ? error.message : String(error) });
  }
}

async function getJson(path) {
  const response = await fetch(`${baseUrl}${path}`, { signal: AbortSignal.timeout(20000) });
  const body = await response.json().catch(() => null);
  assert.equal(response.status, 200, `${path} returned HTTP ${response.status}`);
  return body;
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
        const waiter = waiters[index].shift();
        if (waiter) { clearTimeout(waiter.timer); waiter.resolve(message); }
        else queue.push(message);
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
  const nextBall = (index, timeoutMs = 10000) => {
    if (queues[index].length) return Promise.resolve(queues[index].shift());
    return new Promise((resolve, reject) => {
      const waiter = { resolve, reject, timer: undefined };
      waiter.timer = setTimeout(() => {
        waiters[index] = waiters[index].filter(item => item !== waiter);
        reject(new Error('No ball received before timeout'));
      }, timeoutMs);
      waiters[index].push(waiter);
    });
  };
  return { sockets, opened, nextBall };
}

let cursor = 0;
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

await check('Ask the Match fallback contract', async () => {
  const response = await fetch(`${baseUrl}/api/matches/demo/ask`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ question: 'Who is the top scorer?' }), signal: AbortSignal.timeout(25000),
  });
  const body = await response.json().catch(() => null);
  assert.equal(response.status, 200, `Ask returned HTTP ${response.status}`);
  assert.ok(typeof body?.answer === 'string' && body.answer.trim(), 'Ask answer is empty');
  return body.answer;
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
  const rateLimited = /429|rate.limit/i.test(status.lastFailure || '') || retryUntil > Date.now();
  results.push({
    name: 'AI provider readiness',
    status: rateLimited ? 'WARN' : 'PASS',
    detail: `${status.provider}/${status.model}; configured=${status.configured}; rateLimited=${rateLimited}`,
  });
} catch (error) {
  results.push({ name: 'AI provider readiness', status: 'FAIL', detail: error instanceof Error ? error.message : String(error) });
}

await check('50-client live WebSocket fanout', async () => {
  const stream = socketStream(cursor, 50);
  try {
    await stream.opened;
    const started = performance.now();
    const messages = await Promise.all(stream.sockets.map((_, index) => stream.nextBall(index)));
    const seqs = [...new Set(messages.map(message => message.seq ?? message.sequence))];
    const latencies = messages.map(() => performance.now() - started).sort((a, b) => a - b);
    const p95 = Math.round(latencies[Math.ceil(latencies.length * 0.95) - 1]);
    assert.equal(messages.length, 50);
    assert.equal(seqs.length, 1, 'Clients received different sequence numbers');
    assert.ok(seqs[0] > cursor, 'Live sequence did not advance');
    assert.ok(p95 <= 1000, `p95 was ${p95} ms, above 1000 ms`);
    return `seq ${seqs[0]} reached all 50; p50 ${Math.round(latencies[24])} ms, p95 ${p95} ms`;
  } finally { for (const socket of stream.sockets) socket.close(1000, 'smoke check complete'); }
});

await check('WebSocket reconnect replay order', async () => {
  const disconnected = socketStream(cursor, 1);
  await disconnected.opened;
  disconnected.sockets[0].close(1000, 'simulate disconnect');
  try {
    await new Promise(resolve => setTimeout(resolve, 5600));
    const resumed = socketStream(cursor, 1);
    try {
      await resumed.opened;
      const received = [];
      received.push(resumed.nextBall(0, 8000), resumed.nextBall(0, 8000));
      const messages = await Promise.all(received);
      const sequences = messages.map(message => message.seq ?? message.sequence);
      assert.equal(sequences[0], cursor + 1, 'First missed sequence was not replayed');
      assert.equal(sequences[1], cursor + 2, 'Second missed sequence was not replayed in order');
      return `replayed ${sequences[0]}, ${sequences[1]} in order after disconnect`;
    } finally { for (const socket of resumed.sockets) socket.close(1000, 'smoke check complete'); }
  } finally { for (const socket of disconnected.sockets) if (socket.readyState < WebSocket.CLOSING) socket.close(1000, 'smoke check complete'); }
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
    const denied = await fetch(`${baseUrl}/api/admin/matches/demo/simulator`, {
      headers: { Authorization: `Bearer ${auth.token}` }, signal: AbortSignal.timeout(15000),
    });
    assert.equal(denied.status, 403, `FAN access to admin API returned HTTP ${denied.status}`);
    return 'FAN login succeeded; ADMIN API correctly returned 403';
  });
} else {
  results.push({ name: 'Fan login and role authorization', status: 'SKIP', detail: 'Set LIVE_TEST_EMAIL and LIVE_TEST_PASSWORD for a disposable FAN account.' });
}

console.table(results);
const failures = results.filter(result => result.status === 'FAIL');
if (failures.length) process.exitCode = 1;
