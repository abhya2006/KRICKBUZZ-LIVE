const enabled = import.meta.env.VITE_GOOGLE_AUTH_ENABLED === 'true';
const oauthBaseUrl = (import.meta.env.VITE_OAUTH_BASE_URL
  ?? (import.meta.env.PROD ? 'https://krickbuzz-api.onrender.com' : 'http://localhost:8080')).replace(/\/+$/, '');

export function GoogleSignInButton() {
  if (!enabled) return null;
  return <a href={`${oauthBaseUrl}/oauth2/authorization/google`} className="flex w-full items-center justify-center gap-3 rounded-xl border border-white/15 bg-white/[0.04] px-4 py-3 text-sm font-semibold text-white transition hover:border-white/30 hover:bg-white/[0.08] focus:outline-none focus:ring-2 focus:ring-pitch-300">
    <span aria-hidden="true" className="grid h-5 w-5 place-items-center rounded-full bg-white font-bold text-[#4285f4]">G</span>
    Continue with Google
  </a>;
}

export function AuthDivider() {
  if (!enabled) return null;
  return <div className="my-5 flex items-center gap-3 text-xs uppercase tracking-widest text-slate-500"><span className="h-px flex-1 bg-white/10" />or<span className="h-px flex-1 bg-white/10" /></div>;
}
