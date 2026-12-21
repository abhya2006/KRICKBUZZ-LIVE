import { apiFetch } from './client';

export interface LeaderboardEntry {
  rank: number;
  userId: string;
  name: string;
  points: number;
  correctPredictions: number;
}

export interface Over { cycle: number; innings: number; over: number }
export interface PredictionWindow {
  currentLocked: Over | null;
  upcoming: Over;
  estimatedCloseAt: string | null;
}

export const getLeaderboard = (id: string, signal: AbortSignal) =>
  apiFetch<LeaderboardEntry[]>(`/matches/${encodeURIComponent(id)}/leaderboard`, { signal });
export const getPredictionWindow = (id: string, signal: AbortSignal) =>
  apiFetch<PredictionWindow>(`/matches/${encodeURIComponent(id)}/prediction-window`, { signal });
