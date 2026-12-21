import { apiFetch } from './client';

export interface CommentaryLine {
  sequence: number;
  status: 'PENDING' | 'PROCESSING' | 'DONE' | 'FAILED' | 'UNAVAILABLE';
  commentary: string | null;
}

export const getCommentary = (id: string, signal: AbortSignal) =>
  apiFetch<CommentaryLine[]>(`/matches/${encodeURIComponent(id)}/commentary`, { signal });

export const askMatch = (id: string, question: string) =>
  apiFetch<{ answer: string }>(`/matches/${encodeURIComponent(id)}/ask`, { method: 'POST', body: { question } });
