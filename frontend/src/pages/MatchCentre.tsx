import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, CalendarDays, Radio, Trophy, Tv } from 'lucide-react';
import { useMatchData } from '../hooks/useMatchData';

type Tab = 'live' | 'upcoming' | 'completed';
const tabs = [
  { id: 'live', label: 'Live', icon: Radio },
  { id: 'upcoming', label: 'Upcoming', icon: CalendarDays },
  { id: 'completed', label: 'Completed', icon: Trophy },
] as const;

export function MatchCentre() {
  const [tab, setTab] = useState<Tab>('upcoming');
  const { data, error, retry } = useMatchData();
  const matches = Array.isArray(data) ? data.filter((match) =>
    tab === 'live' ? match.status === 'LIVE' : tab === 'upcoming' ? match.status === 'SCHEDULED'
      : ['COMPLETED', 'ABANDONED', 'CANCELLED'].includes(match.status)) : [];

  return (
    <section className="relative overflow-hidden">
      <div className="pointer-events-none absolute inset-0 pitch-grid" aria-hidden="true" />
      <header className="relative border-b border-white/5 bg-night-950/40">
        <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8 lg:py-14">
          <span className="chip border-pitch-400/30 bg-pitch-400/10 text-pitch-200"><Tv size={14} /> Broadcast centre</span>
          <h1 className="font-display mt-4 text-5xl font-extrabold uppercase leading-none text-white sm:text-6xl">
            Match <span className="text-gradient-pitch">Centre</span>
          </h1>
          <p className="mt-4 text-slate-300">Browse fixtures and match details.</p>
        </div>
      </header>
      <div className="relative mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        <div role="tablist" aria-label="Match filters" className="inline-flex w-full max-w-md gap-1 rounded-2xl border border-white/10 bg-night-800/70 p-1.5">
          {tabs.map(({ id, label, icon: Icon }) => (
            <button key={id} type="button" role="tab" aria-selected={tab === id} onClick={() => setTab(id)}
              className={`flex flex-1 items-center justify-center gap-2 rounded-xl px-2 py-2.5 text-sm font-semibold ${tab === id ? 'bg-pitch-500 text-night-950' : 'text-slate-300 hover:bg-white/5'}`}>
              <Icon size={16} /> {label}
            </button>
          ))}
        </div>
        <div role="tabpanel" className="mt-6">
          {error ? <div className="surface p-6"><p>{error}</p><button className="btn-ghost mt-4" onClick={retry}>Try again</button></div>
            : data === null ? <p role="status" className="surface p-6">Loading fixtures…</p>
            : matches.length === 0 ? <div className="surface p-10 text-center text-slate-300">No {tab} matches listed.</div>
            : <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
              {matches.map((match) => (
                <Link key={match.id} to={`/matches/${encodeURIComponent(match.id)}`} className="surface surface-hover block p-6">
                  <div className="flex items-center justify-between">
                    <span className="chip border-pitch-400/30 bg-pitch-400/10 text-pitch-200">{match.format} · {match.status}</span>
                    <ArrowRight size={18} className="text-pitch-300" />
                  </div>
                  <h2 className="font-display mt-5 text-2xl font-bold uppercase text-white">{match.title}</h2>
                  <p className="mt-2 text-sm text-slate-400">{match.venue ?? 'Venue to be announced'}</p>
                  <p className="mt-4 flex items-center gap-2 text-sm text-slate-300"><CalendarDays size={16} /> {new Date(match.scheduledAt).toLocaleString()}</p>
                </Link>
              ))}
            </div>}
        </div>
      </div>
    </section>
  );
}
