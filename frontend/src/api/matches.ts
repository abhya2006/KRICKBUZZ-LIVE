import { apiFetch } from './client';

export interface CricketMatch {
  id: string;
  title: string;
  homeTeam: string;
  awayTeam: string;
  venue: string | null;
  format: string;
  status: 'SCHEDULED' | 'LIVE' | 'COMPLETED' | 'ABANDONED' | 'CANCELLED';
  scheduledAt: string;
  startedAt: string | null;
  endedAt: string | null;
  tossDetails: string | null;
  resultSummary: string | null;
}

export const getMatches = (signal?: AbortSignal) => apiFetch<CricketMatch[]>('/matches', { signal });
export const getMatch = (id: string, signal?: AbortSignal) =>
  apiFetch<CricketMatch>(`/matches/${encodeURIComponent(id)}`, { signal });
