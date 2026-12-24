import { useEffect, useState } from 'react';
import { ClipboardList } from 'lucide-react';
import { getScorecard, type Scorecard } from '../api/scorecard';
import type { CricketMatch } from '../api/matches';
import { InningsCharts } from './InningsCharts';

export function MatchScorecard({ match, sequence }: { match: CricketMatch; sequence?: number }) {
  const [card, setCard] = useState<Scorecard | null>(null);
  const [selected, setSelected] = useState<number | null>(null);
  const [error, setError] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    let timer: number | undefined;
    const refresh = async () => {
      try {
        const next = await getScorecard(match.id, controller.signal);
        if (!controller.signal.aborted) { setCard(next); setError(false); }
      } catch {
        if (!controller.signal.aborted) setError(true);
      } finally {
        if (!controller.signal.aborted) timer = window.setTimeout(() => void refresh(), 15000);
      }
    };
    void refresh();
    return () => { controller.abort(); if (timer !== undefined) window.clearTimeout(timer); };
  }, [match.id, sequence]);

  const innings = card?.innings.find(item => item.number === selected) ?? card?.innings.at(-1);
  const team = (number: number) => number === 1 ? match.homeTeam : match.awayTeam;
  const extraTotal = innings ? Object.values(innings.extras).reduce((a, b) => a + b, 0) : 0;
  return <section className="surface min-w-0 overflow-hidden p-4 sm:p-7" aria-label="Match scorecard">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div><p className="panel-kicker">MATCH STATISTICS</p><h2 className="font-display mt-1 flex items-center gap-2 text-3xl font-bold uppercase text-white"><ClipboardList size={21} className="text-pitch-400" /> Scorecard</h2></div>
      {card && card.cycle > 0 && <span className="text-xs text-slate-400">Cycle {card.cycle} · Updated through #{card.sequence}</span>}
    </div>
    {error && <p role="alert" className="mt-3 text-sm text-amber-300">Scorecard refresh failed. Retrying automatically.</p>}
    {!card && !error && <p role="status" className="mt-4 text-slate-400">Loading scorecard…</p>}
    {card?.onField && <div className="mt-5 grid gap-3 sm:grid-cols-3" aria-label="Players for the next delivery">
      {[[`${team(card.onField.innings)} · On strike`, card.onField.striker], ['Non-striker', card.onField.nonStriker],
        [`${team(card.onField.innings === 1 ? 2 : 1)} · Bowling`, card.onField.bowler]].map(([role, name]) =>
        <div key={role} className={'player-card rounded-xl border border-pitch-400/25 bg-pitch-400/10 p-4' + (role.includes('On strike') ? ' player-card-striker' : '')}>
          <p className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-pitch-300">
            {role.includes('On strike') && <span className="player-live-dot" />}
            {role}
          </p>
          <p className="mt-1 font-display text-2xl font-bold text-white">{name}</p>
        </div>)}
    </div>}
    {card && card.innings.length === 0 && <p className="mt-4 text-slate-400">No deliveries recorded yet.</p>}
    {innings && card && <>
      <div className="mt-4 flex flex-wrap gap-2" aria-label="Select innings">
        {card.innings.map(item => <button key={item.number} type="button" aria-pressed={innings.number === item.number}
          onClick={() => setSelected(item.number)} className={innings.number === item.number ? 'btn-primary' : 'btn-ghost'}>
          {team(item.number)} · {item.runs}/{item.wickets}
        </button>)}
        {selected !== null && <button type="button" className="btn-ghost" onClick={() => setSelected(null)}>Follow live</button>}
      </div>
      <div className="mt-5 grid grid-cols-2 gap-3 sm:grid-cols-4">
        {[['Score', `${innings.runs}/${innings.wickets}`], ['Overs', innings.overs], ['Run rate', innings.legalBalls ? innings.runRate.toFixed(2) : '—'],
          ['Required rate', innings.requiredRate === null ? '—' : innings.requiredRate.toFixed(2)]].map(([label, value]) =>
          <div key={label} className="rounded-xl border border-white/10 bg-night-900/60 p-3">
            <p className="text-xs uppercase text-slate-400">{label}</p><p className="mt-1 text-xl font-bold text-white">{value}</p>
          </div>)}
      </div>
      {innings.target !== null && <p className="mt-3 text-sm text-slate-300">Target {innings.target} · {Math.max(0, innings.target - innings.runs)} runs needed</p>}
      <InningsCharts innings={innings} />
      <h3 className="mt-6 font-bold text-white">Batting</h3>
      <div className="mt-2 overflow-x-auto overscroll-x-contain rounded-lg"><table className="min-w-[34rem] w-full whitespace-nowrap text-left text-sm text-slate-300">
        <thead className="text-xs text-slate-400"><tr><th className="py-2">Batter</th><th>R</th><th>B</th><th>4s</th><th>6s</th><th>SR</th></tr></thead>
        <tbody>{innings.batters.map(b => <tr key={b.name} className="border-t border-white/10">
          <td className="py-2 pr-4"><span className="font-semibold text-white">{b.name}</span><small className="ml-2 text-slate-400">{b.dismissal ?? 'Not out'}</small></td>
          <td>{b.runs}</td><td>{b.balls}</td><td>{b.fours}</td><td>{b.sixes}</td><td>{b.balls ? (b.runs * 100 / b.balls).toFixed(1) : '—'}</td>
        </tr>)}</tbody>
      </table></div>
      <p className="mt-3 text-sm text-slate-400">Extras {extraTotal} · {Object.entries(innings.extras).filter(([, n]) => n > 0).map(([type, n]) => `${type.replace('_', ' ')} ${n}`).join(' · ') || 'None'}</p>
      <h3 className="mt-6 font-bold text-white">Bowling</h3>
      <div className="mt-2 overflow-x-auto overscroll-x-contain rounded-lg"><table className="min-w-[28rem] w-full whitespace-nowrap text-left text-sm text-slate-300">
        <thead className="text-xs text-slate-400"><tr><th className="py-2">Bowler</th><th>O</th><th>R</th><th>W</th><th>Econ</th></tr></thead>
        <tbody>{innings.bowlers.map(b => <tr key={b.name} className="border-t border-white/10"><td className="py-2 pr-4 font-semibold text-white">{b.name}</td>
          <td>{b.overs}</td><td>{b.runs}</td><td>{b.wickets}</td><td>{b.legalBalls ? b.economy.toFixed(2) : '—'}</td></tr>)}</tbody>
      </table></div>
    </>}
  </section>;
}
