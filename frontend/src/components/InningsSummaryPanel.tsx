import { memo, useEffect, useState } from 'react';
import { Sparkles } from 'lucide-react';
import { getInningsSummaries, type InningsSummary } from '../api/ai';

export const InningsSummaryPanel = memo(function InningsSummaryPanel({ matchId }: { matchId: string }) {
  const [items, setItems] = useState<InningsSummary[]>([]);
  useEffect(() => {
    const controller = new AbortController();
    let pending = false;
    const refresh = async () => {
      if (pending || controller.signal.aborted) return;
      pending = true;
      try { setItems(await getInningsSummaries(matchId, controller.signal)); }
      catch { /* Keep the last completed summary visible during a brief API outage. */ }
      finally { pending = false; }
    };
    void refresh();
    const timer = window.setInterval(() => void refresh(), 15000);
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
});
