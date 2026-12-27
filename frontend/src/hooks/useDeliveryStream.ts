import { useEffect, useState } from 'react';
import { deliverySocketUrl, getDeliverySnapshot, type Delivery } from '../api/deliveries';

export type ConnectionStatus = 'connecting' | 'connected' | 'reconnecting';

export function useDeliveryStream(matchId: string) {
  const [status, setStatus] = useState<ConnectionStatus>('connecting');
  const [feed, setFeed] = useState<Delivery[]>([]);

  useEffect(() => {
    let active = true;
    let cursor = 0;
    let delay = 1000;
    let socket: WebSocket | undefined;
    let timer: number | undefined;
    let controller: AbortController | undefined;
    let watchdog: number | undefined;
    setFeed([]);
    setStatus('connecting');

    const connect = () => {
      if (!active) return;
      const stream = new WebSocket(deliverySocketUrl(matchId, cursor));
      socket = stream;
      // A mobile network change can leave a silent, apparently open socket.
      const arm = () => {
        window.clearTimeout(watchdog);
        watchdog = window.setTimeout(() => {
          if (active && socket === stream) {
            socket = undefined;
            stream.close();
            setStatus('reconnecting');
            connect();
          }
        }, 30000);
      };
      arm();
      stream.onopen = () => { if (active && socket === stream) setStatus('connected'); };
      stream.onmessage = (event: MessageEvent<string>) => {
        if (!active || socket !== stream) return;
        try {
          const delivery = JSON.parse(event.data) as Delivery;
          if (!Number.isSafeInteger(delivery.sequence) || delivery.sequence < 1) throw new Error('Invalid sequence');
          if (delivery.sequence <= cursor) return;
          if (delivery.sequence !== cursor + 1) throw new Error('Sequence gap');
          cursor = delivery.sequence;
          arm();
          delay = 1000;
          if ((delivery.runs === 4 || delivery.runs === 6) &&
              document.visibilityState === 'visible' && typeof navigator.vibrate === 'function') {
            // Short pulse for four, two pulses for six. Browsers without haptics silently skip it.
            navigator.vibrate(delivery.runs === 6 ? [80, 45, 150] : 70);
          }
          setFeed((previous) => [delivery, ...previous].slice(0, 60));
        } catch {
          stream.close();
        }
      };
      stream.onerror = () => stream.close();
      stream.onclose = () => {
        if (!active || socket !== stream) return;
        window.clearTimeout(watchdog);
        socket = undefined;
        setStatus('reconnecting');
        timer = window.setTimeout(connect, delay + Math.random() * 250);
        delay = Math.min(delay * 2, 15000);
      };
    };
    const bootstrap = async () => {
      const request = new AbortController();
      controller = request;
      const timeout = window.setTimeout(() => request.abort(), 15000);
      try {
        const snapshot = await getDeliverySnapshot(matchId, request.signal);
        if (!active) return;
        const balls = snapshot.balls;
        cursor = balls[0]?.sequence ?? 0;
        setFeed(balls);
        connect();
      } catch {
        if (!active) return;
        setStatus('reconnecting');
        timer = window.setTimeout(() => void bootstrap(), delay);
        delay = Math.min(delay * 2, 15000);
      } finally {
        window.clearTimeout(timeout);
        controller = undefined;
      }
    };
    const resume = () => {
      if (controller) return;
      window.clearTimeout(timer);
      window.clearTimeout(watchdog);
      socket?.close();
      socket = undefined;
      if (cursor > 0) connect();
      else void bootstrap();
    };
    window.addEventListener('online', resume);
    void bootstrap();
    return () => {
      active = false;
      window.removeEventListener('online', resume);
      window.clearTimeout(watchdog);
      controller?.abort();
      if (timer !== undefined) window.clearTimeout(timer);
      socket?.close();
    };
  }, [matchId]);

  return { status, feed, latest: feed[0] };
}
