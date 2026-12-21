import { useId } from 'react';
import { BarChart3 } from 'lucide-react';
import type { InningsScorecard } from '../api/scorecard';

const colors = ['#34d399', '#60a5fa', '#fbbf24', '#c084fc'];

export function InningsCharts({ innings }: { innings: InningsScorecard }) {
  const gradient = useId().replace(/:/g, '');
  const overs = innings.overSummary ?? [];
  const mix = innings.runMix;
  if (!overs.length || !mix) return null;
  const maxOver = Math.max(1, overs.at(-1)?.number ?? 1);
  const maxRuns = Math.max(4, ...overs.map(o => o.runs));
  const maxTotal = Math.max(4, innings.runs);
  const x = (over: number) => 38 + over / maxOver * 510;
  const y = (value: number, max: number) => 178 - value / max * 148;
  const points = [[38, 178], ...overs.map(o => [x(o.number), y(o.cumulativeRuns, maxTotal)])];
  const line = points.map(([px, py]) => `${px},${py}`).join(' ');
  const area = `38,178 ${line} ${x(maxOver)},178`;
  const slices = [
    { label: 'Fours', value: mix.fours }, { label: 'Sixes', value: mix.sixes },
    { label: 'Other batting runs', value: mix.otherBatRuns }, { label: 'Extras', value: mix.extras }
  ];
  const total = slices.reduce((sum, s) => sum + s.value, 0);
  let offset = 0;
  const segments = slices.map((slice, index) => {
    const percent = total ? slice.value / total * 100 : 0;
    const segment = { ...slice, percent, offset, color: colors[index] };
    offset += percent;
    return segment;
  });
  const ticks = [...new Set([0, ...Array.from({ length: Math.min(5, maxOver) }, (_, i) => Math.round((i + 1) * maxOver / Math.min(5, maxOver)))])];
  return <section className="mt-7" aria-label="Innings charts">
    <div className="flex items-center gap-2"><BarChart3 size={20} className="text-pitch-400" /><h3 className="font-display text-2xl font-bold uppercase text-white">Innings analytics</h3></div>
    <div className="mt-3 grid gap-4 lg:grid-cols-2">
      <figure className="rounded-2xl border border-white/10 bg-night-900/60 p-4">
        <figcaption className="font-semibold text-white">Run progression</figcaption>
        <p className="text-xs text-slate-400">Cumulative runs by over</p>
        <svg viewBox="0 0 570 210" role="img" aria-label={`Run progression: ${innings.runs} runs after ${innings.overs} overs`} className="mt-3 w-full">
          <defs><linearGradient id={gradient} x1="0" y1="0" x2="0" y2="1"><stop stopColor="#34d399" stopOpacity=".35" /><stop offset="1" stopColor="#34d399" stopOpacity=".02" /></linearGradient></defs>
          {[0, .25, .5, .75, 1].map(t => <g key={t}><line x1="38" x2="548" y1={y(t * maxTotal, maxTotal)} y2={y(t * maxTotal, maxTotal)} stroke="currentColor" opacity=".13" />
            <text x="30" y={y(t * maxTotal, maxTotal) + 4} textAnchor="end" fill="currentColor" fontSize="11" opacity=".7">{Math.round(t * maxTotal)}</text></g>)}
          <polygon points={area} fill={`url(#${gradient})`} />
          <polyline points={line} fill="none" stroke="#34d399" strokeWidth="3" strokeLinejoin="round" strokeLinecap="round" />
          {ticks.map(t => <text key={t} x={x(t)} y="199" textAnchor="middle" fill="currentColor" opacity=".7" fontSize="11">{t}</text>)}
        </svg>
      </figure>
      <figure className="rounded-2xl border border-white/10 bg-night-900/60 p-4">
        <figcaption className="font-semibold text-white">Runs per over</figcaption>
        <p className="text-xs text-slate-400">Each bar shows one over</p>
        <svg viewBox="0 0 570 210" role="img" aria-label="Runs scored in each over" className="mt-3 w-full">
          {[0, .25, .5, .75, 1].map(t => <g key={t}><line x1="38" x2="548" y1={y(t * maxRuns, maxRuns)} y2={y(t * maxRuns, maxRuns)} stroke="currentColor" opacity=".13" />
            <text x="30" y={y(t * maxRuns, maxRuns) + 4} textAnchor="end" fill="currentColor" fontSize="11" opacity=".7">{Math.round(t * maxRuns)}</text></g>)}
          {overs.map(o => { const width = 510 / maxOver; return <rect key={o.number} x={38 + (o.number - 1) * width + width * .15}
            y={y(o.runs, maxRuns)} width={width * .7} height={178 - y(o.runs, maxRuns)} rx="2" fill={o.wickets ? '#f87171' : '#60a5fa'}>
            <title>Over {o.number}: {o.runs} runs, {o.wickets} wickets</title></rect>; })}
          {ticks.map(t => <text key={t} x={x(t)} y="199" textAnchor="middle" fill="currentColor" opacity=".7" fontSize="11">{t}</text>)}
        </svg>
        <p className="text-xs text-slate-400"><span className="text-red-400">●</span> Over with wicket</p>
      </figure>
      <figure className="rounded-2xl border border-white/10 bg-night-900/60 p-4 lg:col-span-2">
        <figcaption className="font-semibold text-white">Scoring breakdown</figcaption>
        <p className="text-xs text-slate-400">Share of innings runs</p>
        <div className="mt-3 flex flex-wrap items-center gap-5">
          <svg viewBox="0 0 120 120" role="img" aria-label={`Scoring breakdown of ${total} runs`} className="h-32 w-32 shrink-0">
            <circle cx="60" cy="60" r="43" fill="none" stroke="currentColor" opacity=".12" strokeWidth="17" />
            {segments.filter(s => s.value > 0).map(s => <circle key={s.label} cx="60" cy="60" r="43" pathLength="100" fill="none"
              stroke={s.color} strokeWidth="17" strokeDasharray={`${s.percent} ${100 - s.percent}`} strokeDashoffset={-s.offset} transform="rotate(-90 60 60)">
              <title>{s.label}: {s.value} runs</title></circle>)}
            <text x="60" y="60" textAnchor="middle" fill="currentColor" fontWeight="bold" fontSize="19">{total}</text>
            <text x="60" y="74" textAnchor="middle" fill="currentColor" fontSize="9" opacity=".7">RUNS</text>
          </svg>
          <ul className="min-w-40 flex-1 space-y-2 text-sm text-slate-300">{segments.map(s => <li key={s.label} className="flex items-center gap-2">
            <span className="h-3 w-3 rounded-full" style={{ backgroundColor: s.color }} /><span className="flex-1">{s.label}</span>
            <strong className="text-white">{s.value}</strong><span className="w-12 text-right text-xs">{s.percent.toFixed(1)}%</span>
          </li>)}</ul>
        </div>
      </figure>
    </div>
    <details className="mt-3 text-sm text-slate-300"><summary className="cursor-pointer text-pitch-300">View over data</summary>
      <div className="mt-2 max-h-64 overflow-auto"><table className="w-full text-left"><thead><tr><th>Over</th><th>Runs</th><th>Wickets</th><th>Total</th></tr></thead>
        <tbody>{overs.map(o => <tr key={o.number}><td>{o.number}</td><td>{o.runs}</td><td>{o.wickets}</td><td>{o.cumulativeRuns}</td></tr>)}</tbody>
      </table></div>
    </details>
  </section>;
}
