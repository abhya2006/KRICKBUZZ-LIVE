import { Link } from 'react-router-dom';
import { ArrowRight, CalendarDays, MapPin, Radio, Trophy } from 'lucide-react';
import { useMatchData } from '../hooks/useMatchData';
import { StadiumIllustration } from '../components/StadiumIllustration';
import { LiveScoreboard } from '../components/LiveScoreboard';

export function Home() {
  const { data, error, retry } = useMatchData();
  const matches = Array.isArray(data) ? data : [];
  const featured = matches.find(match => match.status === 'LIVE') ?? matches[0];

  return <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8 lg:py-12">
    <section className="home-feature">
      <div className="home-feature-art" aria-hidden="true"><StadiumIllustration /></div>
      <div className="relative z-10 max-w-2xl">
        <p className="panel-kicker flex items-center gap-2">
          {featured?.status === 'LIVE' ? <span className="live-dot animate-pulse-live" /> : <Radio size={15} />}
          {featured?.status === 'LIVE' ? 'Live from the match centre' : 'Cricket match centre'}
        </p>
        <h1 className="font-display mt-4 text-5xl font-extrabold uppercase leading-[.95] text-white sm:text-7xl">
          Every ball.<br /><span className="text-gradient-pitch">Live cricket.</span>
        </h1>
        <p className="mt-4 max-w-lg text-base leading-relaxed text-slate-300 sm:text-lg">Follow the score, the commentary and every moment of the match.</p>
        {featured && <div className="mt-5 inline-flex max-w-full flex-col gap-1 rounded-xl border border-white/10 bg-black/15 px-4 py-3 backdrop-blur-sm">
          <span className="text-xs font-bold uppercase tracking-[.16em] text-pitch-200">{featured.title}</span>
          <span className="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm font-semibold text-white">
            <span>{featured.homeTeam}</span><span aria-hidden="true" className="text-pitch-300">vs</span><span>{featured.awayTeam}</span>
          </span>
          {featured.venue && <span className="flex items-center gap-1.5 text-xs text-slate-300"><MapPin size={12} />{featured.venue}</span>}
        </div>}
        <div className="mt-6 flex flex-wrap items-center gap-3">
          {featured?.status === 'LIVE'
            ? <Link to={'/matches/' + encodeURIComponent(featured.id)} className="btn-primary !px-6 !py-3">Follow live <ArrowRight size={17} /></Link>
            : <Link to={featured ? '/matches/' + encodeURIComponent(featured.id) : '/match-centre'} className="btn-primary !px-6 !py-3">{featured ? 'View match' : 'Explore matches'} <ArrowRight size={17} /></Link>}
          <Link to="/match-centre" className="btn-ghost">
            All fixtures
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
          {matches.map(match => <Link key={match.id} to={'/matches/' + encodeURIComponent(match.id)} className="surface surface-hover block p-5 sm:p-6">
            <div className="flex items-center justify-between gap-3">
              <span className="chip border-pitch-400/25 bg-pitch-400/10 text-pitch-200">{match.status === 'LIVE' && <span className="live-dot" />}{match.status === 'SCHEDULED' ? 'Upcoming' : match.status}</span>
              <span className="text-xs font-bold text-slate-400">{match.format}</span>
            </div>
            <div className="mt-5 grid grid-cols-[1fr_auto_1fr] items-center gap-3">
              <h3 className="font-display text-xl font-bold uppercase leading-tight text-white sm:text-2xl">{match.homeTeam}</h3>
              <span className="rounded-full border border-white/10 bg-white/5 px-2.5 py-1 text-[10px] font-extrabold uppercase tracking-widest text-slate-400">vs</span>
              <h3 className="font-display text-right text-xl font-bold uppercase leading-tight text-white sm:text-2xl">{match.awayTeam}</h3>
            </div>
            <p className="mt-3 text-xs font-semibold uppercase tracking-wide text-slate-400">{match.title}</p>
            {match.venue && <p className="mt-2 flex items-center gap-2 text-sm text-slate-400"><MapPin size={15} /> {match.venue}</p>}
            {match.status === 'SCHEDULED' && <p className="mt-3 flex items-center gap-2 text-xs text-slate-400"><CalendarDays size={14} />{new Date(match.scheduledAt).toLocaleString()}</p>}
            {match.resultSummary && <p className="mt-3 line-clamp-2 text-sm text-slate-300">{match.resultSummary}</p>}
            <p className="mt-5 flex items-center gap-2 text-sm font-semibold text-pitch-300"><Trophy size={15} /> Match details <ArrowRight size={15} /></p>
          </Link>)}
        </div>}
    </section>
  </div>;
}
