import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { LogIn, Menu, UserPlus, X } from 'lucide-react';
import { Logo } from './Logo';
import { ApiStatusBadge } from './ApiStatusBadge';

const NAV_LINKS = [
  { to: '/', label: 'Home', end: true },
  { to: '/match-centre', label: 'Match Centre', end: false },
];

export function Navbar() {
  const [open, setOpen] = useState(false);
  const location = useLocation();

  // Close the mobile menu whenever the route changes.
  useEffect(() => {
    setOpen(false);
  }, [location.pathname]);

  const linkClass = ({ isActive }: { isActive: boolean }) =>
    [
      'relative rounded-lg px-3 py-2 text-sm font-semibold transition',
      isActive ? 'text-pitch-300' : 'text-slate-300 hover:text-white',
    ].join(' ');

  return (
    <header className="sticky top-0 z-50 border-b border-white/5 bg-night-950/75 backdrop-blur-xl">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <Logo />

        {/* Desktop navigation */}
        <nav className="hidden items-center gap-1 md:flex" aria-label="Primary">
          {NAV_LINKS.map((link) => (
            <NavLink key={link.to} to={link.to} end={link.end} className={linkClass}>
              {({ isActive }) => (
                <>
                  {link.label}
                  {isActive && (
                    <span className="absolute inset-x-3 -bottom-[21px] h-0.5 rounded-full bg-pitch-400 shadow-[0_0_12px_rgba(52,211,153,0.9)]" />
                  )}
                </>
              )}
            </NavLink>
          ))}
        </nav>

        <div className="hidden items-center gap-3 md:flex">
          <ApiStatusBadge />
          <Link to="/login" className="btn-ghost !px-4 !py-2">
            <LogIn className="h-4 w-4" />
            Log in
          </Link>
          <Link to="/signup" className="btn-primary !px-4 !py-2">
            <UserPlus className="h-4 w-4" />
            Sign up
          </Link>
        </div>

        {/* Mobile menu toggle */}
        <button
          type="button"
          className="grid h-10 w-10 place-items-center rounded-xl border border-white/10 bg-white/5 text-slate-100 transition hover:bg-white/10 md:hidden"
          aria-label={open ? 'Close menu' : 'Open menu'}
          aria-expanded={open}
          aria-controls="mobile-menu"
          onClick={() => setOpen((v) => !v)}
        >
          {open ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </div>

      {/* Mobile navigation */}
      {open && (
        <div id="mobile-menu" className="border-t border-white/5 bg-night-950/95 px-4 pb-5 pt-3 md:hidden">
          <nav className="flex flex-col gap-1" aria-label="Mobile">
            {NAV_LINKS.map((link) => (
              <NavLink
                key={link.to}
                to={link.to}
                end={link.end}
                className={({ isActive }) =>
                  `rounded-xl px-4 py-3 text-sm font-semibold transition ${
                    isActive ? 'bg-pitch-400/10 text-pitch-300' : 'text-slate-200 hover:bg-white/5'
                  }`
                }
              >
                {link.label}
              </NavLink>
            ))}
          </nav>
          <div className="mt-4 flex items-center justify-between gap-3">
            <ApiStatusBadge />
            <div className="flex gap-2">
              <Link to="/login" className="btn-ghost !px-4 !py-2">
                Log in
              </Link>
              <Link to="/signup" className="btn-primary !px-4 !py-2">
                Sign up
              </Link>
            </div>
          </div>
        </div>
      )}
    </header>
  );
}
