// Run against one or more instances of the same match database.
const bases = (process.env.STREAM_BASES || 'http://localhost:8080').split(',').map(s => s.trim().replace(/\/$/, ''));
const count = Number(process.env.CLIENTS || 50);
const match = process.env.MATCH_ID || 'demo';
const samples = [];
const sockets = [];
const latencyByInstance = new Map();
let measurementStart = Number.POSITIVE_INFINITY;
const snapshot = await fetch(bases[0] + '/api/matches/' + encodeURIComponent(match) + '/snapshot').then(r => {
  if (!r.ok) throw new Error('Snapshot HTTP ' + r.status);
  return r.json();
});
const head = snapshot.balls[0]?.sequence || 0;
function websocket(base, since, needed, measure) {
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
          const age = Date.now() - Date.parse(ball.createdAt);
          samples.push(age);
          latencyByInstance.set(base, [...(latencyByInstance.get(base) || []), age]);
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
  // Establish every socket first. Count only balls created after all clients are connected.
  const waiting = Array.from({ length: count }, (_, i) => websocket(bases[i % bases.length], head, 2, true));
  await Promise.all(sockets.map(socket => socket.readyPromise));
  measurementStart = Date.now();
  await Promise.all(waiting);
  const replay = await websocket(bases.at(-1), Math.max(0, head - 5), 5, false);
  await replay;
  samples.sort((a, b) => a - b);
  const percentile = p => samples[Math.min(samples.length - 1, Math.ceil(samples.length * p) - 1)];
  const byInstance = Object.fromEntries([...latencyByInstance].map(([base, values]) => {
    values.sort((a, b) => a - b);
    return [base, { events: values.length, p50ms: values[Math.floor(values.length * .5)],
      p95ms: values[Math.min(values.length - 1, Math.ceil(values.length * .95) - 1)] }];
  }));
  console.log(JSON.stringify({ clients: count, instances: bases.length, events: samples.length,
    p50ms: percentile(.5), p95ms: percentile(.95), maxMs: samples.at(-1),
    latencyTargetMet: percentile(.95) <= 1000,
    byInstance, reconnectReplay: 'passed' }, null, 2));
  if (percentile(.95) > 1000) process.exitCode = 1;
} finally {
  sockets.forEach(socket => socket.close());
}
