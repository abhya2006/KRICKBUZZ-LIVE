import { useEffect, useState } from 'react';
import { getMatch, getMatches, type CricketMatch } from '../api/matches';
import { ApiError } from '../api/client';

export function useMatchData(id?: string) {
  const [data, setData] = useState<CricketMatch | CricketMatch[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setData(null);
    setError(null);
    const request = id === undefined ? getMatches(controller.signal) : getMatch(id, controller.signal);
    request.then(setData).catch((reason: unknown) => {
      if (!controller.signal.aborted) {
        setError(reason instanceof ApiError && reason.status === 404
          ? 'Match not found.' : 'Could not load matches. Check the API connection and try again.');
      }
    });
    return () => controller.abort();
  }, [id, attempt]);

  return { data, error, retry: () => setAttempt((value) => value + 1) };
}
