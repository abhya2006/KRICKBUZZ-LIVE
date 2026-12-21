import { useState } from 'react';
import { Activity, Play } from 'lucide-react';
import { apiFetch } from '../api/client';
import type { Delivery } from '../api/deliveries';

export function AdminPanel() {
  const [busy, setBusy] = useState(false);
  const [delivery, setDelivery] = useState<Delivery | null>(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const simulate = async () => {
    setBusy(true); setError(''); setNotice('');
    try {
      const result = await apiFetch<Delivery>('/matches/demo/simulate', { method: 'POST' });
      setDelivery(result); setNotice(`Delivery ${result.sequence} was saved and broadcast to match fans.`);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Could not simulate the next delivery.'); }
    finally { setBusy(false); }
  };
  return <section className="mx-auto max-w-5xl px-4 py-8 sm:px-6 lg:py-12">
    <p className="panel-kicker">OPERATOR ACCESS</p>
    <h1 className="font-display mt-2 text-4xl font-extrabold uppercase text-white sm:text-6xl">Match control</h1>
    <p className="mt-3 max-w-2xl text-sm leading-relaxed text-slate-300">Only a server-provisioned ADMIN can trigger the demo simulator through this control. Each delivery is stored before the live stream is notified.</p>
    <div className="surface mt-7 p-5 sm:p-8">
      <div className="flex flex-wrap items-center justify-between gap-5">
        <div><h2 className="font-display text-2xl font-bold uppercase text-white">Demo match · live engine</h2><p className="mt-1 text-sm text-slate-400">Automatic simulator also runs on its server schedule.</p></div>
        <button className="btn-primary" type="button" onClick={() => void simulate()} disabled={busy}><Play size={17} fill="currentColor" />{busy ? 'Recording…' : 'Simulate next ball'}</button>
      </div>
      {notice && <p role="status" className="mt-5 flex items-center gap-2 text-sm text-pitch-200"><Activity size={16} />{notice}</p>}
      {error && <p role="alert" className="mt-5 text-sm text-red-300">{error}</p>}
      {delivery && <div className="mt-5 grid gap-3 rounded-xl border border-white/10 bg-night-900/60 p-4 sm:grid-cols-3">
        <p className="text-sm text-slate-300">Score <strong className="ml-2 text-white">{delivery.inningsRuns}/{delivery.inningsWickets}</strong></p>
        <p className="text-sm text-slate-300">Overs <strong className="ml-2 text-white">{delivery.overs}</strong></p>
        <p className="text-sm text-slate-300">Run rate <strong className="ml-2 text-white">{delivery.runRate.toFixed(2)}</strong></p>
        <p className="text-sm text-slate-300">Batter <strong className="ml-2 text-white">{delivery.batsmanName}</strong></p>
        <p className="text-sm text-slate-300">Bowler <strong className="ml-2 text-white">{delivery.bowlerName}</strong></p>
        <p className="text-sm text-slate-300">Last ball <strong className="ml-2 text-white">{delivery.commentary}</strong></p>
      </div>}
    </div>
  </section>;
}
