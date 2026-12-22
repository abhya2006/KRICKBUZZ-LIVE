import { useEffect, useState } from 'react';
import { Sparkles } from 'lucide-react';
import { getInningsSummaries, type InningsSummary } from '../api/ai';

export function InningsSummaryPanel({ matchId }: { matchId: string }) {
  const [items, setItems] = useState<InningsSummary[]>([]);
  useEffect(() => {
    const controller = new AbortController();
    const refresh = () => void getInningsSummaries(matchId, controller.signal).then(setItems).catch(() => undefined);
    refresh();
    const timer = window.setInterval(refresh, 5000);
    return () => { controller.abort(); window.clearInterval(timer); };
  }, [matchId]);
  if (items.length === 0) return null;
  return <section className="surface p-5 sm:p-7" aria-label="AI innings highlights">
    <p className="panel-kicker">INNINGS WRAP</p>
    <h2 className="font-display mt-1 flex items-center gap-2 text-2xl font-bold uppercase text-white"><Sparkles size={19} className="text-pitch-400" /> Three highlights</h2>
    {items.map(item => <div key={`${item.cycle}-${item.innings}`} className="mt-4">
      <p className="text-xs text-slate-400">Cycle {item.cycle} · Innings {item.innings}</p>
      {item.status === 'DONE' ? <ol className="mt-2 list-inside list-decimal space-y-2 text-sm text-slate-200">{item.highlights.map((line, i) => <li key={i}>{line}</li>)}</ol> :
        <p role="status" className="mt-2 text-sm text-slate-400">{item.status === 'UNAVAILABLE' ? 'AI summaries need an AI provider configured on the server.' : item.status === 'FAILED' ? 'Summary generation failed after retries.' : 'Preparing three match highlights…'}</p>}
    </div>)}
  </section>;
}
