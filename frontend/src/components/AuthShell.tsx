import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { CircleDot, MessageCircle, ShieldCheck, Target } from 'lucide-react';
import { Logo } from './Logo';

interface AuthShellProps {
  title: string;
  subtitle: string;
  children: ReactNode;
  /** Footer line under the form, e.g. "New to Krickbuzz? Create an account". */
  footer: ReactNode;
}

const HIGHLIGHTS = [
  { icon: CircleDot, text: 'Ball-by-ball match centre' },
  { icon: Target, text: 'Fan predictions & points' },
  { icon: MessageCircle, text: 'Live match-day fan chat' },
  { icon: ShieldCheck, text: 'One account across every device' },
];

/** Split-screen layout shared by the Login and Signup pages. */
export function AuthShell({ title, subtitle, children, footer }: AuthShellProps) {
  return (
    <section className="relative overflow-hidden">
      <div className="pointer-events-none absolute inset-0 pitch-grid" aria-hidden="true" />
      <div
        className="pointer-events-none absolute -top-24 left-1/2 h-96 w-96 -translate-x-1/2 rounded-full bg-pitch-500/20 blur-[110px]"
        aria-hidden="true"
      />

      <div className="relative mx-auto grid max-w-6xl gap-8 px-4 py-10 sm:px-6 lg:grid-cols-[1fr_1fr] lg:items-stretch lg:gap-10 lg:px-8 lg:py-16">
        {/* Brand panel */}
        <aside className="surface relative hidden overflow-hidden p-10 lg:flex lg:flex-col lg:justify-between">
          <div
            className="pointer-events-none absolute -right-16 -top-16 h-64 w-64 rounded-full bg-pitch-500/20 blur-3xl"
            aria-hidden="true"
          />
          <Logo />

          <div className="relative">
            <p className="font-display text-5xl font-extrabold uppercase leading-[0.95] text-white">
              Your seat in the
              <br />
              <span className="text-gradient-pitch">loudest stand.</span>
            </p>
            <p className="mt-5 max-w-sm text-sm leading-relaxed text-slate-300">
              Krickbuzz Live brings the stadium atmosphere to your screen — follow the action, back your calls and talk
              cricket with fans in real time.
            </p>
          </div>

          <ul className="relative space-y-3">
            {HIGHLIGHTS.map(({ icon: Icon, text }) => (
              <li key={text} className="flex items-center gap-3 text-sm text-slate-200">
                <span className="grid h-8 w-8 place-items-center rounded-lg bg-pitch-400/10 text-pitch-300">
                  <Icon className="h-4 w-4" />
                </span>
                {text}
              </li>
            ))}
          </ul>
        </aside>

        {/* Form panel */}
        <div className="surface flex flex-col justify-center p-6 sm:p-10">
          <div className="lg:hidden">
            <Logo />
          </div>

          <h1 className="font-display mt-6 text-4xl font-extrabold uppercase text-white lg:mt-0">{title}</h1>
          <p className="mt-2 text-sm text-slate-400">{subtitle}</p>

          <div className="mt-8">{children}</div>

          <div className="mt-6 text-center text-sm text-slate-400">{footer}</div>
        </div>
      </div>
    </section>
  );
}

/** Small inline link used inside AuthShell footers. */
export function AuthLink({ to, children }: { to: string; children: ReactNode }) {
  return (
    <Link to={to} className="font-semibold text-pitch-300 transition hover:text-pitch-200">
      {children}
    </Link>
  );
}
