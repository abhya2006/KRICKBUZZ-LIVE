import { useState, type FormEvent } from 'react';
import { Sparkles } from 'lucide-react';
import { askMatch } from '../api/ai';
import { ApiError } from '../api/client';

export function AskMatchPanel({ matchId }: { matchId: string }) {
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!question.trim() || loading) return;
    setLoading(true); setError(''); setAnswer('');
    try { setAnswer((await askMatch(matchId, question.trim())).answer); }
    catch (reason) {
      setError(reason instanceof ApiError && reason.status === 503 ? 'The AI provider is not configured on the server.' : 'The assistant is unavailable. Please try again.');
    } finally { setLoading(false); }
  };
  return <section className="surface p-5 sm:p-8" aria-label="Ask the Match">
    <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><Sparkles size={20} className="text-pitch-400" /> Ask the Match</h2>
    <p className="mt-2 text-sm text-slate-400">Ask about the current innings’ scorer, runs, wickets, overs or run rate.</p>
    <form onSubmit={submit} className="mt-4 space-y-3">
      <label htmlFor="match-question" className="field-label">Your question</label>
      <input id="match-question" className="input" value={question} onChange={(event) => setQuestion(event.target.value)} maxLength={300} placeholder="Who is the top scorer?" required />
      <button type="submit" className="btn-primary" disabled={loading || !question.trim()}>{loading ? 'Checking match data…' : 'Ask the Match'}</button>
    </form>
    {error && <p role="alert" className="mt-3 text-sm text-amber-300">{error}</p>}
    {answer && <p role="status" className="mt-4 rounded-xl bg-night-900 p-4 text-sm text-slate-200">{answer}</p>}
  </section>;
}
