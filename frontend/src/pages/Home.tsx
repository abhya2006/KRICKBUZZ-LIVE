import { Link } from 'react-router-dom';
import {
  Activity,
  ArrowRight,
  CalendarDays,
  CheckCircle2,
  CircleDot,
  Database,
  MessageCircle,
  Radio,
  ShieldCheck,
  Sparkles,
  Target,
  Trophy,
  UserPlus,
  WifiOff,
  Zap,
} from 'lucide-react';
import { useApiHealth } from '../hooks/useApiHealth';
import { StadiumIllustration } from '../components/StadiumIllustration';

const FEATURES = [
  {
    icon: CircleDot,
    title: 'Ball-by-Ball Centre',
    text: 'Every delivery, over and wicket in one broadcast-grade view built for the big moments.',
  },
  {
    icon: Target,
    title: 'Fan Predictions',
    text: 'Call the winner, the next ball or the top scorer and climb the leaderboard when you are right.',
  },
  {
    icon: MessageCircle,
    title: 'Live Fan Chat',
    text: 'A roaring match-day room where fans react to every six, every wicket, every thriller.',
  },
  {
    icon: CalendarDays,
    title: 'Match Centre',
    text: 'Live, upcoming and completed fixtures at a glance — never miss a toss or a final over.',
  },
];

const PHASE_ONE = [
  { icon: Database, label: 'PostgreSQL schema + Flyway migrations', detail: 'users, matches, balls, predictions, chat_messages' },
  { icon: ShieldCheck, label: 'JPA entities & repositories', detail: 'Typed data access ready for Phase 2 features' },
  { icon: Activity, label: 'GET /api/health', detail: 'Returns {"status":"ok"} — verified live on this page' },
  { icon: Sparkles, label: 'Premium React dashboard shell', detail: 'Home, Login, Signup and Match Centre pages' },
];

export function Home() {
  const apiStatus = useApiHealth();

  return (
    <>
      {/* ───────────────────────── Hero ───────────────────────── */}
      <section className="relative overflow-hidden">
        <div className="pointer-events-none absolute inset-0 pitch-grid" aria-hidden="true" />
        <div
          className="pointer-events-none absolute -top-32 right-[-10%] h-[480px] w-[480px] rounded-full bg-pitch-500/20 blur-[120px]"
          aria-hidden="true"
        />
        <div
          className="pointer-events-none absolute bottom-[-20%] left-[-10%] h-[420px] w-[420px] rounded-full bg-blue-600/20 blur-[120px]"
          aria-hidden="true"
        />

        <div className="relative mx-auto grid max-w-7xl items-center gap-12 px-4 pb-16 pt-12 sm:px-6 lg:grid-cols-[1.1fr_0.9fr] lg:gap-10 lg:px-8 lg:pb-24 lg:pt-20">
          <div className="animate-rise">
            <span className="chip border-pitch-400/30 bg-pitch-400/10 text-pitch-200">
              <span className="relative flex h-2 w-2">
                <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-pitch-400 opacity-70" />
                <span className="relative inline-flex h-2 w-2 rounded-full bg-pitch-400" />
              </span>
              Live cricket, reimagined
            </span>

            <h1 className="font-display mt-6 text-5xl font-extrabold uppercase leading-[0.95] text-white sm:text-6xl lg:text-7xl">
              Every ball.
              <br />
              Every roar.
              <br />
              <span className="text-gradient-pitch">Live on Krickbuzz.</span>
            </h1>

            <p className="mt-6 max-w-xl text-base leading-relaxed text-slate-300 sm:text-lg">
              A premium second-screen experience for cricket fans — ball-by-ball action, fan predictions and a live
              match-day chat, wrapped in a stadium-night interface.
            </p>

            <div className="mt-8 flex flex-col gap-3 sm:flex-row sm:items-center">
              <Link to="/match-centre" className="btn-primary !px-6 !py-3.5 !text-base">
                <Radio className="h-5 w-5" />
                Enter Match Centre
                <ArrowRight className="h-4 w-4" />
              </Link>
              <Link to="/signup" className="btn-ghost !px-6 !py-3.5 !text-base">
                <UserPlus className="h-5 w-5" />
                Create free account
              </Link>
            </div>

            {/* Live backend status — real result from GET /api/health */}
            <div className="mt-8 inline-flex flex-wrap items-center gap-x-3 gap-y-1 rounded-2xl border border-white/10 bg-night-800/60 px-4 py-3 text-sm">
              {apiStatus === 'online' && (
                <>
                  <CheckCircle2 className="h-5 w-5 text-pitch-400" />
                  <span className="text-slate-200">
                    Backend connected · <code className="rounded bg-black/30 px-1.5 py-0.5 text-pitch-300">GET /api/health</code>{' '}
                    returned <code className="rounded bg-black/30 px-1.5 py-0.5 text-pitch-300">{'{'}&quot;status&quot;:&quot;ok&quot;{'}'}</code>
                  </span>
                </>
              )}
              {apiStatus === 'checking' && (
                <>
                  <Zap className="h-5 w-5 animate-pulse text-flood-gold" />
                  <span className="text-slate-300">Checking backend connection…</span>
                </>
              )}
              {apiStatus === 'offline' && (
                <>
                  <WifiOff className="h-5 w-5 text-red-300" />
                  <span className="text-slate-300">
                    Backend offline — start Spring Boot on <code className="rounded bg-black/30 px-1.5 py-0.5">localhost:8080</code>
                  </span>
                </>
              )}
            </div>
          </div>

          {/* Broadcast scorecard preview (illustrative UI mock — not live data) */}
          <div className="relative animate-rise [animation-delay:120ms]">
            <div
              className="pointer-events-none absolute -inset-6 rounded-[2rem] bg-gradient-to-br from-pitch-400/25 via-transparent to-blue-500/20 blur-2xl"
              aria-hidden="true"
            />

            <div className="surface relative overflow-hidden p-5 sm:p-6">
              {/* Broadcast top bar */}
              <div className="flex items-center justify-between">
                <span className="chip border-ball-red/40 bg-ball-red/15 text-red-200">
                  <span className="h-2 w-2 rounded-full bg-ball-red animate-pulse-live" />
                  Live preview
                </span>
                <span className="text-[11px] font-semibold uppercase tracking-widest text-slate-500">UI concept · Phase 2 data</span>
              </div>

              <div className="mt-4 h-32 overflow-hidden rounded-xl border border-pitch-400/15 sm:h-36">
                <StadiumIllustration />
              </div>

              {/* Teams */}
              <div className="mt-6 grid grid-cols-[1fr_auto_1fr] items-center gap-3">
                <div className="text-center sm:text-left">
                  <div className="mx-auto grid h-14 w-14 place-items-center rounded-2xl bg-gradient-to-br from-blue-500 to-indigo-700 font-display text-2xl font-extrabold text-white sm:mx-0">
                    IND
                  </div>
                  <p className="font-display mt-3 text-xl font-bold uppercase text-white">India</p>
                  <p className="text-xs text-slate-400">1st innings</p>
                </div>

                <div className="text-center">
                  <p className="font-display text-5xl font-extrabold leading-none text-white sm:text-6xl">
                    186<span className="text-pitch-400">/4</span>
                  </p>
                  <p className="mt-1 text-sm font-medium text-slate-400">18.2 overs</p>
                </div>

                <div className="text-center sm:text-right">
                  <div className="mx-auto grid h-14 w-14 place-items-center rounded-2xl bg-gradient-to-br from-pitch-400 to-pitch-700 font-display text-2xl font-extrabold text-night-950 sm:ml-auto sm:mr-0">
                    AUS
                  </div>
                  <p className="font-display mt-3 text-xl font-bold uppercase text-white">Australia</p>
                  <p className="text-xs text-slate-400">Yet to bat</p>
                </div>
              </div>

              {/* Required rate strip */}
              <div className="mt-6 flex items-center justify-between rounded-xl border border-pitch-400/20 bg-pitch-400/5 px-4 py-3">
                <div>
                  <p className="text-[11px] font-semibold uppercase tracking-widest text-slate-400">Chase</p>
                  <p className="text-sm font-semibold text-white">Australia need 187 from 120 balls</p>
                </div>
                <div className="text-right">
                  <p className="text-[11px] font-semibold uppercase tracking-widest text-slate-400">RRR</p>
                  <p className="font-display text-2xl font-bold text-pitch-300">9.35</p>
                </div>
              </div>

              {/* This over */}
              <div className="mt-5">
                <p className="mb-2 text-[11px] font-semibold uppercase tracking-widest text-slate-400">This over</p>
                <div className="flex items-center gap-2">
                  {['1', '4', 'W', '6', '·', '2'].map((ball, i) => (
                    <span
                      key={i}
                      className={`grid h-9 w-9 place-items-center rounded-full text-sm font-bold ${
                        ball === 'W'
                          ? 'bg-ball-red text-white'
                          : ball === '4' || ball === '6'
                            ? 'bg-pitch-400 text-night-950'
                            : 'bg-white/10 text-slate-200'
                      }`}
                    >
                      {ball}
                    </span>
                  ))}
                  <span className="ml-auto text-xs font-medium text-slate-400">14 runs · 1 wkt</span>
                </div>
              </div>

              {/* Ticker */}
              <div className="mt-5 overflow-hidden rounded-xl border border-white/5 bg-black/25">
                <div className="flex w-max animate-ticker gap-8 whitespace-nowrap px-4 py-2.5 text-xs text-slate-300">
                  {[0, 1].map((dup) => (
                    <div key={dup} className="flex gap-8" aria-hidden={dup === 1}>
                      <span>
                        <span className="font-bold text-pitch-300">18.2</span> Maxwell to Sharma — SIX over long-on!
                      </span>
                      <span>
                        <span className="font-bold text-pitch-300">18.1</span> Tight yorker, dot ball.
                      </span>
                      <span>
                        <span className="font-bold text-ball-red">17.6</span> WICKET! Caught at deep midwicket.
                      </span>
                      <span>
                        <span className="font-bold text-pitch-300">17.5</span> FOUR through the covers.
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            {/* Floating stat card */}
            <div className="surface absolute -bottom-6 -left-3 hidden items-center gap-3 !rounded-2xl px-4 py-3 sm:flex lg:-left-8 animate-float-slow">
              <span className="grid h-10 w-10 place-items-center rounded-xl bg-pitch-400/15 text-pitch-300">
                <Trophy className="h-5 w-5" />
              </span>
              <div>
                <p className="text-[11px] font-semibold uppercase tracking-widest text-slate-400">Fan predictions</p>
                <p className="text-sm font-bold text-white">Make your call before the ball</p>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* ───────────────────────── Feature strip ───────────────────────── */}
      <section className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8 lg:py-16">
        <div className="mb-8 flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.3em] text-pitch-400">Built for match night</p>
            <h2 className="font-display mt-2 text-3xl font-extrabold uppercase text-white sm:text-4xl">
              One stadium. Four experiences.
            </h2>
          </div>
          <p className="max-w-md text-sm text-slate-400">
            The foundation is live today. These fan experiences are queued for the next phases on top of the Phase 1 schema.
          </p>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {FEATURES.map(({ icon: Icon, title, text }) => (
            <article key={title} className="surface surface-hover group p-6">
              <div className="flex items-center justify-between">
                <span className="grid h-11 w-11 place-items-center rounded-xl bg-pitch-400/10 text-pitch-300 transition group-hover:bg-pitch-400 group-hover:text-night-950">
                  <Icon className="h-5 w-5" />
                </span>
                <span className="chip border-white/10 bg-white/5 text-slate-400">Coming soon</span>
              </div>
              <h3 className="font-display mt-5 text-xl font-bold uppercase tracking-wide text-white">{title}</h3>
              <p className="mt-2 text-sm leading-relaxed text-slate-400">{text}</p>
            </article>
          ))}
        </div>
      </section>

      {/* ───────────────────────── Phase 1 status ───────────────────────── */}
      <section className="mx-auto max-w-7xl px-4 pb-8 sm:px-6 lg:px-8">
        <div className="surface relative overflow-hidden p-6 sm:p-8 lg:p-10">
          <div
            className="pointer-events-none absolute -right-24 -top-24 h-72 w-72 rounded-full bg-pitch-500/15 blur-3xl"
            aria-hidden="true"
          />
          <div className="relative grid gap-10 lg:grid-cols-[0.9fr_1.1fr] lg:items-center">
            <div>
              <span className="chip border-pitch-400/30 bg-pitch-400/10 text-pitch-200">
                <CheckCircle2 className="h-3.5 w-3.5" />
                Phase 1 · Foundation
              </span>
              <h2 className="font-display mt-4 text-3xl font-extrabold uppercase leading-tight text-white sm:text-4xl">
                The engine room is <span className="text-gradient-pitch">already running.</span>
              </h2>
              <p className="mt-4 text-sm leading-relaxed text-slate-300 sm:text-base">
                Phase 1 delivers the full-stack skeleton: a Spring Boot 3 API on Java 21, a PostgreSQL schema managed by
                Flyway, typed JPA entities and repositories, and this React + Vite + TypeScript dashboard.
              </p>
              <div className="mt-6 flex flex-wrap gap-2">
                {['Java 21', 'Spring Boot 3', 'PostgreSQL', 'Flyway', 'React', 'Vite', 'TypeScript', 'Tailwind CSS'].map((tech) => (
                  <span key={tech} className="chip border-white/10 bg-white/5 text-slate-300 normal-case tracking-normal">
                    {tech}
                  </span>
                ))}
              </div>
            </div>

            <ul className="grid gap-3 sm:grid-cols-2">
              {PHASE_ONE.map(({ icon: Icon, label, detail }) => (
                <li key={label} className="rounded-2xl border border-white/10 bg-night-900/60 p-4">
                  <div className="flex items-start gap-3">
                    <span className="mt-0.5 grid h-9 w-9 shrink-0 place-items-center rounded-lg bg-pitch-400/10 text-pitch-300">
                      <Icon className="h-4.5 w-4.5" />
                    </span>
                    <div>
                      <p className="text-sm font-semibold text-white">{label}</p>
                      <p className="mt-0.5 text-xs leading-relaxed text-slate-400">{detail}</p>
                    </div>
                  </div>
                </li>
              ))}
            </ul>
          </div>
        </div>
      </section>
    </>
  );
}
