import { Link } from 'react-router-dom';

export function Footer() {
  return <footer className="mt-12 border-t border-white/10">
    <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-5 text-xs text-slate-400 sm:px-6 lg:px-8">
      <p>© {new Date().getFullYear()} KRICKBUZZ LIVE</p>
      <Link to="/match-centre" className="hover:text-pitch-300">Match Centre</Link>
    </div>
  </footer>;
}
