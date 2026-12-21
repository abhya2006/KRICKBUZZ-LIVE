const element = (id) => document.getElementById(id);
let cursor = 0;
let feed = [];
let delay = 1000;

function connection(label, live = false) {
  element('connection').textContent = label;
  element('connection').dataset.live = String(live);
}

function outcome(ball) {
  if (ball.wicket) return 'W';
  if (ball.extraType === 'WIDE') return 'Wd';
  if (ball.extraType === 'NO_BALL') return 'Nb';
  return String(ball.runs + ball.extras);
}

function pill(ball) {
  const badge = document.createElement('span');
  badge.className = 'ball' + (ball.wicket ? ' wicket' : '');
  badge.textContent = outcome(ball);
  badge.setAttribute('aria-label', `Delivery ${ball.sequence}: ${outcome(ball)}`);
  return badge;
}

function render() {
  const latest = feed[0];
  if (!latest) return;
  element('innings').textContent = `Cycle ${latest.cycle} · Innings ${latest.innings}`;
  element('score').textContent = `${latest.inningsRuns}/${latest.inningsWickets}`;
  element('overs').textContent = latest.overs;
  element('rate').textContent = latest.legalBalls ? Number(latest.runRate).toFixed(2) : '—';
  element('target').hidden = latest.target == null;
  element('target').textContent = latest.target == null ? '' : `Target: ${latest.target}`;
  element('balls').replaceChildren(...feed.slice(0, 6).reverse().map(pill));
  element('notice').hidden = true;
  const rows = feed.map((ball) => {
    const row = document.createElement('li');
    const detail = document.createElement('div');
    const title = document.createElement('strong');
    const meta = document.createElement('p');
    title.textContent = ball.commentary;
    meta.textContent = `#${ball.sequence} · Innings ${ball.innings} · ${ball.bowlerName} to ${ball.batsmanName}`;
    detail.append(title, meta);
    row.append(pill(ball), detail);
    return row;
  });
  element('feed').replaceChildren(...rows);
}

function retry(action) {
  window.setTimeout(action, delay);
  delay = Math.min(delay * 2, 15000);
}

function connect() {
  connection('Connecting');
  const url = new URL('/ws', location.href);
  url.protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
  url.searchParams.set('matchId', 'demo');
  url.searchParams.set('since', String(cursor));
  const socket = new WebSocket(url);
  socket.onopen = () => { connection('Live connection', true); delay = 1000; };
  socket.onmessage = (event) => {
    try {
      const ball = JSON.parse(event.data);
      if (ball.type !== 'ball' || !Number.isSafeInteger(ball.seq)) return;
      if (ball.seq <= cursor) return;
      if (ball.seq !== cursor + 1) { socket.close(); return; }
      cursor = ball.seq;
      feed = [ball, ...feed].slice(0, 40);
      render();
    } catch { socket.close(); }
  };
  socket.onerror = () => socket.close();
  socket.onclose = () => { connection('Reconnecting'); retry(connect); };
}

async function start() {
  try {
    const [matchResponse, snapshotResponse] = await Promise.all([
      fetch('/api/matches/demo'), fetch('/api/matches/demo/snapshot')
    ]);
    if (!matchResponse.ok || !snapshotResponse.ok) throw new Error('Match unavailable');
    const match = await matchResponse.json();
    const snapshot = await snapshotResponse.json();
    element('title').textContent = match.title;
    element('venue').textContent = [match.format, match.venue].filter(Boolean).join(' · ');
    feed = snapshot.balls.slice(0, 40);
    cursor = feed[0]?.sequence ?? 0;
    render();
    delay = 1000;
    connect();
  } catch {
    connection('Retrying');
    element('notice').textContent = 'Match data is temporarily unavailable. Retrying…';
    retry(start);
  }
}

void start();
