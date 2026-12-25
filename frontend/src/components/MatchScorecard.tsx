import { memo, useEffect, useState } from 'react';
import { ClipboardList } from 'lucide-react';
import { getPlayerProfile, getScorecard, type PlayerProfile, type Scorecard } from '../api/scorecard';
import type { CricketMatch } from '../api/matches';
import { InningsCharts } from './InningsCharts';

export const MatchScorecard = memo(function MatchScorecard({ match }: { match: CricketMatch }) {
  const [card, setCard] = useState<Scorecard | null>(null);
  const [selected, setSelected] = useState<number | null>(null);
  const [error, setError] = useState(false);
  const [player, setPlayer] = useState<PlayerProfile | null>(null);
  const [playerError, setPlayerError] = useState('');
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
  }, [match.id]);

  const innings = card?.innings.find(item => item.number === selected) ?? card?.innings.at(-1);
  const team = (number: number) => number === 1 ? match.homeTeam : match.awayTeam;
  const extraTotal = innings ? Object.values(innings.extras).reduce((a, b) => a + b, 0) : 0;
  const openPlayer = async (name: string) => {
    setPlayer(null); setPlayerError('');
    try { setPlayer(await getPlayerProfile(match.id, name)); }
    catch (reason) { setPlayerError(reason instanceof Error ? reason.message : 'Player details unavailable.'); }
  };
  const playerButton = (name: string) => <button type="button" onClick={() => void openPlayer(name)} className="font-semibold text-white underline decoration-pitch-400/60 underline-offset-4 hover:text-pitch-200 focus-visible:outline focus-visible:outline-2 focus-visible:outline-pitch-300" aria-label={`Open ${name} player details`}>{name}</button>;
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
        <button type="button" key={role} onClick={() => void openPlayer(name)} className={'player-card rounded-xl border border-pitch-400/25 bg-pitch-400/10 p-4 text-left' + (role.includes('On strike') ? ' player-card-striker' : '')} aria-label={`Open ${name} player details`}>
          <p className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-pitch-300">
            {role.includes('On strike') && <span className="player-live-dot" />}
            {role}
          </p>
          <p className="mt-1 font-display text-2xl font-bold text-white">{name}</p>
        </button>)}
    </div>}
    {playerError && <p role="alert" className="mt-4 text-sm text-amber-300">{playerError}</p>}
    {player && <aside className="mt-4 rounded-xl border border-pitch-400/30 bg-night-900 p-4 sm:p-5" aria-label={`${player.name} profile`}>
      <div className="flex items-start justify-between gap-4">
        <div className="flex min-w-0 items-center gap-4">
          {player.photoUrl ? <img src={player.photoUrl} alt={`${player.name} profile`} referrerPolicy="no-referrer" className="h-20 w-20 rounded-full border border-white/15 object-cover" /> : <div aria-hidden="true" className="grid h-20 w-20 shrink-0 place-items-center rounded-full bg-pitch-400/15 font-display text-3xl font-bold text-pitch-200">{player.name.slice(0, 1).toUpperCase()}</div>}
          <div><p className="panel-kicker">{player.side} SQUAD</p><h3 className="font-display text-2xl font-bold text-white">{player.name}</h3><p className="text-xs text-slate-400">Match profile · career figures are admin verified</p></div>
        </div>
        <button type="button" className="btn-ghost shrink-0" onClick={() => setPlayer(null)} aria-label="Close player profile">Close</button>
      </div>
      <div className="mt-4 grid grid-cols-2 gap-2 text-sm sm:grid-cols-4">
        {[['Matches', player.careerMatches], ['Career runs', player.careerRuns], ['Career wickets', player.careerWickets], ['Career catches', player.careerCatches]].map(([label, value]) => <div key={String(label)} className="rounded-lg bg-white/5 p-3"><p className="text-xs text-slate-400">{label}</p><p className="mt-1 font-bold text-white">{value ?? 'Not added'}</p></div>)}
      </div>
      <p className="mt-4 text-xs font-semibold uppercase tracking-wide text-pitch-200">This match · current cycle</p>
      <div className="mt-2 grid grid-cols-2 gap-2 text-sm sm:grid-cols-4">
        {[["Batting", `${player.currentRuns} runs · ${player.currentBalls} balls`], ["Bowling", `${player.currentBowlingWickets} wickets · ${player.currentBowlingRuns} runs`], ["Catches", player.currentCatches], ["Photo source", player.photoUrl ? 'Admin supplied' : 'Not added']].map(([label, value]) => <div key={String(label)} className="rounded-lg bg-white/5 p-3"><p className="text-xs text-slate-400">{label}</p><p className="mt-1 font-semibold text-white">{value}</p></div>)}
      </div>
    </aside>}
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
          <td className="py-2 pr-4">{playerButton(b.name)}<small className="ml-2 text-slate-400">{b.dismissal ?? 'Not out'}</small></td>
          <td>{b.runs}</td><td>{b.balls}</td><td>{b.fours}</td><td>{b.sixes}</td><td>{b.balls ? (b.runs * 100 / b.balls).toFixed(1) : '—'}</td>
        </tr>)}</tbody>
      </table></div>
      <p className="mt-3 text-sm text-slate-400">Extras {extraTotal} · {Object.entries(innings.extras).filter(([, n]) => n > 0).map(([type, n]) => `${type.replace('_', ' ')} ${n}`).join(' · ') || 'None'}</p>
      <h3 className="mt-6 font-bold text-white">Bowling</h3>
      <div className="mt-2 overflow-x-auto overscroll-x-contain rounded-lg"><table className="min-w-[28rem] w-full whitespace-nowrap text-left text-sm text-slate-300">
        <thead className="text-xs text-slate-400"><tr><th className="py-2">Bowler</th><th>O</th><th>R</th><th>W</th><th>Econ</th></tr></thead>
        <tbody>{innings.bowlers.map(b => <tr key={b.name} className="border-t border-white/10"><td className="py-2 pr-4">{playerButton(b.name)}</td>
          <td>{b.overs}</td><td>{b.runs}</td><td>{b.wickets}</td><td>{b.legalBalls ? b.economy.toFixed(2) : '—'}</td></tr>)}</tbody>
      </table></div>
    </>}
  </section>;
});
