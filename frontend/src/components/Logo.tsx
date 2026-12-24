import { Link } from 'react-router-dom';

interface LogoProps {
  /** Hide the wordmark and show only the ball mark (e.g. on very small screens). */
  compact?: boolean;
  className?: string;
}

/** KRICKBUZZ brand mark: a floodlit cricket ball with seam stitching. */
export function Logo({ compact = false, className = '' }: LogoProps) {
  return (
    <Link to="/" className={`group inline-flex items-center gap-2.5 ${className}`} aria-label="KRICKBUZZ LIVE — home">
      <span className="relative grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-gradient-to-br from-pitch-300 to-pitch-600 shadow-[0_0_24px_-4px_rgba(16,185,129,0.75)] transition group-hover:scale-105">
        <svg viewBox="0 0 32 32" className="h-6 w-6" aria-hidden="true">
          <circle cx="16" cy="16" r="11" fill="#030816" />
          <path
            d="M9.5 8.5c4 3.2 4 11.8 0 15M22.5 8.5c-4 3.2-4 11.8 0 15"
            fill="none"
            stroke="#34d399"
            strokeWidth="1.8"
            strokeLinecap="round"
          />
          <path
            d="M12.4 10.5v11M15.2 9.6v12.8M18.8 9.6v12.8M21.6 10.5v11"
            fill="none"
            stroke="#6ee7b7"
            strokeWidth="0.9"
            strokeLinecap="round"
            strokeDasharray="1.2 1.6"
          />
        </svg>
        <span className="absolute -right-0.5 -top-0.5 h-2.5 w-2.5 rounded-full bg-ball-red ring-2 ring-night-900 animate-pulse-live" />
      </span>

      {!compact && (
        <span className="flex flex-col leading-none max-[360px]:hidden">
          <span className="font-display text-[22px] font-extrabold uppercase tracking-wide text-white">
            Krick<span className="text-pitch-400">buzz</span>
          </span>
          <span className="mt-0.5 text-[10px] font-bold uppercase tracking-[0.32em] text-pitch-300/80">Live</span>
        </span>
      )}
    </Link>
  );
}
