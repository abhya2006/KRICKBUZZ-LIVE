import { useEffect, useState } from 'react';
import { getMatch, getMatches, type CricketMatch } from '../api/matches';
import { ApiError } from '../api/client';

export function useMatchData(id?: string) {
  const [data, setData] = useState<CricketMatch | CricketMatch[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let stopped = false;
    let pending: AbortController | undefined;
    let timer: number | undefined;
    let delay = 2000;
    setData(null);
    setError(null);
    const load = async () => {
      if (stopped || pending) return;
      window.clearTimeout(timer);
      const controller = new AbortController();
      pending = controller;
      const timeout = window.setTimeout(() => controller.abort(), 15000);
      try {
        const result = await (id === undefined ? getMatches(controller.signal) : getMatch(id, controller.signal));
        if (!stopped) {
          setData(result);
          setError(null);
          window.removeEventListener('online', load);
        }
      } catch (reason) {
        if (stopped) return;
        if (reason instanceof ApiError && reason.status < 500 && ![408, 429].includes(reason.status)) {
          setError(reason.status === 404 ? 'Match not found.' : reason.message);
          window.removeEventListener('online', load);
          return;
        }
        setError(navigator.onLine ? 'Connecting to the match. Retrying automatically…' : 'Offline. Waiting for your connection…');
        if (reason instanceof ApiError && reason.status === 429) delay = 30000;
        timer = window.setTimeout(load, delay + Math.random() * 500);
        delay = Math.min(30000, delay * 2);
      } finally {
        window.clearTimeout(timeout);
        pending = undefined;
      }
    };
    window.addEventListener('online', load);
    void load();
    return () => {
      stopped = true;
      window.removeEventListener('online', load);
      window.clearTimeout(timer);
      pending?.abort();
    };
  }, [id, attempt]);

  return { data, error, retry: () => setAttempt((value) => value + 1) };
}
