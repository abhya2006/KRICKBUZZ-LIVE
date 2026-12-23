const apiBase = new URL(process.env.KRICKBUZZ_API ?? 'http://127.0.0.1:8081');
const allowedHosts = new Set(['127.0.0.1', 'localhost', '[::1]']);
if (!allowedHosts.has(apiBase.hostname)) {
  throw new Error('This load check is local-only. Point KRICKBUZZ_API to 127.0.0.1; production load is intentionally blocked.');
}

const wsBase = apiBase.protocol === 'https:' ? 'wss:' : 'ws:';
const websocketOrigin = `${wsBase}//${apiBase.host}`;
const apiOrigin = apiBase.origin;
const timeoutMs = 20_000;
const clientCount = 50;

async function latestSequence() {
  const response = await fetch(`${apiOrigin}/api/matches/demo/snapshot`);
  if (!response.ok) throw new Error(`Snapshot returned HTTP ${response.status}`);
  const data = await response.json();
  return Math.max(0, ...(data.balls ?? []).map(ball => Number(ball.sequence)));
}

function connect(since) {
  const socket = new WebSocket(`${websocketOrigin}/ws?matchId=demo&since=${since}`);
  const pending = [];
  const waiting = [];
  let rejectWaiters;

  socket.addEventListener('message', event => {
    let ball;
    try { ball = JSON.parse(event.data); }
    catch { socket.close(); return; }
    const waiter = waiting.shift();
    if (waiter) waiter.resolve(ball);
    else pending.push(ball);
  });
  socket.addEventListener('close', () => {
    const error = new Error('WebSocket closed before the expected delivery arrived');
    while (waiting.length) waiting.shift().reject(error);
    rejectWaiters?.(error);
  });

  const opened = new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('WebSocket open timed out')), timeoutMs);
    socket.addEventListener('open', () => { clearTimeout(timer); resolve(); }, { once: true });
    socket.addEventListener('error', () => { clearTimeout(timer); reject(new Error('WebSocket connection failed')); }, { once: true });
  });

  function next() {
    if (pending.length) return Promise.resolve(pending.shift());
    return new Promise((resolve, reject) => {
      const waiter = { resolve, reject };
      waiting.push(waiter);
      const timer = setTimeout(() => {
        const index = waiting.indexOf(waiter);
        if (index >= 0) waiting.splice(index, 1);
        reject(new Error(`No delivery arrived within ${timeoutMs}ms`));
      }, timeoutMs);
      waiter.resolve = value => { clearTimeout(timer); resolve(value); };
      waiter.reject = error => { clearTimeout(timer); reject(error); };
    });
  }
  return { socket, opened, next };
}

function verifyBall(ball, expectedSequence) {
  if (ball.type !== 'ball') throw new Error(`Expected type=ball, got ${ball.type}`);
  if (Number(ball.seq) !== expectedSequence) {
    throw new Error(`Sequence gap or duplicate: expected ${expectedSequence}, got ${ball.seq}`);
  }
}

function percentile(values, fraction) {
  const ordered = [...values].sort((a, b) => a - b);
  return ordered[Math.max(0, Math.ceil(ordered.length * fraction) - 1)];
}

const cursor = await latestSequence();
const clients = Array.from({ length: clientCount }, () => connect(cursor));
try {
  await Promise.all(clients.map(client => client.opened));
  const firstDeliveries = await Promise.all(clients.map(client => client.next()));
  const expected = Number(firstDeliveries[0].seq);
  const latencies = firstDeliveries.map(ball => {
    verifyBall(ball, expected);
    if (!ball.createdAt) throw new Error('Ball event has no createdAt timestamp');
    return Date.now() - Date.parse(ball.createdAt);
  });
  if (expected <= cursor) throw new Error(`Live sequence did not advance past cursor ${cursor}`);
  const p95 = percentile(latencies, 0.95);
  if (p95 > 1000) throw new Error(`50-client p95 delivery lag was ${p95}ms (limit 1000ms)`);

  clients.forEach(client => client.socket.close(1000, 'replay check'));

  const replayDeadline = Date.now() + 25_000;
  let missed = [];
  while (Date.now() < replayDeadline) {
    const response = await fetch(`${apiOrigin}/api/matches/demo/balls?since=${expected}`);
    if (!response.ok) throw new Error(`Ball replay returned HTTP ${response.status}`);
    missed = (await response.json()).balls ?? [];
    if (missed.length >= 2) break;
    await new Promise(resolve => setTimeout(resolve, 500));
  }
  if (missed.length < 2) throw new Error('Two missed deliveries were not produced before the replay deadline');
  const reconnect = connect(expected);
  try {
    await reconnect.opened;
    const replayed = await Promise.all([reconnect.next(), reconnect.next()]);
    verifyBall(replayed[0], expected + 1);
    verifyBall(replayed[1], expected + 2);
    console.log(JSON.stringify({
      clients: clientCount,
      firstLiveSequence: expected,
      deliveryLagMs: { p50: percentile(latencies, 0.5), p95, max: Math.max(...latencies) },
      reconnectReplay: replayed.map(ball => ball.seq),
      result: 'PASS'
    }, null, 2));
  } finally {
    reconnect.socket.close(1000, 'test complete');
  }
} finally {
  clients.forEach(client => { if (client.socket.readyState < WebSocket.CLOSING) client.socket.close(1000, 'test complete'); });
}
