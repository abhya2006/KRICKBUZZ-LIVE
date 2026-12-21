import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, CalendarDays, MapPin } from 'lucide-react';
import { useMatchData } from '../hooks/useMatchData';
import { LiveScoreboard } from '../components/LiveScoreboard';

export function MatchDetail() {
  const { id = '' } = useParams();
  const { data, error, retry } = useMatchData(id);
  const match = data && !Array.isArray(data) ? data : null;

  return (
    <section className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:py-12">
      <Link to="/match-centre" className="btn-ghost mb-6"><ArrowLeft size={16} /> Match Centre</Link>
      {error ? <div className="surface p-6"><p>{error}</p><button className="btn-ghost mt-4" onClick={retry}>Try again</button></div>
        : !match ? <p role="status">Loading match…</p>
        : <><article className="match-heading">
          <div className="flex flex-wrap items-center gap-3">
            <span className="chip border-pitch-400/30 bg-pitch-400/10 text-pitch-200">{match.format} · {match.status}</span>
            <span className="panel-kicker">KRICKBUZZ MATCH CENTRE</span>
          </div>
          <h1 className="font-display mt-4 text-4xl font-extrabold uppercase leading-tight text-white sm:text-6xl">{match.title}</h1>
          <div className="mt-3 flex flex-wrap gap-x-6 gap-y-2 text-sm text-slate-300">
            {match.status !== 'LIVE' && <p className="flex items-center gap-2"><CalendarDays size={16} className="text-pitch-400" /> {new Date(match.scheduledAt).toLocaleString()}</p>}
            {match.venue && <p className="flex items-center gap-2"><MapPin size={16} className="text-pitch-400" /> {match.venue}</p>}
            {match.tossDetails && <p>{match.tossDetails}</p>}
            {match.resultSummary && <p>{match.resultSummary}</p>}
          </div>
        </article><LiveScoreboard key={match.id} match={match} /></>}
    </section>
  );
}
