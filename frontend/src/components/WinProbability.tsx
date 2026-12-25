import { memo, useEffect, useState, type FormEvent } from 'react';
import { TrendingUp } from 'lucide-react';
import { apiFetch } from '../api/client';
import { useAuth } from '../auth/AuthContext';

interface Estimate {
  status: string;
  homeTeam: string;
  awayTeam: string;
  homeProbability: number | null;
  awayProbability: number | null;
  method: string;
  trainingMatches: number;
  validationBrier: number | null;
  projectedTarget: number | null;
  sequence: number;
  trainingSource: string;
}

export const WinProbability = memo(function WinProbability({ matchId }: { matchId: string }) {
  const { user } = useAuth();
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
          {estimate.trainingMatches > 0 && ' · ' + estimate.trainingMatches + ' training matches'}
          {estimate.validationBrier != null && ' · Validation Brier ' + estimate.validationBrier.toFixed(3)}
          {estimate.projectedTarget != null && ' · Target ' + estimate.projectedTarget}</p>
        <p className="mt-1 text-xs text-slate-400">{estimate.trainingSource}. Estimates can be uncertain. First-innings targets are projected.</p>
      </>}
    {user?.role === 'ADMIN' && <ModelTrainingPanel />}
  </section>;
});

function ModelTrainingPanel() {
  const [token, setToken] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState(false);
  const train = async (event: FormEvent) => {
    event.preventDefault();
    if (!file || busy) return;
    const body = new FormData();
    body.append('file', file);
    setBusy(true); setMessage(''); setError(false);
    try {
      const result = await apiFetch<{ trainingMatches: number; snapshots: number; validationBrier: number | null; source: string }>(
        '/admin/ml/training-data', { method: 'POST', headers: { 'X-Training-Token': token }, body });
      setMessage('Model trained on ' + result.trainingMatches + ' matches and ' + result.snapshots.toLocaleString()
        + ' snapshots. ' + (result.validationBrier === null ? '' : 'Validation Brier score ' + result.validationBrier.toFixed(3) + '.'));
      setToken('');
      setFile(null);
    } catch (reason) {
      setError(true);
      setMessage(reason instanceof Error ? reason.message : 'Could not train the model.');
    } finally { setBusy(false); }
  };
  return <details className="model-training mt-5 border-t border-white/10 pt-4">
    <summary className="cursor-pointer select-none text-sm font-semibold text-pitch-200">Train with my match data</summary>
    <p className="mt-3 text-xs leading-relaxed text-slate-400">
      Upload an historical T20 chase CSV with at least 10 matches and 40 snapshots.
      Use the sample template. Your file replaces the current training set.
    </p>
    <a className="mt-2 inline-flex text-xs font-semibold text-pitch-300 underline underline-offset-4"
      href="/model-training-template.csv" download>Download CSV template</a>
    <form onSubmit={train} className="mt-4 space-y-3">
      <label className="field-label" htmlFor="ml-training-token">Training token</label>
      <input id="ml-training-token" className="input" type="password" autoComplete="off"
        value={token} onChange={event => setToken(event.target.value)} placeholder="From backend environment settings" required />
      <label className="field-label" htmlFor="ml-training-file">Historical match data</label>
      <input id="ml-training-file" className="input file:mr-3 file:rounded-lg file:border-0 file:bg-pitch-700 file:px-3 file:py-2 file:text-xs file:font-semibold file:text-white"
        type="file" accept=".csv,text/csv" onChange={event => setFile(event.target.files?.[0] ?? null)} required />
      <button type="submit" className="btn-primary w-full" disabled={busy || !file || !token}>
        {busy ? 'Training model…' : 'Train win probability model'}
      </button>
    </form>
    {message && <p role={error ? 'alert' : 'status'} className={'mt-3 text-xs ' + (error ? 'text-amber-300' : 'text-pitch-200')}>{message}</p>}
  </details>;
}
