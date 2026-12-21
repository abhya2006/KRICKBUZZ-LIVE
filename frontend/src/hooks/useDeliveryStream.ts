import { useEffect, useState } from 'react';
import { deliverySocketUrl, type Delivery } from '../api/deliveries';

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
    connect();
    return () => {
      active = false;
      if (timer !== undefined) window.clearTimeout(timer);
      socket?.close();
    };
  }, [matchId]);

  return { status, feed, latest: feed[0] };
}
