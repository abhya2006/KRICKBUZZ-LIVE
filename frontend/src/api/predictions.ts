import { ApiError, apiFetch } from './client';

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

export async function getLeaderboard(id: string, signal: AbortSignal): Promise<LeaderboardEntry[]> {
  const result = await apiFetch<LeaderboardEntry[]>(`/matches/${encodeURIComponent(id)}/leaderboard`, { signal });
  if (!Array.isArray(result) || !result.every(entry =>
    entry && typeof entry.userId === 'string' && typeof entry.name === 'string'
    && Number.isInteger(entry.rank) && Number.isInteger(entry.points) && Number.isInteger(entry.correctPredictions)
  )) {
    throw new ApiError(502, 'Leaderboard data could not be loaded.');
  }
  return result;
}
export const getPredictionWindow = (id: string, signal: AbortSignal) =>
  apiFetch<PredictionWindow>(`/matches/${encodeURIComponent(id)}/prediction-window`, { signal });
export const submitPrediction = (id: string, prediction: Pick<Over, 'innings' | 'over'> & { bucket: '0-5' | '6-10' | '11+' }) =>
  apiFetch<{ id: string; innings: number; over: number; bucket: string; locksAt: string }>(
    `/matches/${encodeURIComponent(id)}/predictions`, { method: 'POST', body: prediction });
