import { Activity, Radio, Wifi, WifiOff } from 'lucide-react';
import type { CricketMatch } from '../api/matches';
import { useDeliveryStream } from '../hooks/useDeliveryStream';
import { PredictionPanel } from './PredictionPanel';
import { ChatPanel } from './ChatPanel';
import { AskMatchPanel } from './AskMatchPanel';
import { getCommentary, type CommentaryLine } from '../api/ai';
import { useEffect, useState } from 'react';

export function LiveScoreboard({ match }: { match: CricketMatch }) {
  const { status, feed, latest } = useDeliveryStream(match.id);
  const batting = latest?.innings === 2 ? match.awayTeam : match.homeTeam;
  const [commentary, setCommentary] = useState<Record<number, CommentaryLine>>({});
  const [commentaryError, setCommentaryError] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    const refresh = () => getCommentary(match.id, controller.signal).then((lines) => {
      setCommentary(Object.fromEntries(lines.map((line) => [line.sequence, line])));
      setCommentaryError(false);
    }).catch(() => { if (!controller.signal.aborted) setCommentaryError(true); });
    void refresh();
    const timer = window.setInterval(() => void refresh(), 4000);
    return () => { controller.abort(); window.clearInterval(timer); };
  }, [match.id]);
  return (
    <section className="mt-6 space-y-4" aria-label="Live scoreboard">
      <div className="surface overflow-hidden p-5 sm:p-8">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <span className="chip border-pitch-400/30 bg-pitch-400/10 text-pitch-200"><Radio size={14} /> Live score</span>
          <span role="status" className="flex items-center gap-2 text-xs font-semibold text-slate-300">
            {status === 'connected' ? <Wifi size={16} className="text-pitch-400" /> : <WifiOff size={16} className="text-amber-300" />}
            {status === 'connected' ? 'Connected' : status === 'connecting' ? 'Connecting' : 'Reconnecting'}
          </span>
        </div>
        {latest ? <>
          <p className="mt-6 text-xs font-bold uppercase tracking-widest text-slate-400">Cycle {latest.cycle} · Innings {latest.innings}</p>
          <h2 className="font-display mt-1 text-3xl font-bold uppercase text-white">{batting}</h2>
          <div className="mt-3 flex flex-wrap items-end gap-6">
            <p className="font-display text-6xl font-extrabold leading-none text-white">{latest.inningsRuns}<span className="text-pitch-400">/{latest.inningsWickets}</span></p>
            <div className="pb-1 text-sm text-slate-300">{latest.overs} overs<br />Run rate {latest.legalBalls ? latest.runRate.toFixed(2) : '—'}</div>
          </div>
          {latest.target !== null && <p className="mt-4 text-sm text-pitch-300">Target {latest.target}</p>}
        </> : <p className="mt-6 text-slate-300">Waiting for the first delivery…</p>}
      </div>
      <div className="grid items-start gap-4 lg:grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)]">
      <div className="surface p-5 sm:p-8">
        <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Activity size={20} className="text-pitch-400" /> Ball-by-ball commentary</h2>
        {commentaryError && <p className="mt-2 text-xs text-amber-300">AI commentary could not be refreshed.</p>}
        {feed.length === 0 ? <p className="mt-4 text-sm text-slate-400">Deliveries will appear here as they arrive.</p> :
          <ol className="mt-4 divide-y divide-white/10">
            {feed.map((ball) => <li key={ball.sequence} className="flex items-start gap-4 py-3">
              <span className={`grid h-10 w-10 shrink-0 place-items-center rounded-full text-sm font-bold ${ball.wicket ? 'bg-red-500/20 text-red-300' : 'bg-pitch-400/15 text-pitch-200'}`}>
                {ball.wicket ? 'W' : ball.extraType === 'WIDE' ? 'Wd' : ball.extraType === 'NO_BALL' ? 'Nb' : ball.runs + ball.extras}
              </span>
              <div className="min-w-0">
                <p className="text-xs font-semibold text-slate-400">Innings {ball.innings} · {ball.overNumber - 1}.{ball.ballNumber} · #{ball.sequence}</p>
                <p className="mt-1 text-sm font-semibold text-white">{commentary[ball.sequence]?.commentary ?? ball.commentary}</p>
                <p className="text-xs text-slate-500">{commentary[ball.sequence]?.status === 'DONE' ? 'Gemini commentary' : commentary[ball.sequence]?.status === 'UNAVAILABLE' ? 'Ball summary · AI not configured' : commentary[ball.sequence]?.status === 'FAILED' ? 'Ball summary · AI generation failed' : 'Ball summary · AI pending'}</p>
                <p className="text-xs text-slate-400">{ball.bowlerName} to {ball.batsmanName}</p>
              </div>
            </li>)}
          </ol>}
      </div>
      <aside className="space-y-4">
        <AskMatchPanel matchId={match.id} />
        <PredictionPanel matchId={match.id} sequence={latest?.sequence ?? 0} />
        <ChatPanel matchId={match.id} />
      </aside>
      </div>
    </section>
  );
}
