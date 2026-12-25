import { memo, useEffect, useState, type FormEvent } from 'react';
import { MessageCircle } from 'lucide-react';
import { deliverySocketUrl } from '../api/deliveries';
import { apiFetch } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Link } from 'react-router-dom';

interface ChatMessage { id: string; username: string; content: string; createdAt: string }
const chronological = (items: ChatMessage[]) => [...items].sort((a, b) =>
  Date.parse(a.createdAt) - Date.parse(b.createdAt) || a.id.localeCompare(b.id));
const mergeMessages = (current: ChatMessage[], incoming: unknown): ChatMessage[] => {
  const batch = Array.isArray(incoming) ? incoming : [incoming];
  const valid = batch.filter((item): item is ChatMessage => !!item && typeof item === 'object'
    && typeof (item as ChatMessage).id === 'string' && typeof (item as ChatMessage).content === 'string'
    && typeof (item as ChatMessage).createdAt === 'string');
  const byId = new Map(current.map(message => [message.id, message]));
  valid.forEach(message => byId.set(message.id, message));
  return chronological([...byId.values()]).slice(-50);
};

export const ChatPanel = memo(function ChatPanel({ matchId }: { matchId: string }) {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [connected, setConnected] = useState(false);
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const { user } = useAuth();
  useEffect(() => {
    let active = true;
    let socket: WebSocket | undefined;
    let timer: number | undefined;
    let delay = 1000;
    setMessages([]);
    setConnected(false);
    const connect = () => {
      if (!active) return;
      const url = new URL(deliverySocketUrl(matchId, 0));
      url.pathname = `${url.pathname.replace(/\/$/, '')}/chat`;
      url.searchParams.delete('since');
      socket = new WebSocket(url);
      socket.onopen = () => { if (active) { setConnected(true); delay = 1000; } };
      socket.onmessage = (event: MessageEvent<string>) => {
        if (!active) return;
        try {
          const data: unknown = JSON.parse(event.data);
          setMessages(current => mergeMessages(current, data));
        } catch { socket?.close(); }
      };
      socket.onerror = () => socket?.close();
      socket.onclose = () => {
        if (!active) return;
        setConnected(false);
        timer = window.setTimeout(connect, delay + Math.random() * 250);
        delay = Math.min(delay * 2, 15000);
      };
    };
    connect();
    return () => { active = false; if (timer !== undefined) window.clearTimeout(timer); socket?.close(); };
  }, [matchId]);
  const send = async (event: FormEvent) => {
    event.preventDefault();
    const content = text.trim();
    if (!content || sending) return;
    setSending(true); setError('');
    try {
      const saved = await apiFetch<ChatMessage>(`/matches/${encodeURIComponent(matchId)}/chat`, { method: 'POST', body: { text: content } });
      setMessages(current => mergeMessages(current, saved));
      setText('');
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Message could not be sent.'); }
    finally { setSending(false); }
  };
  return <section className="surface mt-6 min-w-0 p-4 sm:p-8" aria-label="Match chat">
    <div className="flex items-center justify-between gap-3">
      <h2 className="font-display flex items-center gap-2 text-2xl font-bold uppercase text-white"><MessageCircle size={20} className="text-pitch-400" /> Fan chat</h2>
      <span role="status" className="text-xs text-slate-400">{connected ? 'Connected' : 'Reconnecting'}</span>
    </div>
    {messages.length === 0 ? <p className="mt-4 text-sm text-slate-400">No messages yet.</p> :
      <ol className="mt-4 max-h-80 space-y-3 overflow-y-auto">
        {messages.map((message) => <li key={message.id} className="rounded-xl bg-night-900 p-3">
          <p className="text-xs font-semibold text-pitch-300">{message.username} · {new Date(message.createdAt).toLocaleTimeString()}</p>
          <p className="mt-1 break-words text-sm text-slate-200">{message.content}</p>
        </li>)}
      </ol>}
    {user ? <form className="mt-4 space-y-2" onSubmit={send}>
      <label className="field-label" htmlFor="match-chat-message">Message the fans</label>
      <textarea id="match-chat-message" className="input min-h-20 resize-y" maxLength={300} value={text} onChange={event => setText(event.target.value)} placeholder="Keep it kind and cricket-focused…" />
      <div className="flex flex-wrap items-center justify-between gap-3"><span className="text-xs text-slate-500">{text.length}/300 · 5 messages per 10 seconds</span>
        <button className="btn-primary min-h-11 !px-4 !py-2" type="submit" disabled={sending || !text.trim()}>{sending ? 'Checking…' : 'Send message'}</button></div>
      {error && <p role="alert" className="text-sm text-amber-300">{error}</p>}
    </form> : <p className="mt-4 text-sm text-slate-400"><Link to="/login" className="font-semibold text-pitch-300 underline">Log in</Link> to join the chat.</p>}
  </section>;
});
