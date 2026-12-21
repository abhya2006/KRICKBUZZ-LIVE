import { useEffect, useState } from 'react';
import { Lock, Target, Trophy } from 'lucide-react';
import { getLeaderboard, getPredictionWindow, type LeaderboardEntry, type PredictionWindow } from '../api/predictions';

export function PredictionPanel({ matchId, sequence }: { matchId: string; sequence: number }) {
  const [windowData, setWindowData] = useState<PredictionWindow | null>(null);
  const [leaders, setLeaders] = useState<LeaderboardEntry[]>([]);
  const [error, setError] = useState(false);
  const [now, setNow] = useState(Date.now);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([getPredictionWindow(matchId, controller.signal), getLeaderboard(matchId, controller.signal)])
      .then(([windowResult, leaderboard]) => {
        setWindowData(windowResult);
        setLeaders(leaderboard);
        setError(false);
      }).catch(() => { if (!controller.signal.aborted) setError(true); });
    return () => controller.abort();
  }, [matchId, sequence]);

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  const seconds = windowData?.estimatedCloseAt
    ? Math.max(0, Math.ceil((Date.parse(windowData.estimatedCloseAt) - now) / 1000)) : null;
  return <section className="mt-6 space-y-4" aria-label="Predictions and leaderboard">
    <div className="surface p-5 sm:p-8">
      <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Target size={20} className="text-pitch-400" /> Over predictions</h2>
      {error ? <p className="mt-4 text-sm text-amber-300">Prediction data is temporarily unavailable.</p> : !windowData ? <p className="mt-4 text-slate-400">Loading prediction window…</p> : <>
        {windowData.currentLocked && <p className="mt-4 flex items-center gap-2 text-sm text-slate-400"><Lock size={15} /> Cycle {windowData.currentLocked.cycle} · Innings {windowData.currentLocked.innings} · Over {windowData.currentLocked.over} locked</p>}
        <p className="mt-3 text-sm font-semibold text-pitch-300">Upcoming · Cycle {windowData.upcoming.cycle} · Innings {windowData.upcoming.innings} · Over {windowData.upcoming.over}</p>
        <p className="mt-1 text-xs text-slate-400">{seconds === null ? 'Waiting for the simulator' : `Estimated lock in ${seconds}s`}. Extras can extend the window.</p>
        <div className="mt-4 grid gap-3 sm:grid-cols-3">
          {['0–5 runs', '6–10 runs', '11+ runs'].map((label) => <div key={label} className="rounded-xl border border-white/10 bg-night-900 p-4">
            <p className="font-display text-xl font-bold text-white">{label}</p><p className="mt-1 text-xs text-slate-400">10 points for a correct bucket</p>
          </div>)}
        </div>
        <p className="mt-4 text-xs text-slate-400">Prediction submissions are unavailable until accounts are connected.</p>
      </>}
    </div>
    <div className="surface p-5 sm:p-8">
      <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Trophy size={20} className="text-pitch-400" /> Leaderboard</h2>
      {error ? <p className="mt-4 text-sm text-amber-300">Leaderboard is temporarily unavailable.</p> : !windowData ? <p className="mt-4 text-slate-400">Loading leaderboard…</p> : leaders.length === 0
        ? <p className="mt-4 text-sm text-slate-400">No predictions have been recorded for this match.</p>
        : <div className="mt-4 overflow-x-auto"><table className="w-full text-left text-sm text-slate-300">
          <thead className="text-xs uppercase text-slate-400"><tr><th className="py-2">Rank</th><th>Fan</th><th>Points</th><th>Correct</th></tr></thead>
          <tbody>{leaders.map((entry) => <tr key={entry.userId} className="border-t border-white/10"><td className="py-3">{entry.rank}</td><td className="font-semibold text-white">{entry.name}</td><td>{entry.points}</td><td>{entry.correctPredictions}</td></tr>)}</tbody>
        </table></div>}
    </div>
  </section>;
}
