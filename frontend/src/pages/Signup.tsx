import { useState, type FormEvent } from 'react';
import { Eye, EyeOff, Lock, Mail, User } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { AuthLink, AuthShell } from '../components/AuthShell';
import { apiFetch } from '../api/client';
import { useAuth, type AuthResponse } from '../auth/AuthContext';
import { AuthDivider, GoogleSignInButton } from '../components/GoogleSignInButton';

export function Signup() {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [visible, setVisible] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const { signIn } = useAuth();
  const navigate = useNavigate();

  const submit = async (event: FormEvent) => {
    event.preventDefault(); setError('');
    if (new TextEncoder().encode(password).length > 72) { setError('Password must be at most 72 bytes. Please use fewer special or emoji characters.'); return; }
    if (password !== confirm) { setError('Passwords do not match.'); return; }
    setBusy(true);
    try {
      const result = await apiFetch<AuthResponse>('/auth/signup', { method: 'POST', body: { name: name.trim(), email: email.trim().toLowerCase(), password } });
      signIn(result);
      navigate('/matches/demo', { replace: true });
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Could not create your account.'); }
    finally { setBusy(false); }
  };

  return <AuthShell title="Join the buzz" subtitle="Create your fan account and be ready for the first ball."
    footer={<>Already have an account? <AuthLink to="/login">Log in</AuthLink></>}>
    <form onSubmit={submit} className="space-y-4">
      <label className="block"><span className="field-label">Full name</span>
        <span className="relative block"><User className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
          <input className="input !pl-11" autoComplete="name" value={name} onChange={event => setName(event.target.value)} required minLength={2} maxLength={100} /></span>
      </label>
      <label className="block"><span className="field-label">Email address</span>
        <span className="relative block"><Mail className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
          <input className="input !pl-11" type="email" autoComplete="email" value={email} onChange={event => setEmail(event.target.value)} required maxLength={255} /></span>
      </label>
      <label className="block"><span className="field-label">Password</span>
        <span className="relative block"><Lock className="pointer-events-none absolute left-3.5 top-1/2 h-4.5 w-4.5 -translate-y-1/2 text-slate-500" />
          <input className="input !px-11" type={visible ? 'text' : 'password'} autoComplete="new-password" value={password} onChange={event => setPassword(event.target.value)} required minLength={8} maxLength={72} />
          <button type="button" className="absolute right-3.5 top-1/2 -translate-y-1/2 text-slate-400" onClick={() => setVisible(value => !value)} aria-label={visible ? 'Hide password' : 'Show password'}>{visible ? <EyeOff size={18} /> : <Eye size={18} />}</button>
        </span>
      </label>
      <p className="-mt-2 text-xs text-slate-500">Use 8 or more characters. A mix of letters and numbers is a good choice.</p>
      <label className="block"><span className="field-label">Confirm password</span>
        <input className="input" type={visible ? 'text' : 'password'} autoComplete="new-password" value={confirm} onChange={event => setConfirm(event.target.value)} required minLength={8} maxLength={72} />
      </label>
      {error && <p role="alert" aria-live="polite" className="rounded-xl border border-red-400/25 bg-red-400/10 p-3 text-sm text-red-200">{error}</p>}
      <p className="rounded-xl border border-pitch-400/15 bg-pitch-400/5 p-3 text-xs leading-relaxed text-slate-300">Your account is created securely as a <strong className="text-pitch-300">Fan</strong>. Your password is encrypted before it is stored.</p>
      <button type="submit" className="btn-primary w-full !py-3.5 !text-base" disabled={busy}>{busy ? <><span className="h-4 w-4 animate-spin rounded-full border-2 border-night-950/30 border-t-night-950" aria-hidden="true" />Creating account…</> : 'Create your fan account'}</button>
    </form>
    <AuthDivider />
    <GoogleSignInButton />
  </AuthShell>;
}
