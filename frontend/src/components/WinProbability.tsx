import { useEffect, useState } from 'react';
import { TrendingUp } from 'lucide-react';
import { apiFetch } from '../api/client';

interface Estimate {
  status: string;
  homeTeam: string;
  awayTeam: string;
  homeProbability: number | null;
  awayProbability: number | null;
  method: string;
  trainingCycles: number;
  validationBrier: number | null;
  projectedTarget: number | null;
  sequence: number;
}

export function WinProbability({ matchId }: { matchId: string }) {
  const [estimate, setEstimate] = useState<Estimate | null>(null);
  const [error, setError] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    let pending = false;
    const refresh = async () => {
      if (pending) return;
      pending = true;
      try {
        const data = await apiFetch<Estimate>('/matches/' + encodeURIComponent(matchId) + '/win-probability', { signal: controller.signal });
        setEstimate(data); setError(false);
      } catch { if (!controller.signal.aborted) setError(true); }
      finally { pending = false; }
    };
    void refresh();
    const timer = window.setInterval(() => void refresh(), 10000);
    return () => { controller.abort(); window.clearInterval(timer); };
  }, [matchId]);

  const ready = estimate?.homeProbability != null && estimate.awayProbability != null;
  return <section className="surface p-5 sm:p-7" aria-label="Win probability">
    <p className="panel-kicker">MODEL INSIGHTS</p>
    <h2 className="font-display mt-1 flex items-center gap-2 text-2xl font-bold uppercase text-white">
      <TrendingUp size={22} className="text-pitch-400" /> Win probability
    </h2>
    {error ? <p role="alert" className="mt-3 text-sm text-amber-300">Prediction service unavailable. Retrying automatically.</p>
      : !estimate ? <p role="status" className="mt-3 text-sm text-slate-400">Calculating prediction…</p>
      : !ready ? <p className="mt-3 text-sm text-slate-400">{estimate.method}. Prediction will appear when enough match history is available.</p>
      : <>
        <div className="mt-5 flex justify-between gap-3 text-sm font-semibold text-white">
          <span>{estimate.homeTeam} · {estimate.homeProbability?.toFixed(1)}%</span>
          <span className="text-right">{estimate.awayTeam} · {estimate.awayProbability?.toFixed(1)}%</span>
        </div>
        <div className="mt-3 flex h-3 overflow-hidden rounded-full bg-night-900" role="img"
          aria-label={estimate.homeTeam + ' ' + estimate.homeProbability + ' percent, ' + estimate.awayTeam + ' ' + estimate.awayProbability + ' percent'}>
          <div className="bg-pitch-400 transition-all duration-500" style={{ width: estimate.homeProbability + '%' }} />
          <div className="bg-sky-500 transition-all duration-500" style={{ width: estimate.awayProbability + '%' }} />
        </div>
        <p className="mt-3 text-sm text-slate-300">{estimate.homeProbability === estimate.awayProbability ? 'Even chances'
          : (estimate.homeProbability! > estimate.awayProbability! ? estimate.homeTeam : estimate.awayTeam) + ' currently favoured'}</p>
        <p className="mt-2 text-xs text-slate-400">{estimate.method}
          {estimate.trainingCycles > 0 && ' · ' + estimate.trainingCycles + ' training matches'}
          {estimate.validationBrier != null && ' · Validation Brier ' + estimate.validationBrier.toFixed(3)}
          {estimate.projectedTarget != null && ' · Target ' + estimate.projectedTarget}</p>
        <p className="mt-1 text-xs text-slate-400">Simulated T20 estimates can be uncertain. First-innings targets are projected.</p>
      </>}
  </section>;
}
