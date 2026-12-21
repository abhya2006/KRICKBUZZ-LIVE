import { apiFetch } from './client';

export interface Scorecard {
  cycle: number;
  sequence: number;
  innings: InningsScorecard[];
  onField: { innings: number; striker: string; nonStriker: string; bowler: string } | null;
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
}
export const getScorecard = (id: string, signal: AbortSignal) =>
  apiFetch<Scorecard>(`/matches/${encodeURIComponent(id)}/scorecard`, { signal });
