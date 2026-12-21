import { useEffect, useState } from 'react';
import { MessageCircle } from 'lucide-react';
import { deliverySocketUrl } from '../api/deliveries';

interface ChatMessage { id: string; username: string; content: string; createdAt: string }

export function ChatPanel({ matchId }: { matchId: string }) {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [connected, setConnected] = useState(false);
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
          if (Array.isArray(data)) setMessages(data as ChatMessage[]);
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
  return <section className="surface mt-6 p-5 sm:p-8" aria-label="Match chat">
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
    <p className="mt-4 text-xs text-slate-400">Posting is unavailable until accounts are connected.</p>
  </section>;
}
