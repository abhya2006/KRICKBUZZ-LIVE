import { useApiHealth, type ApiStatus } from '../hooks/useApiHealth';

const COPY: Record<ApiStatus, { label: string; dot: string; text: string; ring: string }> = {
  checking: {
    label: 'Connecting',
    dot: 'bg-flood-gold animate-pulse',
    text: 'text-amber-200/90',
    ring: 'border-amber-300/25 bg-amber-300/10',
  },
  online: {
    label: 'API Online',
    dot: 'bg-pitch-400 animate-pulse-live',
    text: 'text-pitch-200',
    ring: 'border-pitch-400/30 bg-pitch-400/10',
  },
  offline: {
    label: 'API Offline',
    dot: 'bg-ball-red',
    text: 'text-red-200',
    ring: 'border-red-400/30 bg-red-400/10',
  },
};

/** Small pill that reflects GET /api/health so you can see the backend connection at a glance. */
export function ApiStatusBadge({ className = '' }: { className?: string }) {
  const status = useApiHealth();
  const copy = COPY[status];

  return (
    <span
      className={`chip ${copy.ring} ${copy.text} ${className}`}
      title="Backend status from GET /api/health"
      role="status"
      aria-live="polite"
    >
      <span className={`relative flex h-2 w-2`}>
        <span className={`h-2 w-2 rounded-full ${copy.dot}`} />
      </span>
      {copy.label}
    </span>
  );
}
