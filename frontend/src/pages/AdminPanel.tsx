import { useEffect, useState, type FormEvent } from 'react';
import { Activity, Pause, Play, Radio, Save } from 'lucide-react';
import { apiFetch } from '../api/client';
import { getMatch, type CricketMatch } from '../api/matches';
import { MatchScorecard } from '../components/MatchScorecard';
import { AdminRosterEditor } from '../components/AdminRosterEditor';
import { useDeliveryStream } from '../hooks/useDeliveryStream';
import type { Delivery } from '../api/deliveries';

export function AdminPanel() {
  const [busy, setBusy] = useState(false);
  const [delivery, setDelivery] = useState<Delivery | null>(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [automatic, setAutomatic] = useState<boolean | null>(null);
  const [controlBusy, setControlBusy] = useState(false);
  const [runs, setRuns] = useState('0');
  const [extras, setExtras] = useState('0');
  const [extraType, setExtraType] = useState('');
  const [dismissalType, setDismissalType] = useState('');
  const [dismissedPlayer, setDismissedPlayer] = useState('');
  const [fielderName, setFielderName] = useState('');
  const [manualBusy, setManualBusy] = useState(false);
  const [manualError, setManualError] = useState('');
  const [manualNotice, setManualNotice] = useState('');
  const [match, setMatch] = useState<CricketMatch | null>(null);
  const stream = useDeliveryStream('demo');

  useEffect(() => {
    const controller = new AbortController();
    void getMatch('demo', controller.signal).then(setMatch).catch(() => undefined);
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void apiFetch<{ automaticEnabled: boolean }>('/admin/matches/demo/simulator', { signal: controller.signal })
      .then(value => setAutomatic(value.automaticEnabled))
      .catch(reason => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'Could not read simulator state.'); });
    return () => controller.abort();
  }, []);

  const setAutomaticMode = async (enabled: boolean) => {
    setControlBusy(true); setError(''); setNotice('');
    try {
      const state = await apiFetch<{ automaticEnabled: boolean }>('/admin/matches/demo/simulator', {
        method: 'PUT', body: { enabled },
      });
      setAutomatic(state.automaticEnabled);
      setNotice(state.automaticEnabled ? 'Automatic demo simulation is running.' : 'Automatic simulation paused. Manual scoring is ready.');
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Could not update simulator state.'); }
    finally { setControlBusy(false); }
  };

  const recordManual = async (event: FormEvent) => {
    event.preventDefault();
    setManualBusy(true); setManualError(''); setManualNotice('');
    try {
      const result = await apiFetch<Delivery>('/admin/matches/demo/deliveries', {
        method: 'POST',
        body: { runs: Number(runs), extras: Number(extras), extraType: extraType || null, dismissalType: dismissalType || null, dismissedPlayer: dismissedPlayer.trim() || null, fielderName: fielderName.trim() || null },
      });
      setDelivery(result);
      setManualNotice(`Ball ${result.sequence} saved and sent to connected fans.`);
      setRuns('0'); setExtras('0'); setExtraType(''); setDismissalType(''); setDismissedPlayer(''); setFielderName('');
    } catch (reason) { setManualError(reason instanceof Error ? reason.message : 'Could not record this delivery.'); }
    finally { setManualBusy(false); }
  };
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
        <button className="btn-primary min-h-11 w-full sm:w-auto" type="button" onClick={() => void simulate()} disabled={busy || automatic !== true}><Play size={17} fill="currentColor" />{busy ? 'Recording…' : 'Simulate demo ball'}</button>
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
    <div className="surface mt-5 p-5 sm:p-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Radio size={20} className="text-pitch-400" /> Scoring mode</h2>
          <p className="mt-1 text-sm text-slate-400">Pause the demo generator before entering a real match ball. This setting is stored in PostgreSQL and shared by backend instances.</p>
        </div>
        <button className="btn-ghost min-h-11 w-full sm:w-auto" type="button" disabled={controlBusy || automatic === null}
          onClick={() => void setAutomaticMode(!automatic)}>
          {automatic ? <><Pause size={16} /> Pause auto scoring</> : <><Play size={16} /> Resume demo simulation</>}
        </button>
      </div>
      <p className="mt-3 text-sm" role="status">{automatic === null ? 'Loading simulator state…' : automatic ? 'Demo simulation is active.' : 'Manual scoring mode is active.'}</p>
      <form className="mt-5 grid min-w-0 gap-3 sm:grid-cols-2 xl:grid-cols-3" onSubmit={recordManual}>
        <label className="field-label">Batter runs
          <select className="input mt-2" value={runs} onChange={event => setRuns(event.target.value)}>
            {[0, 1, 2, 3, 4, 6].map(value => <option key={value} value={value}>{value}</option>)}
          </select>
        </label>
        <label className="field-label">Extra type
          <select className="input mt-2" value={extraType} onChange={event => { const next = event.target.value; setExtraType(next); if (next === 'WIDE') setRuns('0'); if (next === 'WIDE' || next === 'NO_BALL') setExtras('1'); else if (next) setRuns('0'); else setExtras('0'); if ((next === 'WIDE' && dismissalType !== 'RUN_OUT' && dismissalType !== 'STUMPED') || (next === 'NO_BALL' && dismissalType !== 'RUN_OUT')) setDismissalType(''); }}>
            <option value="">None</option><option value="WIDE">Wide</option><option value="NO_BALL">No-ball</option><option value="BYE">Bye</option><option value="LEG_BYE">Leg bye</option>
          </select>
        </label>
        <label className="field-label">Extra runs
          <input className="input mt-2" type="number" min={extraType === 'WIDE' || extraType === 'NO_BALL' ? 1 : 0} max="6" value={extras} onChange={event => setExtras(event.target.value)} />
        </label>
        <label className="field-label">Wicket
          <select className="input mt-2" value={dismissalType} onChange={event => setDismissalType(event.target.value)}>
            <option value="">No wicket</option>
            {extraType === 'NO_BALL' ? <option value="RUN_OUT">Run out</option> : extraType === 'WIDE'
              ? <><option value="RUN_OUT">Run out</option><option value="STUMPED">Stumped</option></>
              : <><option value="BOWLED">Bowled</option><option value="CAUGHT">Caught</option><option value="LBW">LBW</option><option value="RUN_OUT">Run out</option><option value="STUMPED">Stumped</option><option value="HIT_WICKET">Hit wicket</option></>}
          </select>
        </label>
        <label className="field-label">Dismissed batter (optional)
          <input className="input mt-2" value={dismissedPlayer} onChange={event => setDismissedPlayer(event.target.value)} maxLength={100} placeholder="Defaults to striker" disabled={!dismissalType} />
        </label>
        {dismissalType === 'CAUGHT' && <label className="field-label">Fielder who took the catch
          <input className="input mt-2" value={fielderName} onChange={event => setFielderName(event.target.value)} maxLength={100} placeholder="Enter fielder name" />
        </label>}
        <div className="flex items-end sm:col-span-2 xl:col-span-3"><button className="btn-primary min-h-11 w-full sm:w-auto" type="submit" disabled={manualBusy || automatic !== false || (extraType === 'WIDE' && Number(runs) !== 0)}><Save size={16} />{manualBusy ? 'Saving ball…' : 'Record ball'}</button></div>
      </form>
      <p className="mt-3 text-xs text-slate-500">Pause automatic simulation to enable this form. Sequence, over, score, rate, batter/bowler and fan broadcast are calculated by the server. Wide and no-ball do not advance the legal-ball count.</p>
      {manualNotice && <p className="mt-3 text-sm text-pitch-200" role="status">{manualNotice}</p>}
      {manualError && <p className="mt-3 text-sm text-amber-300" role="alert">{manualError}</p>}
    </div>
    <AdminRosterEditor />
    {match && <div className="mt-5"><div className="mb-3 flex items-center justify-between gap-3"><h2 className="font-display text-xl font-bold uppercase text-white">Current match scorecard</h2><span className="text-xs text-slate-400" role="status">Stream {stream.status}</span></div><MatchScorecard match={match} /></div>}
  </section>;
}

