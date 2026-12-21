import { useEffect, useState } from 'react';
import { Radio, Video } from 'lucide-react';
import { apiFetch } from '../api/client';

export function LiveBroadcast({ matchId }: { matchId: string }) {
  const [videoId, setVideoId] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    const refresh = async () => {
      try {
        const data = await apiFetch<{ videoId: string | null }>('/matches/' + encodeURIComponent(matchId) + '/broadcast', { signal: controller.signal });
        setVideoId(data.videoId && /^[A-Za-z0-9_-]{11}$/.test(data.videoId) ? data.videoId : null);
        setFailed(false);
      } catch { if (!controller.signal.aborted) setFailed(true); }
    };
    void refresh();
    const timer = window.setInterval(() => void refresh(), 30000);
    return () => { controller.abort(); window.clearInterval(timer); };
  }, [matchId]);

  return <section className="surface overflow-hidden" aria-label="Match broadcast">
    <div className="flex items-center gap-3 p-5">
      <Radio className="text-pitch-400" size={22} />
      <div><p className="panel-kicker">BROADCAST</p><h2 className="font-display text-xl font-bold uppercase text-white">Live video</h2></div>
    </div>
    {videoId ? <div className="aspect-video bg-black">
      <iframe className="h-full w-full" src={'https://www.youtube.com/embed/' + videoId}
        title="Match live broadcast" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
        allowFullScreen />
    </div> : <div className="flex items-center gap-3 border-t border-white/10 px-5 py-4 text-sm text-slate-400">
      <Video size={20} /> {failed ? 'Broadcast information is temporarily unavailable.' : 'No video broadcast is connected yet.'}
    </div>}
    <p className="px-5 py-3 text-xs text-slate-400">The demo scoreboard uses simulated deliveries and may differ from the video.</p>
  </section>;
}
