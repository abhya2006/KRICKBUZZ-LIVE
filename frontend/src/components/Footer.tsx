import { Link } from 'react-router-dom';
import { Logo } from './Logo';

export function Footer() {
  return (
    <footer className="mt-16 border-t border-white/5 bg-night-950/60">
      <div className="mx-auto flex max-w-7xl flex-col gap-8 px-4 py-10 sm:px-6 md:flex-row md:items-start md:justify-between lg:px-8">
        <div className="max-w-sm">
          <Logo />
          <p className="mt-4 text-sm leading-relaxed text-slate-400">
            A premium live cricket experience. Follow every ball, make your call, and feel every roar — from anywhere.
          </p>
        </div>

        <div className="grid grid-cols-2 gap-10 text-sm">
          <div>
            <h3 className="mb-3 text-xs font-bold uppercase tracking-widest text-slate-500">Explore</h3>
            <ul className="space-y-2 text-slate-300">
              <li>
                <Link to="/" className="transition hover:text-pitch-300">
                  Home
                </Link>
              </li>
              <li>
                <Link to="/match-centre" className="transition hover:text-pitch-300">
                  Match Centre
                </Link>
              </li>
            </ul>
          </div>
          <div>
            <h3 className="mb-3 text-xs font-bold uppercase tracking-widest text-slate-500">Account</h3>
            <ul className="space-y-2 text-slate-300">
              <li>
                <Link to="/login" className="transition hover:text-pitch-300">
                  Log in
                </Link>
              </li>
              <li>
                <Link to="/signup" className="transition hover:text-pitch-300">
                  Create account
                </Link>
              </li>
            </ul>
          </div>
        </div>
      </div>

      <div className="border-t border-white/5">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 py-5 text-xs text-slate-500 sm:flex-row sm:px-6 lg:px-8">
          <p>© {new Date().getFullYear()} KRICKBUZZ LIVE. All rights reserved.</p>
          <p>Phase 1 · Built with Spring Boot, PostgreSQL &amp; React</p>
        </div>
      </div>
    </footer>
  );
}
