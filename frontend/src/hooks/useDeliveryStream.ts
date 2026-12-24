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
    const controller = new AbortController();
    setFeed([]);
    setStatus('connecting');

    const connect = () => {
      if (!active) return;
      socket = new WebSocket(deliverySocketUrl(matchId, cursor));
      socket.onopen = () => { if (active) setStatus('connected'); };
      socket.onmessage = (event: MessageEvent<string>) => {
        if (!active) return;
        try {
          const delivery = JSON.parse(event.data) as Delivery;
          if (!Number.isSafeInteger(delivery.sequence) || delivery.sequence < 1) throw new Error('Invalid sequence');
          if (delivery.sequence <= cursor) return;
          if (delivery.sequence !== cursor + 1) throw new Error('Sequence gap');
          cursor = delivery.sequence;
          delay = 1000;
          if ((delivery.runs === 4 || delivery.runs === 6) &&
              document.visibilityState === 'visible' && typeof navigator.vibrate === 'function') {
            // Short pulse for four, two pulses for six. Browsers without haptics silently skip it.
            navigator.vibrate(delivery.runs === 6 ? [80, 45, 150] : 70);
          }
          setFeed((previous) => [delivery, ...previous].slice(0, 60));
        } catch {
          socket?.close();
        }
      };
      socket.onerror = () => socket?.close();
      socket.onclose = () => {
        if (!active) return;
        setStatus('reconnecting');
        timer = window.setTimeout(connect, delay + Math.random() * 250);
        delay = Math.min(delay * 2, 15000);
      };
    };
    const bootstrap = async () => {
      try {
        const snapshot = await getDeliverySnapshot(matchId, controller.signal);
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
      }
    };
    void bootstrap();
    return () => {
      active = false;
      controller.abort();
      if (timer !== undefined) window.clearTimeout(timer);
      socket?.close();
    };
  }, [matchId]);

  return { status, feed, latest: feed[0] };
}
