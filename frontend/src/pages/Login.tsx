import { useEffect, useState, type FormEvent } from 'react';
import { Eye, EyeOff, Lock, Mail } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router-dom';
import { AuthLink, AuthShell } from '../components/AuthShell';
import { apiFetch } from '../api/client';
import { useAuth, type AuthResponse } from '../auth/AuthContext';
import { AuthDivider, GoogleSignInButton } from '../components/GoogleSignInButton';

export function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const { signIn } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from;

  useEffect(() => {
    const params = new URLSearchParams(window.location.hash.slice(1));
    const token = params.get('access_token');
    if (!token) {
      if (new URLSearchParams(location.search).has('oauth_error')) setError('Google sign-in could not be completed. Try again or use email and password.');
      return;
    }
    // Remove the short-lived URL fragment before making any network requests.
    window.history.replaceState(null, '', `${location.pathname}${location.search}`);
    setBusy(true);
    apiFetch<AuthResponse['user']>('/auth/me', { headers: { Authorization: `Bearer ${token}` } })
      .then(user => {
        signIn({ token, user });
        navigate(user.role === 'ADMIN' ? (from ?? '/admin') : (from ?? '/matches/demo'), { replace: true });
      })
      .catch(reason => setError(reason instanceof Error ? reason.message : 'Google sign-in failed. Please try again.'))
      .finally(() => setBusy(false));
  }, [from, location.pathname, location.search, navigate, signIn]);

  const submit = async (event: FormEvent) => {
    event.preventDefault(); setBusy(true); setError('');
    try {
      const result = await apiFetch<AuthResponse>('/auth/login', { method: 'POST', body: { email: email.trim().toLowerCase(), password } });
      signIn(result);
      navigate(result.user.role === 'ADMIN' ? (from ?? '/admin') : (from ?? '/matches/demo'), { replace: true });
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Login failed. Try again.'); }
    finally { setBusy(false); }
  };

  return <AuthShell title="Welcome back" subtitle="Log in to your Krickbuzz account and get back to the action."
    footer={<>New to Krickbuzz? <AuthLink to="/signup">Create an account</AuthLink></>}>
    <form onSubmit={submit} className="space-y-5">
      <label className="block"><span className="field-label">Email address</span>
        <span className="relative block"><Mail className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
          <input className="input !pl-11" type="email" autoComplete="email" value={email} onChange={event => setEmail(event.target.value)} required maxLength={255} /></span>
      </label>
      <label className="block"><span className="field-label">Password</span>
        <span className="relative block"><Lock className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
          <input className="input !px-11" type={showPassword ? 'text' : 'password'} autoComplete="current-password" value={password} onChange={event => setPassword(event.target.value)} required maxLength={72} />
          <button type="button" className="absolute right-3.5 top-1/2 -translate-y-1/2 text-slate-400" onClick={() => setShowPassword(value => !value)} aria-label={showPassword ? 'Hide password' : 'Show password'}>{showPassword ? <EyeOff size={18} /> : <Eye size={18} />}</button>
        </span>
      </label>
      {error && <p role="alert" aria-live="polite" className="rounded-xl border border-red-400/25 bg-red-400/10 p-3 text-sm text-red-200">{error}</p>}
      <button type="submit" className="btn-primary w-full !py-3.5 !text-base" disabled={busy}>{busy ? <><span className="h-4 w-4 animate-spin rounded-full border-2 border-night-950/30 border-t-night-950" aria-hidden="true" />Signing in…</> : 'Log in to your account'}</button>
    </form>
    <AuthDivider />
    <GoogleSignInButton />
  </AuthShell>;
}
