import { useEffect, useState } from 'react';
import { getHealth } from '../api/health';

export type ApiStatus = 'checking' | 'online' | 'offline';

/** Polls GET /api/health so the UI can show whether Spring Boot is reachable. */
export function useApiHealth(intervalMs = 15000): ApiStatus {
  const [status, setStatus] = useState<ApiStatus>('checking');

  useEffect(() => {
    let cancelled = false;
    let timer: number | undefined;

    const check = async () => {
      const controller = new AbortController();
      const timeout = window.setTimeout(() => controller.abort(), 4000);
      try {
        const res = await getHealth(controller.signal);
        if (!cancelled) setStatus(res.status === 'ok' ? 'online' : 'offline');
      } catch {
        if (!cancelled) setStatus('offline');
      } finally {
        window.clearTimeout(timeout);
      }
    };

    void check();
    timer = window.setInterval(() => void check(), intervalMs);

    return () => {
      cancelled = true;
      if (timer) window.clearInterval(timer);
    };
  }, [intervalMs]);

  return status;
}
