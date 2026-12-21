import { apiFetch } from './client';

export const getDeliverySnapshot = (matchId: string, signal: AbortSignal) =>
  apiFetch<{ balls: Delivery[] }>(`/matches/${encodeURIComponent(matchId)}/snapshot`, { signal });

export interface Delivery {
  sequence: number;
  matchId: string;
  cycle: number;
  innings: number;
  overNumber: number;
  ballNumber: number;
  legal: boolean;
  runs: number;
  extras: number;
  extraType: 'WIDE' | 'NO_BALL' | 'BYE' | 'LEG_BYE' | null;
  wicket: boolean;
  dismissalType: string | null;
  batsmanName: string;
  bowlerName: string;
  commentary: string;
  inningsRuns: number;
  inningsWickets: number;
  legalBalls: number;
  overs: string;
  runRate: number;
  target: number | null;
  createdAt: string;
}

export function deliverySocketUrl(matchId: string, since: number): string {
  const defaultUrl = import.meta.env.PROD ? 'wss://krickbuzz-api.onrender.com/ws' : '/ws';
  const url = new URL(import.meta.env.VITE_WS_URL || defaultUrl, window.location.href);
  url.protocol = url.protocol === 'https:' || url.protocol === 'wss:' ? 'wss:' : 'ws:';
  url.searchParams.set('matchId', matchId);
  url.searchParams.set('since', String(since));
  return url.toString();
}

