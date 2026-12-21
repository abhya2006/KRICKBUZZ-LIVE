import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, CalendarDays, MapPin } from 'lucide-react';
import { useMatchData } from '../hooks/useMatchData';
import { LiveScoreboard } from '../components/LiveScoreboard';

export function MatchDetail() {
  const { id = '' } = useParams();
  const { data, error, retry } = useMatchData(id);
  const match = data && !Array.isArray(data) ? data : null;

  return (
    <section className="mx-auto max-w-4xl px-4 py-10 sm:px-6 lg:py-16">
      <Link to="/match-centre" className="btn-ghost mb-6"><ArrowLeft size={16} /> Match Centre</Link>
      {error ? <div className="surface p-6"><p>{error}</p><button className="btn-ghost mt-4" onClick={retry}>Try again</button></div>
        : !match ? <p role="status">Loading match…</p>
        : <><article className="surface overflow-hidden p-6 sm:p-10">
          <span className="chip border-pitch-400/30 bg-pitch-400/10 text-pitch-200">{match.format} · {match.status}</span>
          <h1 className="font-display mt-5 text-4xl font-extrabold uppercase text-white sm:text-6xl">{match.title}</h1>
          <div className="mt-8 grid grid-cols-[1fr_auto_1fr] items-center gap-4 rounded-2xl bg-night-900 p-5 text-center">
            <span className="font-display text-2xl font-bold uppercase text-white">{match.homeTeam}</span>
            <span className="text-sm font-bold text-pitch-400">VS</span>
            <span className="font-display text-2xl font-bold uppercase text-white">{match.awayTeam}</span>
          </div>
          <div className="mt-6 space-y-3 text-slate-300">
            <p className="flex items-center gap-3"><CalendarDays size={18} /> {new Date(match.scheduledAt).toLocaleString()}</p>
            {match.venue && <p className="flex items-center gap-3"><MapPin size={18} /> {match.venue}</p>}
            {match.tossDetails && <p>{match.tossDetails}</p>}
            {match.resultSummary && <p>{match.resultSummary}</p>}
          </div>
        </article><LiveScoreboard key={match.id} match={match} /></>}
    </section>
  );
}
