import { apiFetch } from './client';

export interface Scorecard {
  cycle: number;
  sequence: number;
  innings: InningsScorecard[];
  onField: { innings: number; striker: string; nonStriker: string; bowler: string } | null;
}
export interface PlayerProfile {
  name: string; side: string; photoUrl: string | null;
  careerMatches: number | null; careerRuns: number | null; careerWickets: number | null; careerCatches: number | null;
  currentRuns: number; currentBalls: number; currentBowlingWickets: number; currentBowlingRuns: number; currentCatches: number;
}
export interface InningsScorecard {
  number: number;
  runs: number;
  wickets: number;
  legalBalls: number;
  overs: string;
  runRate: number;
  target: number | null;
  requiredRate: number | null;
  extras: Record<string, number>;
  batters: { name: string; runs: number; balls: number; fours: number; sixes: number; dismissal: string | null }[];
  bowlers: { name: string; legalBalls: number; overs: string; runs: number; wickets: number; economy: number }[];
  overSummary: { number: number; runs: number; wickets: number; legalBalls: number; cumulativeRuns: number }[];
  runMix: { fours: number; sixes: number; otherBatRuns: number; extras: number };
}
export const getScorecard = (id: string, signal: AbortSignal) =>
  apiFetch<Scorecard>(`/matches/${encodeURIComponent(id)}/scorecard`, { signal });
export const getPlayerProfile = (id: string, name: string, signal?: AbortSignal) =>
  apiFetch<PlayerProfile>(`/matches/${encodeURIComponent(id)}/players/profile?name=${encodeURIComponent(name)}`, { signal });
