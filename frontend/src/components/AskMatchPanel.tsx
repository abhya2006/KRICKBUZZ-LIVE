import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Mic, MicOff, Sparkles } from 'lucide-react';
import { askMatch, getAiProviderStatus, type AiProviderStatus } from '../api/ai';
import { ApiError } from '../api/client';

type SpeechResultEvent = { resultIndex: number; results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal: boolean }> };
type SpeechRecognitionLike = {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  onresult: ((event: SpeechResultEvent) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
};
type SpeechWindow = Window & { SpeechRecognition?: new () => SpeechRecognitionLike; webkitSpeechRecognition?: new () => SpeechRecognitionLike };

export function AskMatchPanel({ matchId }: { matchId: string }) {
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [providerStatus, setProviderStatus] = useState<AiProviderStatus | null>(null);
  const [statusFailed, setStatusFailed] = useState(false);
  const [listening, setListening] = useState(false);
  const [voiceLanguage, setVoiceLanguage] = useState<'en-IN' | 'hi-IN'>('hi-IN');
  const [voiceSupported] = useState(() => typeof window !== 'undefined' && Boolean((window as SpeechWindow).SpeechRecognition || (window as SpeechWindow).webkitSpeechRecognition));
  const recognition = useRef<SpeechRecognitionLike | null>(null);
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
  useEffect(() => () => recognition.current?.stop(), []);

  const limitedUntil = providerStatus?.rateLimitedUntil ? new Date(providerStatus.rateLimitedUntil) : null;
  const rateLimited = Boolean(limitedUntil && !Number.isNaN(limitedUntil.getTime()) && limitedUntil.getTime() > Date.now());
  const statusMessage = !providerStatus
    ? statusFailed ? 'AI status is temporarily unavailable. Verified match stats still work.' : 'Checking AI availability…'
    : !providerStatus.configured ? 'AI wording is not configured. Verified match stats are still available.'
      : rateLimited ? 'AI wording is temporarily rate-limited. Verified match stats are still available.'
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
  const toggleVoiceInput = () => {
    if (listening) { recognition.current?.stop(); return; }
    const SpeechRecognition = (window as SpeechWindow).SpeechRecognition || (window as SpeechWindow).webkitSpeechRecognition;
    if (!SpeechRecognition) { setError('Voice input is not supported by this browser. You can type your question instead.'); return; }
    const instance = new SpeechRecognition();
    recognition.current = instance;
    instance.lang = voiceLanguage;
    instance.continuous = false;
    instance.interimResults = false;
    instance.onresult = (event) => {
      const transcript = Array.from(event.results).slice(event.resultIndex).filter(result => result.isFinal).map(result => result[0].transcript.trim()).join(' ');
      if (transcript) setQuestion(transcript.slice(0, 300));
    };
    instance.onerror = (event) => {
      setListening(false);
      setError(event.error === 'not-allowed' ? 'Microphone access is blocked. Allow microphone access in your browser, or type your question.' : 'Voice input could not hear that. Please try again or type your question.');
    };
    instance.onend = () => setListening(false);
    setError('');
    setListening(true);
    try { instance.start(); }
    catch { setListening(false); setError('Voice input could not start. Please try again or type your question.'); }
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
      <div className="flex gap-2">
        <input id="match-question" className="input min-w-0 flex-1" value={question} onChange={(event) => setQuestion(event.target.value)} maxLength={300} placeholder="Who is the top scorer?" required />
        <button type="button" onClick={toggleVoiceInput} disabled={!voiceSupported || loading} aria-pressed={listening}
          aria-label={listening ? 'Stop voice input' : 'Speak your question'} title={!voiceSupported ? 'Voice input is not supported in this browser' : listening ? 'Stop listening' : 'Speak your question'}
          className={'grid min-h-11 min-w-11 place-items-center rounded-xl border transition ' + (listening ? 'border-red-400/50 bg-red-400/10 text-red-300' : 'border-white/10 bg-white/5 text-slate-200 hover:border-pitch-400/40 hover:text-white') }>
          {listening ? <MicOff size={18} /> : <Mic size={18} />}
        </button>
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p role="status" aria-live="polite" className="text-xs text-slate-500">{listening ? 'Listening… speak your question now.' : voiceSupported ? 'Tap the microphone to dictate, review the transcript, then ask.' : 'Voice input is unavailable in this browser; you can type your question.'}</p>
        {voiceSupported && <div className="flex gap-1" aria-label="Voice recognition language">
          <button type="button" aria-pressed={voiceLanguage === 'hi-IN'} onClick={() => setVoiceLanguage('hi-IN')} className={'rounded-md px-2 py-1 text-xs ' + (voiceLanguage === 'hi-IN' ? 'bg-pitch-400/15 text-pitch-200' : 'text-slate-500 hover:text-slate-200')}>हिंदी / Hinglish</button>
          <button type="button" aria-pressed={voiceLanguage === 'en-IN'} onClick={() => setVoiceLanguage('en-IN')} className={'rounded-md px-2 py-1 text-xs ' + (voiceLanguage === 'en-IN' ? 'bg-pitch-400/15 text-pitch-200' : 'text-slate-500 hover:text-slate-200')}>English</button>
        </div>}
      </div>
      <div className="flex flex-wrap gap-2" aria-label="Example questions">
        {prompts.map(prompt => <button type="button" key={prompt} onClick={() => setQuestion(prompt)} className="rounded-full border border-white/10 px-3 py-1.5 text-xs text-slate-300 transition hover:border-pitch-400/40 hover:text-white">{prompt}</button>)}
      </div>
      <button type="submit" className="btn-primary" disabled={loading || !question.trim()}>{loading ? 'Checking match data…' : 'Ask the Match'}</button>
    </form>
    {error && <p role="alert" className="mt-3 text-sm text-amber-300">{error}</p>}
    {answer && <p role="status" className="mt-4 rounded-xl bg-night-900 p-4 text-sm text-slate-200">{answer}</p>}
  </section>;
}
