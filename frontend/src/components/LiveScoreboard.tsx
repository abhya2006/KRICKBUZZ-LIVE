import { Activity, Wifi, WifiOff, Gauge, CircleDot } from 'lucide-react';
import type { CricketMatch } from '../api/matches';
import { useDeliveryStream } from '../hooks/useDeliveryStream';
import { PredictionPanel } from './PredictionPanel';
import { ChatPanel } from './ChatPanel';
import { Link } from 'react-router-dom';
import { MatchScorecard } from './MatchScorecard';
import { InningsSummaryPanel } from './InningsSummaryPanel';
import { WinProbability } from './WinProbability';
import { StadiumIllustration } from './StadiumIllustration';
import { getCommentary, type CommentaryLine } from '../api/ai';
import { useEffect, useState } from 'react';

function initials(name: string) {
  return name.split(/\s+/).filter(Boolean).map(part => part[0]).join('').slice(0, 3).toUpperCase();
}

export function LiveScoreboard({ match }: { match: CricketMatch }) {
  const { status, feed, latest } = useDeliveryStream(match.id);
  const [online, setOnline] = useState(() => navigator.onLine);
  const batting = latest?.innings === 2 ? match.awayTeam : match.homeTeam;
  const [commentary, setCommentary] = useState<Record<number, CommentaryLine>>({});
  const [commentaryError, setCommentaryError] = useState(false);
  useEffect(() => {
    if (latest?.sequence === undefined) return;
    const controller = new AbortController();
    let timer: number | undefined;
    let attempt = 0;
    const refresh = async () => {
      try {
        const lines = await getCommentary(match.id, controller.signal);
        if (controller.signal.aborted) return;
        setCommentary(Object.fromEntries(lines.map((line) => [line.sequence, line])));
        setCommentaryError(false);
        const current = lines.find((line) => line.sequence === latest.sequence);
        if (current && (current.status === 'PENDING' || current.status === 'PROCESSING') && attempt < 5) {
          const delays = [500, 900, 1600, 2800, 4500];
          timer = window.setTimeout(() => void refresh(), delays[attempt++]);
        }
      } catch {
        if (!controller.signal.aborted) setCommentaryError(true);
      }
    };
    // One immediate request per ball; only retry while that ball's async line is pending.
    timer = window.setTimeout(() => void refresh(), 350);
    return () => { controller.abort(); if (timer !== undefined) window.clearTimeout(timer); };
  }, [match.id, latest?.sequence]);

  useEffect(() => {
    const onOnline = () => setOnline(true);
    const onOffline = () => setOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  return <section className="mt-5 space-y-5" aria-label="Live match dashboard">
    <div className="broadcast-hero">
      <div className="broadcast-stadium-art"><StadiumIllustration /></div>
      <div className="broadcast-top">
        <span className="broadcast-live"><span className="live-dot animate-pulse-live" /> LIVE MATCH CENTRE</span>
        <span role="status" className={'broadcast-connection ' + (status === 'connected' ? 'connection-online' : 'connection-waiting')}>
          {online && status === 'connected' ? <Wifi size={15} /> : <WifiOff size={15} />}
          {!online ? 'Offline · saved scorecard' : status === 'connected' ? 'Connected' : status === 'connecting' ? 'Connecting' : 'Reconnecting'}
        </span>
      </div>
      <div className="broadcast-teams">
        {[match.homeTeam, match.awayTeam].map((team) => <div className="team-identity" key={team}>
          <span className="team-badge">{initials(team)}</span>
          <span><strong>{team}</strong><small>{latest && batting === team ? 'Batting' : latest ? 'Bowling' : 'Awaiting play'}</small></span>
        </div>)}
      </div>
      {latest ? <>
        <div className="score-line" key={latest.sequence}>
          <div><p className="score-eyebrow">Cycle {latest.cycle} · Innings {latest.innings}</p>
            <p className="broadcast-score">{latest.inningsRuns}<span>/{latest.inningsWickets}</span></p>
          </div>
          <div className="score-stat"><CircleDot size={17} /><span><small>OVERS</small><strong>{latest.overs}</strong></span></div>
          <div className="score-stat"><Gauge size={17} /><span><small>RUN RATE</small><strong>{latest.legalBalls ? latest.runRate.toFixed(2) : '—'}</strong></span></div>
        </div>
        {latest.target !== null && <p className="score-eyebrow mt-3">Target {latest.target}</p>}
        <p className="score-eyebrow mt-3">Last delivery · {latest.batsmanName} facing {latest.bowlerName}</p>
      </> : <p className="mt-6 text-slate-300" role="status">Waiting for the first delivery…</p>}
      <div className="recent-strip">
        <span>LAST 6 BALLS</span>
        <div className="flex flex-wrap gap-2">
          {feed.length === 0 ? <small className="text-slate-400">Awaiting deliveries</small> :
            feed.slice(0, 6).reverse().map(ball => <span key={ball.sequence}
              className={'ball-pill ' + (ball.wicket ? 'ball-wicket' : '') + (ball.sequence === latest?.sequence ? ' ball-arrival' : '')}
              aria-label={'Delivery ' + ball.sequence + ': ' + (ball.wicket ? 'wicket' : ball.runs + ball.extras + ' runs')}>
              {ball.wicket ? 'W' : ball.extraType === 'WIDE' ? 'Wd' : ball.extraType === 'NO_BALL' ? 'Nb' : ball.runs + ball.extras}
            </span>)}
        </div>
      </div>
    </div>
    <WinProbability key={match.id} matchId={match.id} />
    <MatchScorecard match={match} />
      <InningsSummaryPanel matchId={match.id} />
    <div className="grid min-w-0 items-start gap-5 xl:grid-cols-[minmax(0,1.35fr)_minmax(0,1fr)]">
      <section className="surface min-w-0 p-4 sm:p-7" aria-label="Ball-by-ball commentary">
        <div className="flex items-center justify-between gap-3">
          <div><p className="panel-kicker">MATCH JOURNAL</p><h2 className="font-display mt-1 text-3xl font-bold uppercase text-white">Ball-by-ball</h2></div>
          <Activity className="text-pitch-400" size={23} />
        </div>
        {commentaryError && <p role="alert" className="mt-3 text-xs text-amber-300">AI commentary could not be refreshed.</p>}
        {feed.length === 0 ? <p className="mt-4 text-sm text-slate-400">Deliveries will appear here as they arrive.</p> :
          <ol className="mt-4 max-h-[42rem] divide-y divide-white/10 overflow-y-auto">
            {feed.map(ball => <li key={ball.sequence} className="flex items-start gap-4 py-4">
              <span className={'ball-pill shrink-0 ' + (ball.wicket ? 'ball-wicket' : '')}>
                {ball.wicket ? 'W' : ball.extraType === 'WIDE' ? 'Wd' : ball.extraType === 'NO_BALL' ? 'Nb' : ball.runs + ball.extras}
              </span>
              <div className="min-w-0">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Innings {ball.innings} · {ball.overNumber - 1}.{ball.ballNumber} · #{ball.sequence}</p>
                <p className="mt-1 text-sm font-semibold text-white">{commentary[ball.sequence]?.commentary ?? ball.commentary}</p>
                <p className="mt-1 text-xs text-slate-400">{ball.bowlerName} to {ball.batsmanName}</p>
                {commentary[ball.sequence]?.status === 'DONE' && <p className="mt-1 text-xs text-slate-500">AI commentary</p>}
                {commentary[ball.sequence]?.status === 'FALLBACK' && <p className="mt-1 text-xs text-slate-500">Score-based commentary · AI quota unavailable</p>}
              </div>
            </li>)}
          </ol>}
      </section>
      <aside className="min-w-0 space-y-5">
        <ChatPanel matchId={match.id} />
        <Link to={`/matches/${encodeURIComponent(match.id)}/ask`} className="surface surface-hover block p-5" aria-label="Open Ask the Match">
          <span className="panel-kicker">MATCH AI</span>
          <span className="mt-1 flex items-center gap-2 font-display text-xl font-bold uppercase text-white"><Activity size={18} className="text-pitch-400" /> Ask the Match</span>
          <span className="mt-2 block text-sm text-slate-400">Get verified answers about this innings, score and top scorer.</span>
          <span className="mt-3 inline-flex text-sm font-semibold text-pitch-300">Open assistant <span aria-hidden="true" className="ml-1">→</span></span>
        </Link>
        <PredictionPanel matchId={match.id} windowKey={latest
          ? `${latest.cycle}:${latest.innings}:${latest.overNumber}:${latest.legal && latest.legalBalls % 6 === 0}`
          : 'waiting'} />
      </aside>
    </div>
  </section>;
}
