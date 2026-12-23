import { apiFetch } from './client';

export interface CommentaryLine {
  sequence: number;
  status: 'PENDING' | 'PROCESSING' | 'DONE' | 'FALLBACK' | 'FAILED' | 'UNAVAILABLE';
  commentary: string | null;
}

export const getCommentary = (id: string, signal: AbortSignal) =>
  apiFetch<CommentaryLine[]>(`/matches/${encodeURIComponent(id)}/commentary`, { signal });

export const askMatch = (id: string, question: string) =>
  apiFetch<{ answer: string }>(`/matches/${encodeURIComponent(id)}/ask`, { method: 'POST', body: { question } });

export interface AiProviderStatus {
  provider: string;
  model: string;
  configured: boolean;
  lastAttemptAt: string | null;
  lastSuccessAt: string | null;
  lastFailure: string | null;
  retryAfterSeconds: string | null;
  requestsRemaining: string | null;
  tokensRemaining: string | null;
  requestsReset: string | null;
  tokensReset: string | null;
  rateLimitedUntil: string | null;
}

export const getAiProviderStatus = (signal?: AbortSignal) =>
  apiFetch<AiProviderStatus>('/ai/status', { signal });

export interface InningsSummary { cycle: number; innings: number; status: 'PENDING' | 'PROCESSING' | 'DONE' | 'UNAVAILABLE' | 'FAILED'; highlights: string[] }
export const getInningsSummaries = (id: string, signal: AbortSignal) =>
  apiFetch<InningsSummary[]>(`/matches/${encodeURIComponent(id)}/innings-summaries`, { signal });
