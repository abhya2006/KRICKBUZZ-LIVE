import { memo, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Check, Lock, Target, Trophy } from 'lucide-react';
import { getLeaderboard, getPredictionWindow, submitPrediction, type LeaderboardEntry, type PredictionWindow } from '../api/predictions';
import { useAuth } from '../auth/AuthContext';

const buckets = [
  { value: '0-5', label: '0–5 runs' },
  { value: '6-10', label: '6–10 runs' },
  { value: '11+', label: '11+ runs' },
] as const;

export const PredictionPanel = memo(function PredictionPanel({ matchId, windowKey }: { matchId: string; windowKey: string }) {
  const [windowData, setWindowData] = useState<PredictionWindow | null>(null);
  const [leaders, setLeaders] = useState<LeaderboardEntry[] | null>(null);
  const [leaderboardError, setLeaderboardError] = useState(false);
  const [leaderboardRefresh, setLeaderboardRefresh] = useState(0);
  const [windowError, setWindowError] = useState(false);
  const [error, setError] = useState('');
  const [now, setNow] = useState(Date.now);
  const [pending, setPending] = useState(false);
  const [chosen, setChosen] = useState<{ key: string; bucket: string } | null>(null);
  const [message, setMessage] = useState('');
  const { user } = useAuth();

  useEffect(() => {
    const controller = new AbortController();
    void getPredictionWindow(matchId, controller.signal).then(nextWindow => {
      if (!controller.signal.aborted) {
        setWindowData(nextWindow);
        setWindowError(false);
      }
    }).catch(() => { if (!controller.signal.aborted) setWindowError(true); });
    return () => controller.abort();
  }, [matchId, windowKey]);

  useEffect(() => {
    const controller = new AbortController();
    void getLeaderboard(matchId, controller.signal).then(leaderboard => {
      if (!controller.signal.aborted) {
        setLeaders(leaderboard);
        setLeaderboardError(false);
      }
    }).catch(() => { if (!controller.signal.aborted) setLeaderboardError(true); });
    return () => controller.abort();
  }, [matchId, windowKey, leaderboardRefresh]);

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  const windowKeyValue = windowData ? `${windowData.upcoming.cycle}-${windowData.upcoming.innings}-${windowData.upcoming.over}` : '';
  const seconds = windowData?.estimatedCloseAt ? Math.max(0, Math.ceil((Date.parse(windowData.estimatedCloseAt) - now) / 1000)) : null;
  const locked = seconds === 0 && Boolean(windowData?.currentLocked);

  useEffect(() => {
    setError('');
    setMessage('');
  }, [windowKeyValue]);

  const choose = async (bucket: typeof buckets[number]['value']) => {
    if (!windowData || windowError || pending || locked || !user) return;
    setPending(true); setMessage(''); setError('');
    try {
      await submitPrediction(matchId, { innings: windowData.upcoming.innings, over: windowData.upcoming.over, bucket });
      setChosen({ key: windowKeyValue, bucket });
      setMessage('Your prediction is saved and will lock automatically when the over begins.');
      setLeaderboardRefresh(value => value + 1);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Could not save this prediction.');
    } finally { setPending(false); }
  };

  return <section className="mt-6 space-y-4" aria-label="Predictions and leaderboard">
    <div className="surface min-w-0 p-4 sm:p-8">
      <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Target size={20} className="text-pitch-400" /> Over predictions</h2>
      {error && <p role="alert" className="mt-3 text-sm text-amber-300">{error}</p>}
      {windowError ? <p role="alert" className="mt-4 text-amber-300">Prediction window is temporarily unavailable.</p>
        : !windowData ? <p role="status" className="mt-4 text-slate-400">Loading prediction window…</p> : <>
        {windowData.currentLocked && <p className="mt-4 flex items-center gap-2 text-sm text-slate-400"><Lock size={15} /> Over {windowData.currentLocked.over} is locked · Innings {windowData.currentLocked.innings}</p>}
        <p className="mt-3 text-sm font-semibold text-pitch-300">Predict · Cycle {windowData.upcoming.cycle} · Innings {windowData.upcoming.innings} · Over {windowData.upcoming.over}</p>
        <p className="mt-1 text-xs text-slate-400">{seconds === null ? 'Open for predictions until this over begins.' : seconds > 0 ? `Locks in about ${seconds}s. Extras can extend the window.` : 'This prediction window is locked.'}</p>
        <div className="mt-4 grid gap-3 sm:grid-cols-3">
          {buckets.map(bucket => {
            const selected = chosen?.key === windowKeyValue && chosen.bucket === bucket.value;
            return <button key={bucket.value} type="button" onClick={() => void choose(bucket.value)}
              disabled={!user || pending || locked || Boolean(chosen?.key === windowKeyValue)}
              aria-pressed={selected}
              className={`rounded-xl border p-4 text-left transition disabled:cursor-not-allowed disabled:opacity-65 ${selected ? 'border-pitch-400 bg-pitch-400/15' : 'border-white/10 bg-night-900 hover:border-pitch-400/50'}`}>
              <span className="flex items-center justify-between gap-2 font-display text-xl font-bold text-white">{bucket.label}{selected && <Check size={18} className="text-pitch-300" />}</span>
              <span className="mt-1 block text-xs text-slate-400">10 exact · 3 adjacent points</span>
            </button>;
          })}
        </div>
        {!user && <p className="mt-3 text-sm text-slate-400"><Link className="font-semibold text-pitch-300 underline" to="/login">Log in</Link> to submit your prediction.</p>}
        {message && <p role="status" className="mt-3 text-sm text-pitch-200">{message}</p>}
      </>}
    </div>
    <div className="surface min-w-0 p-4 sm:p-8">
      <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Trophy size={20} className="text-flood-gold" /> Leaderboard</h2>
      {leaderboardError ? <div className="mt-4 flex flex-wrap items-center gap-3">
        <p role="alert" className="text-sm text-amber-300">Leaderboard is temporarily unavailable.</p>
        <button type="button" className="btn-ghost" onClick={() => setLeaderboardRefresh(value => value + 1)}>Retry leaderboard</button>
      </div> : !leaders ? <p role="status" className="mt-4 text-slate-400">Loading leaderboard…</p> : leaders.length === 0
        ? <p className="mt-4 text-sm text-slate-400">No predictions have been recorded for this match.</p>
        : <div className="mt-4 overflow-x-auto overscroll-x-contain"><table className="min-w-[28rem] w-full text-left text-sm text-slate-300">
          <thead className="text-xs uppercase text-slate-400"><tr><th className="py-2">Rank</th><th>Fan</th><th>Points</th><th>Correct</th></tr></thead>
          <tbody>{leaders.map(entry => <tr key={entry.userId} className="border-t border-white/5"><td className="py-3">#{entry.rank}</td><td>{entry.name}</td><td className="font-bold text-pitch-300">{entry.points}</td><td>{entry.correctPredictions}</td></tr>)}</tbody>
        </table></div>}
    </div>
  </section>;
});
