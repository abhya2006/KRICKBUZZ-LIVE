// Run against one or more instances of the same match database.
const bases = (process.env.STREAM_BASES || 'http://localhost:8080').split(',').map(s => s.trim().replace(/\/$/, ''));
const count = Number(process.env.CLIENTS || 50);
if (!Number.isInteger(count) || count < 1 || count > 500) throw new Error('CLIENTS must be an integer between 1 and 500');
const match = process.env.MATCH_ID || 'demo';
const samples = [];
const sockets = [];
const latencyByInstance = new Map();
const latencyBySequence = new Map();
let measurementStart = Number.POSITIVE_INFINITY;
const snapshot = await fetch(bases[0] + '/api/matches/' + encodeURIComponent(match) + '/snapshot').then(r => {
  if (!r.ok) throw new Error('Snapshot HTTP ' + r.status);
  return r.json();
});
const head = snapshot.balls[0]?.sequence || 0;

async function serverClockOffset(base) {
  let best = null;
  for (let attempt = 0; attempt < 3; attempt++) {
    const started = Date.now();
    const response = await fetch(base + '/api/health');
    const finished = Date.now();
    if (!response.ok) throw new Error('Health HTTP ' + response.status);
    const rawServerTime = response.headers.get('x-server-time-millis');
    const serverTime = Number(rawServerTime);
    if (rawServerTime === null || !Number.isFinite(serverTime) || serverTime <= 0)
      throw new Error('Health response has no X-Server-Time-Millis header; deploy the current backend first');
    const candidate = { offset: serverTime - (started + finished) / 2, roundTrip: finished - started };
    if (!best || candidate.roundTrip < best.roundTrip) best = candidate;
  }
  return best.offset;
}

function websocket(base, since, needed, measure, offset) {
  return new Promise((resolve, reject) => {
    const socket = new WebSocket(base.replace(/^http/, 'ws') + '/ws?matchId=' + encodeURIComponent(match) + '&since=' + since);
    sockets.push(socket);
    let cursor = since;
    let observed = 0;
    let ready;
    const opened = new Promise((ok, fail) => { ready = ok; socket.onerror = () => fail(new Error('WebSocket error')); });
    const timer = setTimeout(() => reject(new Error('Timed out at sequence ' + cursor)), 30000);
    socket.onopen = () => ready();
    socket.onclose = () => { if (cursor < since + needed) { clearTimeout(timer); reject(new Error('Early close')); } };
    socket.onmessage = event => {
      try {
        const ball = JSON.parse(event.data);
        if (ball.sequence <= cursor) return;
        if (ball.sequence !== cursor + 1) throw new Error('Sequence gap');
        cursor = ball.sequence;
        if (measure && Date.parse(ball.createdAt) >= measurementStart) {
          const rawAge = Date.now() + offset - Date.parse(ball.createdAt);
          if (rawAge < -1000) throw new Error('Clock calibration disagrees with delivery timestamp by more than 1s');
          const age = Math.max(0, rawAge);
          samples.push(age);
          latencyByInstance.set(base, [...(latencyByInstance.get(base) || []), age]);
          latencyBySequence.set(ball.sequence, [...(latencyBySequence.get(ball.sequence) || []), age]);
          observed++;
        }
        if (measure ? observed >= needed : cursor >= since + needed) {
          clearTimeout(timer); socket.close(); resolve(cursor);
        }
      } catch (error) { clearTimeout(timer); socket.close(); reject(error); }
    };
    socket.readyPromise = opened;
  });
}

try {
  const offset = await serverClockOffset(bases[0]);
  // Establish every socket first. Count only balls created after all clients are connected.
  const waiting = Array.from({ length: count }, (_, i) => websocket(bases[i % bases.length], head, 2, true, offset));
  await Promise.all(sockets.map(socket => socket.readyPromise));
  measurementStart = Date.now() + offset;
  await Promise.all(waiting);
  const replay = await websocket(bases.at(-1), Math.max(0, head - 5), 5, false, offset);
  await replay;
  samples.sort((a, b) => a - b);
  const percentile = p => samples[Math.min(samples.length - 1, Math.ceil(samples.length * p) - 1)];
  const byInstance = Object.fromEntries([...latencyByInstance].map(([base, values]) => {
    values.sort((a, b) => a - b);
    return [base, { events: values.length, p50ms: values[Math.floor(values.length * .5)],
      p95ms: values[Math.min(values.length - 1, Math.ceil(values.length * .95) - 1)],
      p99ms: values[Math.min(values.length - 1, Math.ceil(values.length * .99) - 1)] }];
  }));
  const byDelivery = Object.fromEntries([...latencyBySequence].map(([sequence, values]) => {
    values.sort((a, b) => a - b);
    return [sequence, { clients: values.length, firstArrivalLagMs: values[0], lastArrivalLagMs: values.at(-1),
      fanoutSpreadMs: values.at(-1) - values[0] }];
  }));
  console.log(JSON.stringify({ clients: count, instances: bases.length, events: samples.length,
    p50ms: percentile(.5), p95ms: percentile(.95), p99ms: percentile(.99), maxMs: samples.at(-1),
    latencyTargetMet: samples.at(-1) <= 1000,
    byInstance, byDelivery, reconnectReplay: 'passed' }, null, 2));
  if (samples.at(-1) > 1000) process.exitCode = 1;
} finally {
  sockets.forEach(socket => socket.close());
}
