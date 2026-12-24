import { ArrowLeft, Radio } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { AskMatchPanel } from '../components/AskMatchPanel';
import { useMatchData } from '../hooks/useMatchData';

export function AskMatchPage() {
  const { id = '' } = useParams();
  const { data, error, retry } = useMatchData(id);
  const match = data && !Array.isArray(data) ? data : null;

  return <section className="mx-auto max-w-4xl px-4 py-8 sm:px-6 lg:py-12">
    <Link to={`/matches/${encodeURIComponent(id)}`} className="btn-ghost mb-6"><ArrowLeft size={16} /> Back to live match</Link>
    {error ? <div className="surface p-6">
      <h1 className="font-display text-2xl font-bold uppercase text-white">Ask the Match</h1>
      <p role="alert" className="mt-3 text-sm text-amber-200">{error}</p>
      <button type="button" className="btn-ghost mt-4" onClick={retry}>Try again</button>
    </div> : !match ? <p role="status" className="surface p-6 text-slate-300">Loading match assistant…</p> : <>
      <header className="surface mb-5 overflow-hidden p-5 sm:p-7">
        <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-[0.18em] text-pitch-300"><Radio size={15} /> Match intelligence</div>
        <h1 className="font-display mt-3 text-3xl font-extrabold uppercase text-white sm:text-4xl">Ask the Match</h1>
        <p className="mt-2 text-sm text-slate-300">{match.title}</p>
        <p className="mt-1 text-xs text-slate-500">Answers use recorded score data at the time you ask. The live scoreboard keeps running separately.</p>
      </header>
      <AskMatchPanel matchId={match.id} />
    </>}
  </section>;
}
