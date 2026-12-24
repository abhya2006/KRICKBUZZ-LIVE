import { useEffect, useState, type FormEvent } from 'react';
import { Sparkles } from 'lucide-react';
import { askMatch, getAiProviderStatus, type AiProviderStatus } from '../api/ai';
import { ApiError } from '../api/client';

export function AskMatchPanel({ matchId }: { matchId: string }) {
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [providerStatus, setProviderStatus] = useState<AiProviderStatus | null>(null);
  const [statusFailed, setStatusFailed] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    const refresh = async () => {
      try {
        setProviderStatus(await getAiProviderStatus(controller.signal));
        setStatusFailed(false);
      } catch {
        if (!controller.signal.aborted) setStatusFailed(true);
      }
    };
    void refresh();
    return () => controller.abort();
  }, []);

  const limitedUntil = providerStatus?.rateLimitedUntil ? new Date(providerStatus.rateLimitedUntil) : null;
  const rateLimited = Boolean(limitedUntil && !Number.isNaN(limitedUntil.getTime()) && limitedUntil.getTime() > Date.now());
  const statusMessage = !providerStatus
    ? statusFailed ? 'AI status is temporarily unavailable. Verified match stats still work.' : 'Checking AI availability…'
    : !providerStatus.configured ? 'AI wording is not configured. Verified match stats are still available.'
      : rateLimited ? `${providerStatus.provider} has reached its rate limit${limitedUntil ? ` until ${limitedUntil.toLocaleString()}` : ''}. Verified match stats are still available.`
        : providerStatus.lastFailure ? 'AI wording is temporarily unavailable. Verified match stats are still available.'
          : `AI provider: ${providerStatus.provider}`;
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!question.trim() || loading) return;
    setLoading(true); setError(''); setAnswer('');
    try { setAnswer((await askMatch(matchId, question.trim())).answer); }
    catch (reason) {
      setError(reason instanceof ApiError && reason.status === 503 ? 'The AI provider is not configured on the server.' : 'The assistant is unavailable. Please try again.');
    } finally { setLoading(false); }
  };
  const prompts = ['Who is the top scorer?', 'What is the current score?', 'How many wickets have fallen?', 'What is the run rate?'];
  return <section className="surface p-5 sm:p-8" aria-label="Ask the Match">
    <h1 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Sparkles size={20} className="text-pitch-400" /> Ask the Match</h1>
    <p className="mt-2 text-sm text-slate-400">Ask for the top scorer, runs, wickets, overs or run rate in the current, first or second innings.</p>
    <p role="status" aria-live="polite" className={'mt-3 rounded-lg border px-3 py-2 text-xs ' + (rateLimited || statusFailed || providerStatus?.lastFailure ? 'border-amber-300/20 bg-amber-300/5 text-amber-200' : 'border-pitch-400/15 bg-pitch-400/5 text-slate-300')}>
      {statusMessage}
    </p>
    <form onSubmit={submit} className="mt-4 space-y-3">
      <label htmlFor="match-question" className="field-label">Your question</label>
      <input id="match-question" className="input" value={question} onChange={(event) => setQuestion(event.target.value)} maxLength={300} placeholder="Who is the top scorer?" required />
      <div className="flex flex-wrap gap-2" aria-label="Example questions">
        {prompts.map(prompt => <button type="button" key={prompt} onClick={() => setQuestion(prompt)} className="rounded-full border border-white/10 px-3 py-1.5 text-xs text-slate-300 transition hover:border-pitch-400/40 hover:text-white">{prompt}</button>)}
      </div>
      <button type="submit" className="btn-primary" disabled={loading || !question.trim()}>{loading ? 'Checking match data…' : 'Ask the Match'}</button>
    </form>
    {error && <p role="alert" className="mt-3 text-sm text-amber-300">{error}</p>}
    {answer && <p role="status" className="mt-4 rounded-xl bg-night-900 p-4 text-sm text-slate-200">{answer}</p>}
  </section>;
}
