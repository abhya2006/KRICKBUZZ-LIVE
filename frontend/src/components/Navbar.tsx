import { useEffect, useState } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import { Menu, X, Sun, Moon } from 'lucide-react';
import { Logo } from './Logo';
import { useTheme } from '../hooks/useTheme';
import { useAuth } from '../auth/AuthContext';
import { useNavigate } from 'react-router-dom';
import { PwaControls } from './PwaControls';

export function Navbar() {
  const [open, setOpen] = useState(false);
  const location = useLocation();
  const { theme, toggle } = useTheme();
  const { user, signOut } = useAuth();
  const navigate = useNavigate();
  useEffect(() => { setOpen(false); }, [location.pathname]);
  const links = [{ to: '/', label: 'Home', end: true }, { to: '/match-centre', label: 'Match Centre', end: false }];
  const nav = <>{links.map(link => <NavLink key={link.to} to={link.to} end={link.end}
    className={({ isActive }) => 'rounded-lg px-4 py-2 text-sm font-semibold transition ' + (isActive ? 'bg-pitch-400/10 text-pitch-300' : 'text-slate-300 hover:bg-white/5 hover:text-white')}>
    {link.label}
  </NavLink>)}</>;
  return <header className="sticky top-0 z-50 border-b border-white/10 bg-night-950/90 backdrop-blur-xl">
    <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
      <Logo />
      <nav className="hidden items-center gap-2 md:flex" aria-label="Primary">{nav}</nav>
      <div className="flex items-center gap-2">
      <PwaControls />
      {user ? <>
        {user.role === 'ADMIN' && <NavLink to="/admin" className="hidden rounded-lg px-3 py-2 text-sm font-semibold text-flood-gold hover:bg-white/5 sm:inline">Admin</NavLink>}
        <span className="hidden max-w-28 truncate text-xs text-slate-300 sm:block">{user.name}</span>
        <button type="button" onClick={() => { signOut(); navigate('/'); }} className="btn-ghost hidden !px-3 !py-2 text-xs sm:inline-flex">Log out</button>
      </> : <>
        <NavLink to="/login" className="hidden rounded-lg px-3 py-2 text-xs font-semibold text-slate-200 transition hover:bg-white/5 hover:text-white sm:inline-flex">Log in</NavLink>
        <NavLink to="/signup" className="btn-primary hidden !px-3 !py-2 text-xs sm:inline-flex">Create account</NavLink>
      </>}
      <button type="button" onClick={toggle} className="theme-toggle" aria-label={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'} title={theme === 'dark' ? 'Light mode' : 'Dark mode'}>
        {theme === 'dark' ? <Sun size={19} /> : <Moon size={19} />}
      </button>
      <button type="button" className="grid h-11 w-11 place-items-center rounded-xl border border-white/10 text-white md:hidden"
        onClick={() => setOpen(!open)} aria-label={open ? 'Close menu' : 'Open menu'} aria-expanded={open}>
        {open ? <X size={20} /> : <Menu size={20} />}
      </button>
      </div>
    </div>
    {open && <nav className="flex flex-col gap-1 border-t border-white/10 px-4 py-3 md:hidden" aria-label="Mobile">{nav}{!user && <><NavLink to="/login" className="rounded-lg px-4 py-2 text-sm font-semibold text-slate-200">Log in to your account</NavLink><NavLink to="/signup" className="rounded-lg px-4 py-2 text-sm font-semibold text-pitch-300">Create a fan account</NavLink></>}{user?.role === 'ADMIN' && <NavLink to="/admin" className="rounded-lg px-4 py-2 text-sm font-semibold text-flood-gold">Admin panel</NavLink>}{user && <button type="button" onClick={() => { signOut(); navigate('/'); }} className="rounded-lg px-4 py-2 text-left text-sm font-semibold text-slate-300">Log out · {user.name}</button>}</nav>}
  </header>;
}
