import { Link } from 'react-router-dom';
import { ArrowRight, MapPin, Radio, Trophy } from 'lucide-react';
import { useMatchData } from '../hooks/useMatchData';
import { StadiumIllustration } from '../components/StadiumIllustration';
import { LIVE_DASHBOARD_URL } from '../api/client';
import { LiveScoreboard } from '../components/LiveScoreboard';

export function Home() {
  const { data, error, retry } = useMatchData();
  const matches = Array.isArray(data) ? data : [];
  const featured = matches.find(match => match.status === 'LIVE') ?? matches[0];

  return <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8 lg:py-12">
    <section className="home-feature">
      <div className="home-feature-art" aria-hidden="true"><StadiumIllustration /></div>
      <div className="relative z-10 max-w-2xl">
        <p className="panel-kicker flex items-center gap-2"><Radio size={15} /> Cricket match centre</p>
        <h1 className="font-display mt-4 text-5xl font-extrabold uppercase leading-[.95] text-white sm:text-7xl">
          Every ball.<br /><span className="text-gradient-pitch">Live cricket.</span>
        </h1>
        <p className="mt-4 max-w-lg text-base leading-relaxed text-slate-300 sm:text-lg">Follow the score, the commentary and every moment of the match.</p>
        <div className="mt-6 flex flex-wrap items-center gap-3">
          {featured?.status === 'LIVE'
            ? <Link to={'/matches/' + encodeURIComponent(featured.id)} className="btn-primary !px-6 !py-3">Watch live dashboard <ArrowRight size={17} /></Link>
            : <a href={LIVE_DASHBOARD_URL} className="btn-primary !px-6 !py-3">Open live dashboard <ArrowRight size={17} /></a>}
          <Link to={featured ? '/matches/' + encodeURIComponent(featured.id) : '/match-centre'} className="btn-ghost">
            Explore matches
          </Link>
        </div>
      </div>
    </section>
    {featured?.status === 'LIVE' && <LiveScoreboard key={featured.id} match={featured} />}
    <section className="mt-9" aria-labelledby="fixtures-title">
      <div className="mb-5 flex items-end justify-between gap-3">
        <div><p className="panel-kicker">Fixtures</p><h2 id="fixtures-title" className="font-display mt-1 text-3xl font-bold uppercase text-white">Match centre</h2></div>
        <Link to="/match-centre" className="text-sm font-semibold text-pitch-300 hover:text-white">View all <span aria-hidden="true">→</span></Link>
      </div>
      {error ? <div className="surface p-6"><p role="alert" className="text-slate-300">Matches could not be loaded.</p><button className="btn-ghost mt-3" onClick={retry}>Try again</button></div>
        : data === null ? <p role="status" className="surface p-6 text-slate-300">Loading matches…</p>
        : matches.length === 0 ? <p className="surface p-6 text-slate-300">No matches available yet.</p>
        : <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {matches.map(match => <Link key={match.id} to={'/matches/' + encodeURIComponent(match.id)} className="surface surface-hover block p-6">
            <div className="flex items-center justify-between gap-3">
              <span className="chip border-pitch-400/25 bg-pitch-400/10 text-pitch-200">{match.status === 'LIVE' && <span className="live-dot" />}{match.status === 'SCHEDULED' ? 'Upcoming' : match.status}</span>
              <span className="text-xs font-bold text-slate-400">{match.format}</span>
            </div>
            <h3 className="font-display mt-5 text-2xl font-bold uppercase text-white">{match.title}</h3>
            {match.venue && <p className="mt-2 flex items-center gap-2 text-sm text-slate-400"><MapPin size={15} /> {match.venue}</p>}
            <p className="mt-5 flex items-center gap-2 text-sm font-semibold text-pitch-300"><Trophy size={15} /> Match details <ArrowRight size={15} /></p>
          </Link>)}
        </div>}
    </section>
  </div>;
}
